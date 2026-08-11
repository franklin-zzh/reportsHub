#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
报告推送 - 本地报告服务器 Agent（守护脚本）

职责（本地报告服务器上运行，实现「服务与异步同步解耦」）：
    1. 定期扫描本地报告目录 {report_root}/{年月}/{批次}/reports/*.pdf
    2. 与本地订单库 patient_database.samplelist 匹配（采样编码 + 姓名双重校验）
    3. 把匹配到的 PDF 上传到 RustFS 固定 key：
       {hospitalId}/{yyyy}/{MM}/{sampleCode}_{patientName}_{fileName}
    4. 将「匹配结果 + 上传记录」批量上报给云端 API
       POST {cloud_api.base_url}/records  （Header: X-Agent-Token）

云端服务只读取 RustFS / report_file_index 表，不直接访问本地目录。

用法：
    python agent.py --config config.json            # 守护模式（默认）
    python agent.py --config config.json --once     # 单次执行
    python agent.py --config config.json --dry-run  # 只扫描+匹配，不上传不上报
    python agent.py --samplelist-json samplelist.json --dry-run   # 用本地 JSON 替代数据库（排障/测试）

依赖：pip install -r requirements.txt
"""
import argparse
import hashlib
import json
import logging
import os
import re
import sys
import time
from datetime import datetime

import pymysql
import requests

log = logging.getLogger("report-agent")

# ---------------------------------------------------------------------------
# 匹配规则（与云端 ReportFileIndexService 保持一致）
# ---------------------------------------------------------------------------

# 文件名中的字母数字 token（含 - 连字符，如 "0727-HA103"、"20000000289"）
CODE_TOKEN_RE = re.compile(r"[A-Za-z0-9][A-Za-z0-9\-]{2,}")
# 文件名中的连续中文段（姓名与其相邻汉字连排，如 "张颢腾宏"）
CN_SEG_RE = re.compile(r"[\u4e00-\u9fa5]+")

SCORE_SAMPLE_CODE = 100   # 完整采样编码命中
SCORE_CODE_SEGMENT = 80   # 编码段（'-' 后部分，如 HA103）命中（高于纯姓名，避免段命中被姓名覆盖）
SCORE_NAME_KEYWORD = 70   # 报告类型关键词定位的姓名命中（如「张颢腾宏基因肠菌检测报告」→ 张颢腾）
SCORE_NAME = 60           # 姓名命中（子串/滑动窗口提取，可能误匹配）
MATCH_THRESHOLD = 1       # 得分 > 0 即进入候选

# 默认报告类型关键词（报告名一般为「{姓名}{关键词}」；config.json 可覆盖/追加）
DEFAULT_REPORT_KEYWORDS = ["宏基因肠菌检测报告", "肠菌检测报告"]


def extract_name_by_keyword(file_name, keywords):
    """报告类型关键词定位姓名：报告名一般为「{姓名}{关键词}」，取关键词前紧邻的连续汉字
    关键词需按长度降序尝试（「宏基因肠菌检测报告」先于「肠菌检测报告」，避免把「宏基因」并入姓名）
    返回姓名候选集合（可能为空）"""
    if not keywords:
        return set()
    for kw in sorted(keywords, key=len, reverse=True):
        idx = file_name.find(kw)
        if idx < 0:
            continue
        j = idx - 1
        while j >= 0 and '\u4e00' <= file_name[j] <= '\u9fa5':
            j -= 1
        name = file_name[j + 1:idx]
        # 姓名长度合理性：2~8 个汉字（覆盖少数民族 5 字姓名）
        if 2 <= len(name) <= 8:
            return {name}
    return set()


def extract_name_tokens(file_name):
    """从文件名提取姓名候选 token：对每个连续中文段做 4/3/2 字滑动窗口
    返回 (set34, set2)：3/4 字 token 优先，2 字 token 仅兜底（易误匹配）
    例："张颢腾宏" → 4字:{"张颢腾宏"} 3字:{"张颢腾","颢腾宏"} 2字:{"张颢","颢腾","腾宏"}"""
    set34, set2 = set(), set()
    for seg in CN_SEG_RE.findall(file_name):
        n = len(seg)
        for length in (4, 3):
            if n >= length:
                for i in range(0, n - length + 1):
                    set34.add(seg[i:i + length])
        if n >= 2:
            for i in range(0, n - 1):
                set2.add(seg[i:i + 2])
    return set34, set2


def extract_code_segment(sample_code):
    """提取采样编码的编码段：取最后一个 '-' 之后的部分（20260803-HA103 → HA103）"""
    if not sample_code:
        return None
    seg = sample_code.strip().rsplit("-", 1)[-1]
    if len(seg) < 3:
        return None
    if seg.isdigit() and len(seg) > 6:
        return None
    return seg


def word_contains(text, word):
    """单词边界包含判断（避免 HA103 误匹配 HA1030）"""
    return re.search(r"(?<![A-Za-z0-9])" + re.escape(word) + r"(?![A-Za-z0-9])", text) is not None


def build_index(rows):
    """samplelist 行 → 查询索引（采样编码、编码段、姓名）"""
    code_index = {}    # sample_id -> row
    seg_index = {}     # code_segment -> row
    name_index = {}    # name -> [row, ...]
    for r in rows:
        sid = (r.get("sample_id") or "").strip()
        if sid:
            code_index.setdefault(sid, r)
            seg = extract_code_segment(sid)
            if seg:
                seg_index.setdefault(seg, r)
        nm = (r.get("name") or "").strip()
        if nm:
            name_index.setdefault(nm, []).append(r)
    return code_index, seg_index, name_index


def score_file(file_name, row, name_score=SCORE_NAME):
    """对单个候选行打分（与云端一致：完整编码 100 / 编码段 80 / 姓名 60 或关键词姓名 70）"""
    sample_id = (row.get("sample_id") or "").strip()
    name = (row.get("name") or "").strip()
    score = 0
    methods = []
    if sample_id and sample_id in file_name:
        score += SCORE_SAMPLE_CODE
        methods.append("sample_code")
    seg = extract_code_segment(sample_id)
    if seg and word_contains(file_name, seg):
        score += SCORE_CODE_SEGMENT
        methods.append("code_segment")
    if name and name in file_name:
        score += name_score
        methods.append("name")
    return score, methods


def match_file(file_name, code_index, seg_index, name_index, keywords=None):
    """为单个报告文件匹配 samplelist 行；返回 (row, score, matched_by) 或 None
    匹配优先级：编码 token（完整/段）> 报告类型关键词定位姓名（70 分）> 滑动窗口姓名（60 分）> 2 字姓名兜底"""
    codes_in_file = set(CODE_TOKEN_RE.findall(file_name))
    keyword_names = extract_name_by_keyword(file_name, keywords or [])
    name34, name2 = extract_name_tokens(file_name)

    candidates = {}
    keyword_hit = set()
    # 1) 编码 token：完整采样编码 / 编码段（'-' 后部分）
    for token in codes_in_file:
        r = code_index.get(token)
        if r is not None:
            candidates[r["sample_id"]] = r
        seg = token.rsplit("-", 1)[-1]
        if len(seg) >= 3:
            r2 = seg_index.get(seg)
            if r2 is not None:
                candidates[r2["sample_id"]] = r2
    # 2) 报告类型关键词定位的姓名（结构可靠，得分更高）
    for n in keyword_names:
        for r in name_index.get(n, []):
            candidates[r["sample_id"]] = r
            keyword_hit.add(r["sample_id"])
    best = _pick_best(file_name, candidates, keyword_hit)
    if best is not None:
        return best
    # 3) 滑动窗口姓名 token：3/4 字优先（避免 "张颢腾宏" 与 "张颢腾" 失配）
    for n in name34:
        for r in name_index.get(n, []):
            candidates[r["sample_id"]] = r
    best = _pick_best(file_name, candidates, keyword_hit)
    if best is not None:
        return best
    # 4) 兜底：2 字姓名（低置信，仅在前几轮无命中时尝试）
    for n in name2:
        for r in name_index.get(n, []):
            candidates[r["sample_id"]] = r
    return _pick_best(file_name, candidates, keyword_hit)


def _pick_best(file_name, candidates, keyword_hit=None):
    """对候选行打分，返回得分最高者 (row, score, matched_by) 或 None"""
    keyword_hit = keyword_hit or set()
    best = None
    for sid, r in candidates.items():
        name_score = SCORE_NAME_KEYWORD if sid in keyword_hit else SCORE_NAME
        score, methods = score_file(file_name, r, name_score=name_score)
        if score > 0 and (best is None or score > best[1]):
            best = (r, score, "+".join(methods))
    return best


# ---------------------------------------------------------------------------
# 数据读取
# ---------------------------------------------------------------------------

def fetch_samplelist(db_cfg):
    """从本地订单库读取 samplelist（只读）"""
    conn = pymysql.connect(
        host=db_cfg["host"], port=int(db_cfg.get("port", 3306)),
        user=db_cfg["user"], password=db_cfg.get("password", ""),
        database=db_cfg["database"], charset=db_cfg.get("charset", "utf8mb4"),
        cursorclass=pymysql.cursors.DictCursor, read_timeout=30, connect_timeout=10,
    )
    try:
        with conn.cursor() as cur:
            sql = ("SELECT sample_id, name, agent, seller, contact_info, tube_id, "
                   "arrive_date, outputdir, report_or_not FROM samplelist")
            cur.execute(sql)
            rows = cur.fetchall()
        log.info("读取 samplelist 共 %d 行", len(rows))
        return rows
    finally:
        conn.close()


def scan_pdf_files(root, month_filter=None, recent_days=None):
    """递归扫描报告根目录下所有 PDF，返回 [{abs_path, rel_path, file_name, size, mtime}]
    month_filter: 如 "202608" 时只保留 rel_path 路径段中含该年月的文件
    （目录按 {年月}/{批次}/reports 组织，rel_path 第一段即年月）
    recent_days: 如 30 时只保留修改时间在最近 N 天内的文件
    两者同时设置时取并集：目录属于当月 或 文件近 N 天改动 均保留。"""
    cutoff = time.time() - recent_days * 86400 if recent_days else None
    files = []
    for dirpath, dirnames, filenames in os.walk(root):
        for fn in filenames:
            if not fn.lower().endswith(".pdf"):
                continue
            abs_path = os.path.join(dirpath, fn)
            try:
                st = os.stat(abs_path)
            except OSError:
                continue
            rel = os.path.relpath(abs_path, root)
            if month_filter or cutoff:
                parts = rel.replace("\\", "/").split("/")
                dir_ok = month_filter is not None and month_filter in parts
                mtime_ok = cutoff is not None and st.st_mtime >= cutoff
                if not (dir_ok or mtime_ok):
                    continue
            files.append({
                "abs_path": abs_path,
                "rel_path": rel,
                "file_name": fn,
                "size": st.st_size,
                "mtime": int(st.st_mtime),
            })
    log.info("扫描到 %d 个 PDF（root=%s%s%s）", len(files), root,
             f"，仅限月份 {month_filter}" if month_filter else "",
             f"，仅限近 {recent_days} 天" if recent_days else "")
    return files


# ---------------------------------------------------------------------------
# 状态持久化（避免重复上传/重复上报）
# ---------------------------------------------------------------------------

def load_state(path):
    if os.path.exists(path):
        try:
            with open(path, "r", encoding="utf-8-sig") as f:
                return json.load(f)
        except Exception as e:
            log.warning("state 文件读取失败，重置：%s（%s）", path, e)
    return {}


def save_state(path, state):
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(state, f, ensure_ascii=False, indent=1)
    os.replace(tmp, path)


# ---------------------------------------------------------------------------
# 上传 & 上报
# ---------------------------------------------------------------------------

def render_key(template, hospital_id, row, file_info):
    """渲染 RustFS 对象 key"""
    now = datetime.now()
    return template.format(
        hospitalId=hospital_id or "",
        yyyy=now.strftime("%Y"),
        MM=now.strftime("%m"),
        sampleCode=(row.get("sample_id") or "").strip(),
        patientName=(row.get("name") or "").strip(),
        tubeId=(row.get("tube_id") or "").strip(),
        agent=(row.get("agent") or "").strip(),
        seller=(row.get("seller") or "").strip(),
        fileName=file_info["file_name"],
    )


def upload_to_rustfs(s3_cfg, key, abs_path, method="put_object"):
    """上传单个文件到 RustFS（S3 兼容），返回 (key, public_url)
    method="put_object": 用 boto3 put_object（默认）
    method="presigned": 预签名 URL + requests PUT（绕开 x-amz-content-sha256 等请求头，
        用于 RustFS 拒绝 boto3 请求头的场景：XAmzContentSHA256Mismatch: invalid header）"""
    import boto3
    from botocore.config import Config

    client = boto3.client(
        "s3",
        endpoint_url=s3_cfg["endpoint"],
        region_name=s3_cfg.get("region", "us-east-1"),
        aws_access_key_id=s3_cfg["access_key"],
        aws_secret_access_key=s3_cfg["secret_key"],
        config=Config(
            signature_version="s3v4",
            s3={"addressing_style": "path"},
            # 注意：botocore 1.43+ 已移除 payload_signing_enabled 参数（传了会 TypeError）。
            # RustFS 的 XAmzContentSHA256Mismatch 问题由 presigned 方案规避：
            # 预签名 URL 的请求不含 x-amz-content-sha256 头，无需任何兼容参数。
            # 若改用 put_object 方式且 RustFS 仍拒绝该头，请保持 presigned。
        ),
    )
    if method == "presigned":
        url = client.generate_presigned_url(
            "put_object",
            Params={"Bucket": s3_cfg["bucket"], "Key": key, "ContentType": "application/pdf"},
            ExpiresIn=3600,
        )
        with open(abs_path, "rb") as f:
            resp = requests.put(url, data=f, headers={"Content-Type": "application/pdf"})
        if resp.status_code not in (200, 201, 204):
            raise RuntimeError(f"预签名 PUT 失败：HTTP {resp.status_code} {resp.text[:300]}")
    else:
        with open(abs_path, "rb") as f:
            client.put_object(
                Bucket=s3_cfg["bucket"],
                Key=key,
                Body=f,
                ContentType="application/pdf",
            )
    endpoint = s3_cfg["endpoint"].rstrip("/")
    return key, f"{endpoint}/{s3_cfg['bucket']}/{key}"


def report_records(api_cfg, records):
    """批量上报云端（分批，每批 report_batch_size）"""
    if not records:
        return 0
    base = api_cfg["base_url"].rstrip("/")
    headers = {"X-Agent-Token": api_cfg["agent_token"], "Content-Type": "application/json"}
    batch = int(api_cfg.get("report_batch_size", 100))
    total = 0
    for i in range(0, len(records), batch):
        chunk = records[i:i + batch]
        resp = requests.post(f"{base}/records", json={"records": chunk},
                             headers=headers, timeout=30)
        resp.raise_for_status()
        body = resp.json()
        data = body.get("data") or {}
        accepted = int(data.get("accepted", 0))
        failed = int(data.get("failed", 0))
        if accepted != len(chunk):
            errs = data.get("errors") or []
            log.warning("上报部分失败：accepted=%s failed=%s %s", accepted, failed, errs[:5])
        total += accepted
    return total


# ---------------------------------------------------------------------------
# 主流程
# ---------------------------------------------------------------------------

def run_once(cfg, dry_run=False, samplelist_override=None):
    """单轮扫描 → 匹配 → 上传 → 上报"""
    root = cfg["report_root"]
    if not os.path.isdir(root):
        log.warning("报告根目录不存在，本轮跳过：%s", root)
        return

    # 1. 读取本地订单库
    rows = samplelist_override if samplelist_override is not None else fetch_samplelist(cfg["local_db"])
    if not rows:
        log.warning("samplelist 为空，本轮跳过")
        return
    code_index, seg_index, name_index = build_index(rows)

    # 2. 扫描本地报告文件（初始可只处理当前月份 / 最近 N 天的文件，避免一次扫上万份）
    only_current_month = cfg.get("only_current_month", False)
    recent_days = cfg.get("recent_days") or None
    month_filter = datetime.now().strftime("%Y%m") if only_current_month else None
    files = scan_pdf_files(root, month_filter=month_filter, recent_days=recent_days)

    # 3. 状态
    state_path = cfg.get("state_file", os.path.join(os.path.dirname(os.path.abspath(__file__)), "state.json"))
    state = load_state(state_path)
    hospital_map = cfg.get("agent_hospital_map") or {}
    s3_cfg = cfg.get("s3")
    api_cfg = cfg.get("cloud_api")
    key_template = cfg.get("key_template", "{hospitalId}/{yyyy}/{MM}/{sampleCode}_{patientName}_{fileName}")
    report_keywords = cfg.get("report_type_keywords") or DEFAULT_REPORT_KEYWORDS

    records = []          # 本轮需要上报的新记录
    matched_cnt = 0
    skip_no_hospital = 0
    state_dirty = False

    for fi in files:
        abs_path = fi["abs_path"]
        rec = state.get(abs_path)
        if rec and rec.get("skip") == "upload_failed":
            continue  # 熔断：该文件上传持续失败（如 RustFS 锁残留），跳过，等恢复后清 state 重跑
        if rec and rec.get("uploaded") and rec.get("reported") \
                and rec.get("size") == fi["size"] and rec.get("mtime") == fi["mtime"]:
            continue  # 已上传且已上报，文件未变化

        # 匹配（报告类型关键词定位姓名 + 编码 token + 双重校验打分）
        best = match_file(fi["file_name"], code_index, seg_index, name_index, report_keywords)
        if best is None:
            state[abs_path] = {"size": fi["size"], "mtime": fi["mtime"], "uploaded": False,
                               "reported": False, "matched": False}
            state_dirty = True
            continue
        row, score, matched_by = best
        matched_cnt += 1

        hospital_id = hospital_map.get((row.get("agent") or "").strip())
        if not hospital_id:
            skip_no_hospital += 1
            log.info("机构未分配医院编号，跳过上传：%s（agent=%s）", fi["file_name"], row.get("agent"))
            state[abs_path] = {"size": fi["size"], "mtime": fi["mtime"], "uploaded": False,
                               "reported": False, "matched": True, "skip": "no_hospital"}
            state_dirty = True
            continue

        key = render_key(key_template, hospital_id, row, fi)

        if not rec or not rec.get("uploaded") or rec.get("size") != fi["size"] or rec.get("mtime") != fi["mtime"]:
            # 需要（重新）上传
            if dry_run:
                log.info("[dry-run] 将上传：%s → %s（%s，得分 %d）", fi["file_name"], key, matched_by, score)
                state[abs_path] = {"size": fi["size"], "mtime": fi["mtime"], "uploaded": True,
                                   "reported": False, "key": key,
                                   "sample_code": row["sample_id"], "matched_by": matched_by}
                state_dirty = True
                continue
            if not s3_cfg:
                log.warning("未配置 s3，跳过上传：%s", fi["file_name"])
                continue
            try:
                upload_to_rustfs(s3_cfg, key, abs_path, method=cfg.get("upload_method", "put_object"))
            except Exception as e:
                # 单文件失败不中断整轮；连续失败 3 次熔断跳过，避免每轮重试刷屏
                prev = state.get(abs_path) or {}
                fc = int(prev.get("fail_count", 0)) + 1
                if fc >= 3:
                    log.warning("上传连续失败 %d 次，熔断跳过（等 RustFS 恢复后清 state 重跑）：%s（%s）",
                                fc, fi["file_name"], e)
                    state[abs_path] = {"size": fi["size"], "mtime": fi["mtime"], "uploaded": False,
                                       "reported": False, "matched": True,
                                       "skip": "upload_failed", "fail_count": fc}
                    state_dirty = True
                else:
                    log.warning("上传失败（下轮自动重试，第 %d 次）：%s → %s（%s）", fc, fi["file_name"], key, e)
                    state[abs_path] = {"size": fi["size"], "mtime": fi["mtime"], "uploaded": False,
                                       "reported": False, "matched": True, "fail_count": fc}
                    state_dirty = True
                continue
            log.info("已上传：%s → %s（%s，得分 %d）", fi["file_name"], key, matched_by, score)

        state[abs_path] = {"size": fi["size"], "mtime": fi["mtime"], "uploaded": True,
                           "reported": False, "key": key, "fail_count": 0,
                           "sample_code": row["sample_id"], "matched_by": matched_by}
        state_dirty = True

        records.append({
            "sampleCode": (row.get("sample_id") or "").strip(),
            "patientName": (row.get("name") or "").strip(),
            "agentName": (row.get("agent") or "").strip(),
            "sellerName": (row.get("seller") or "").strip(),
            "tubeId": (row.get("tube_id") or "").strip(),
            "fileName": fi["file_name"],
            "objectKey": key,
            "fileUrl": f"{s3_cfg['endpoint'].rstrip('/')}/{s3_cfg['bucket']}/{key}" if s3_cfg else "",
            "fileSize": fi["size"],
            "uploadedAt": datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
            "matchedBy": matched_by,
            # report_date 列 VARCHAR(32)，截断防止 "Data too long" 插入失败
            "reportDate": os.path.dirname(fi["rel_path"]).replace("\\", "/")[:32],
        })

    # 4. 补报：已上传但上轮上报失败的记录
    for abs_path, rec in state.items():
        if rec.get("uploaded") and not rec.get("reported") and rec.get("key") and rec.get("sample_code"):
            if not any(r["objectKey"] == rec["key"] for r in records):
                records.append({
                    "sampleCode": rec["sample_code"],
                    "patientName": rec.get("patient_name", ""),
                    "agentName": rec.get("agent_name", ""),
                    "sellerName": rec.get("seller_name", ""),
                    "tubeId": rec.get("tube_id", ""),
                    "fileName": os.path.basename(rec["key"]).split("_", 2)[-1] if "_" in rec["key"] else "",
                    "objectKey": rec["key"],
                    "fileUrl": f"{s3_cfg['endpoint'].rstrip('/')}/{s3_cfg['bucket']}/{rec['key']}" if s3_cfg else "",
                    "fileSize": rec.get("size", 0),
                    "uploadedAt": rec.get("uploaded_at", datetime.now().strftime("%Y-%m-%d %H:%M:%S")),
                    "matchedBy": rec.get("matched_by", ""),
                    "reportDate": "",
                })

    # 5. 上报云端
    if records and not dry_run:
        if not api_cfg:
            log.warning("未配置 cloud_api，跳过上报 %d 条", len(records))
        else:
            try:
                accepted = report_records(api_cfg, records)
                for r in records:
                    st = state.get(r["objectKey"])
                    # state 以 abs_path 为 key，这里通过 key 反查
                    for ap, s in state.items():
                        if s.get("key") == r["objectKey"]:
                            s["reported"] = True
                            s["patient_name"] = r["patientName"]
                            s["agent_name"] = r["agentName"]
                            s["seller_name"] = r["sellerName"]
                            s["tube_id"] = r["tubeId"]
                            s["uploaded_at"] = r["uploadedAt"]
                    state_dirty = True
                log.info("上报云端完成：%d/%d 条", accepted, len(records))
            except Exception as e:
                log.warning("上报云端失败（下轮自动重试）：%s", e)

    if state_dirty and not dry_run:
        save_state(state_path, state)

    log.info("本轮完成：匹配 %d 个文件，跳过未分配编号 %d 个，新增上报 %d 条",
             matched_cnt, skip_no_hospital, len(records))


def main():
    parser = argparse.ArgumentParser(description="报告推送本地 Agent")
    parser.add_argument("--config", default="config.json", help="配置文件路径")
    parser.add_argument("--once", action="store_true", help="单次执行后退出")
    parser.add_argument("--dry-run", action="store_true", help="只扫描+匹配，不上传不上报")
    parser.add_argument("--samplelist-json", help="从 JSON 文件读取 samplelist（替代数据库，测试/排障用）")
    parser.add_argument("--verbose", action="store_true", help="输出 DEBUG 日志")
    args = parser.parse_args()

    logging.basicConfig(
        level=logging.DEBUG if args.verbose else logging.INFO,
        format="%(asctime)s [%(levelname)s] %(message)s",
        handlers=[logging.StreamHandler()],
    )

    with open(args.config, "r", encoding="utf-8-sig") as f:
        cfg = json.load(f)

    samplelist_override = None
    if args.samplelist_json:
        with open(args.samplelist_json, "r", encoding="utf-8-sig") as f:
            samplelist_override = json.load(f)

    interval = int(cfg.get("interval_seconds", 300))
    while True:
        try:
            run_once(cfg, dry_run=args.dry_run, samplelist_override=samplelist_override)
        except Exception as e:
            log.exception("本轮执行异常：%s", e)
        if args.once:
            break
        log.info("休眠 %d 秒后进入下一轮...", interval)
        time.sleep(interval)


if __name__ == "__main__":
    sys.exit(main())
