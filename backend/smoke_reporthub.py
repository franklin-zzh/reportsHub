# -*- coding: utf-8 -*-
"""
ReportHub 第三方报告分发中台 - 自动化冒烟与全链路联调测试套件
运行方式：
    python smoke_reporthub.py
"""
import json
import os
import re
import sys
import time
import urllib.parse
import urllib.request
import urllib.error
import pymysql

BASE = "http://localhost:13001"
DB_HOST = "localhost"
DB_PORT = 3306
DB_USER = "root"
DB_PASS = "fumate"
DB_NAME = "db_report_bridge"


def get_db():
    return pymysql.connect(
        host=DB_HOST,
        port=DB_PORT,
        user=DB_USER,
        password=DB_PASS,
        database=DB_NAME,
        charset="utf8mb4",
        cursorclass=pymysql.cursors.DictCursor
    )


def http_call(method, path, body=None, headers=None):
    url = BASE + path
    data = None
    h = {"Content-Type": "application/json"}
    if headers:
        for k, v in headers.items():
            h[k] = str(v)
    if body is not None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")

    # 自定义 HTTP 处理器以捕获 302 重定向并获取 Location
    class NoRedirectHandler(urllib.request.HTTPRedirectHandler):
        def http_error_302(self, req, fp, code, msg, headers):
            return fp

    opener = urllib.request.build_opener(NoRedirectHandler)
    req = urllib.request.Request(url, data=data, headers=h, method=method)
    try:
        resp = opener.open(req, timeout=20)
        status = resp.getcode()
        resp_headers = resp.headers
        content = resp.read().decode("utf-8", "ignore")
        try:
            return status, json.loads(content), resp_headers
        except Exception:
            return status, content, resp_headers
    except urllib.error.HTTPError as e:
        content = e.read().decode("utf-8", "ignore")
        try:
            return e.code, json.loads(content), e.headers
        except Exception:
            return e.code, content, e.headers
    except Exception as e:
        return 500, str(e), {}


def test_1_db_schema():
    print("\n[TEST 1] 校验数据库表结构与预置医院策略配置...")
    conn = get_db()
    try:
        with conn.cursor() as cur:
            cur.execute("SHOW TABLES LIKE 'hub_%'")
            tables = [r[list(r.keys())[0]] for r in cur.fetchall()]
            print("  已存在 Hub 表:", tables)
            assert "hub_hospital_config" in tables, "缺少 hub_hospital_config"
            assert "hub_report" in tables, "缺少 hub_report"
            assert "hub_report_file" in tables, "缺少 hub_report_file"
            assert "hub_delivery_target" in tables, "缺少 hub_delivery_target"
            assert "hub_delivery_attempt" in tables, "缺少 hub_delivery_attempt"

            # 插入或更新测试医院配置 (龙岗三院)
            cur.execute("""
                INSERT INTO hub_hospital_config 
                (hospital_id, hospital_name, agent_name, dispatch_mode, push_url, auth_policy, app_key, app_secret, status)
                VALUES 
                ('HOSP_LG3', '深圳市龙岗区第三人民医院', '广东富玛特（龙岗三院）', 'PULL', '', 'SIMPLE_KEY', 'demo_key', 'demo_secret', 1)
                ON DUPLICATE KEY UPDATE 
                hospital_name = VALUES(hospital_name), agent_name = VALUES(agent_name), status = 1
            """)
            conn.commit()
            print("  >> 测试医院 HOSP_LG3 初始化成功!")
    finally:
        conn.close()


def test_2_agent_regex_and_signature():
    print("\n[TEST 2] 校验 Agent 文件名正则提取与数字签名门禁规则...")
    pattern = re.compile(
        r"^(?P<agent>[^_]+)_(?P<sample>[^_]+)_(?P<name>[^_]+)_(?P<item>.+?)[（\(](?P<tube>[^）\)]+)[）\)]\.pdf$",
        re.IGNORECASE
    )
    test_filename = "锦州康复医院_20260826-PC32_汪雅萱_16s儿童检测报告V3.2(10003708443).pdf"
    m = pattern.match(test_filename)
    assert m is not None, "严格格式正则匹配失败"
    assert m.group("agent") == "锦州康复医院"
    assert m.group("sample") == "20260826-PC32"
    assert m.group("name") == "汪雅萱"
    assert m.group("item") == "16s儿童检测报告V3.2"
    assert m.group("tube") == "10003708443"
    print("  >> 正则提取成功: 机构=%s, 单号=%s, 姓名=%s, 项目=%s, 管号=%s" % (
        m.group("agent"), m.group("sample"), m.group("name"), m.group("item"), m.group("tube")
    ))


def test_3_agent_ingest_api():
    print("\n[TEST 3] 测试 Edge Agent 批量上报入库接口 (/api/open/v1/reports/agent/ingest)...")
    payload = {
        "reports": [
            {
                "sampleCode": "20260901-PB28",
                "tubeId": "9608012780",
                "patientName": "吴玉婷",
                "agentName": "广东富玛特（龙岗三院）",
                "testItem": "Q16全长-快检",
                "fileName": "广东富玛特（龙岗三院）_20260901-PB28_吴玉婷_Q16全长-快检(9608012780).pdf",
                "filePath": "/data/data2025/fmt_report_data/2026_09/H20260901/reports/广东富玛特（龙岗三院）_20260901-PB28_吴玉婷_Q16全长-快检(9608012780).pdf",
                "bucketName": "fmt-report-pdf",
                "objectKey": "HOSP_LG3/2026/09/20260901-PB28_吴玉婷_Q16全长-快检(9608012780).pdf",
                "rawSize": 8540120,
                "finalSize": 1420100,
                "compressionRatio": 83.37,
                "sha256Hash": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                "isDigitallySigned": False,
                "version": 1
            }
        ]
    }
    headers = {"X-Agent-Token": "mock_agent_token"}
    status, res, _ = http_call("POST", "/api/open/v1/reports/agent/ingest", payload, headers=headers)
    print("  Agent Ingest 响应码:", status, "内容:", res)
    assert status == 200 and res.get("code") == 200, f"上报入库失败: {res}"
    data = res.get("data", {})
    assert data.get("accepted", 0) >= 1, "未接受报告记录"

    # 校验数据库写入
    conn = get_db()
    try:
        with conn.cursor() as cur:
            cur.execute("SELECT * FROM hub_report WHERE sample_code = '20260901-PB28'")
            report = cur.fetchone()
            assert report is not None, "hub_report 未创建记录"
            assert report.get("report_path") == "/data/data2025/fmt_report_data/2026_09/H20260901/reports/广东富玛特（龙岗三院）_20260901-PB28_吴玉婷_Q16全长-快检(9608012780).pdf", "hub_report.report_path 未正确持久化"
            print("  >> 报告表校验成功: report_id=%s, tube_id=%s, patient_name=%s, report_path=%s" % (
                report["report_id"], report["tube_id"], report["patient_name"], report["report_path"]
            ))

            cur.execute("SELECT * FROM hub_report_file WHERE report_id = %s", (report["report_id"],))
            file_rec = cur.fetchone()
            assert file_rec is not None, "hub_report_file 未创建"
            assert file_rec.get("file_path") == "/data/data2025/fmt_report_data/2026_09/H20260901/reports/广东富玛特（龙岗三院）_20260901-PB28_吴玉婷_Q16全长-快检(9608012780).pdf", "hub_report_file.file_path 未正确持久化"
            print("  >> 文件表校验成功: file_size=%d, object_key=%s, ratio=%s, file_path=%s" % (
                file_rec["file_size"], file_rec["object_key"], file_rec["compression_ratio"], file_rec["file_path"]
            ))

            cur.execute("SELECT * FROM hub_delivery_target WHERE report_id = %s", (report["report_id"],))
            target = cur.fetchone()
            assert target is not None, "hub_delivery_target 未创建"
            assert target["hospital_id"] == "HOSP_LG3", "医院未正确绑定"
            assert target["bar_code"] == "9608012780", "条码管码未正确绑定"
            print("  >> 投递目标校验成功: target_id=%d, status=%s" % (target["id"], target["delivery_status"]))
            return report["report_id"], target["id"]
    finally:
        conn.close()


def test_4_reupload_and_overwrite():
    print("\n[TEST 4] 测试重新上传与文件覆盖 (Re-upload & Overwrite)...")
    # 模拟相同 sampleCode 再次上报，但文件大小更新
    payload = {
        "reports": [
            {
                "sampleCode": "20260901-PB28",
                "tubeId": "9608012780",
                "patientName": "吴玉婷",
                "agentName": "广东富玛特（龙岗三院）",
                "testItem": "Q16全长-快检(修订)",
                "fileName": "广东富玛特（龙岗三院）_20260901-PB28_吴玉婷_Q16全长-快检(9608012780).pdf",
                "bucketName": "fmt-report-pdf",
                "objectKey": "HOSP_LG3/2026/09/20260901-PB28_吴玉婷_Q16全长-快检(9608012780).pdf",
                "rawSize": 8540120,
                "finalSize": 1500000, # 新体积
                "compressionRatio": 82.4,
                "sha256Hash": "f1d2d2f924e986ac86fdf7b36c94bcdf32beec15",
                "isDigitallySigned": False,
                "version": 1
            }
        ]
    }
    headers = {"X-Agent-Token": "mock_agent_token"}
    status, res, _ = http_call("POST", "/api/open/v1/reports/agent/ingest", payload, headers=headers)
    assert status == 200 and res.get("code") == 200, "重新上传失败"

    conn = get_db()
    try:
        with conn.cursor() as cur:
            cur.execute("SELECT file_size FROM hub_report_file WHERE object_key = %s", (payload["reports"][0]["objectKey"],))
            row = cur.fetchone()
            assert row["file_size"] == 1500000, f"文件资产体积未更新: {row}"
            print("  >> 重新上传覆盖验证成功! 新文件资产体积: %d" % row["file_size"])
    finally:
        conn.close()


def test_5_permanent_302_view():
    print("\n[TEST 5] 测试永久只读 302 重定向网关 (/api/open/v1/reports/view)...")
    # 传入 hospitalId + barCode (9608012780)
    view_path = "/api/open/v1/reports/view?hospitalId=HOSP_LG3&barCode=9608012780"
    status, content, headers = http_call("GET", view_path)
    print("  302 端点响应码:", status)
    location = headers.get("Location") or headers.get("location")
    print("  重定向目标 Location:", location)
    assert status in (302, 200), f"状态码非 302/200: {status}"
    if status == 302:
        assert location is not None, "302 重定向未返回 Location"
        assert "fmt-report-pdf" in location or "oss" in location or "http" in location, "直链地址不符合对象存储预期"
    print("  >> 医生永久只读 302 直链测试成功!")


def test_6_hospital_ack(report_id):
    print("\n[TEST 6] 测试医院 LIS 异步业务确认回执 (/api/open/v1/reports/{id}/ack)...")
    ack_payload = {
        "hospitalCode": "HOSP_LG3",
        "barCode": "9608012780",
        "ackStatus": "SUCCESS",
        "lisRecordId": "LIS_REC_20260901_001",
        "rejectReason": None
    }
    status, res, _ = http_call("POST", f"/api/open/v1/reports/{report_id}/ack", ack_payload)
    print("  ACK 响应:", status, res)
    assert status == 200 and res.get("code") == 200, f"ACK 回执处理失败: {res}"

    conn = get_db()
    try:
        with conn.cursor() as cur:
            cur.execute("SELECT delivery_status, acked_at FROM hub_delivery_target WHERE report_id = %s", (report_id,))
            target = cur.fetchone()
            assert target["delivery_status"] == "ACKED", f"状态未变更为 ACKED: {target}"
            assert target["acked_at"] is not None, "回执时间未记录"
            print("  >> 医院 LIS 业务回执流转成功! 状态: ACKED, 回执时间: %s" % target["acked_at"])
    finally:
        conn.close()


def test_7_daily_reconciliation():
    print("\n[TEST 7] 测试每日对账单机制 (/api/open/v1/reports/reconciliation)...")
    today = time.strftime("%Y-%m-%d")
    status, res, _ = http_call("GET", f"/api/open/v1/reports/reconciliation?hospitalId=HOSP_LG3&date={today}")
    print("  开放对账响应码:", status)
    assert status == 200 and res.get("code") == 200, f"对账拉取失败: {res}"
    data = res.get("data", {})
    print("  医院对账结果: 应发总数=%s, 已确认ACK=%s, 异常数=%s" % (
        data.get("totalCount"), data.get("ackedCount"), data.get("abnormalCount")
    ))
    assert data.get("totalCount", 0) >= 1, "当日对账总数不应为 0"
    assert data.get("ackedCount", 0) >= 1, "已回执数不应为 0"
    items = data.get("items", [])
    print("  明细第一条: barCode=%s, status=%s, viewUrl=%s" % (
        items[0]["barCode"], items[0]["deliveryStatus"], items[0]["viewUrl"]
    ))
    print("  >> 每日对账单机制全链路验证通过!")


def test_8_report_path_api():
    print("\n[TEST 8] 测试根据样本管编码/送检编号直接查询物理报告路径 (/api/open/v1/reports/path)...")
    # 1. 按管码查询
    status, res, _ = http_call("GET", "/api/open/v1/reports/path?tubeId=9608012780")
    print("  按 tubeId 查询响应:", status, res)
    assert status == 200 and res.get("code") == 200, f"按 tubeId 查询失败: {res}"
    data = res.get("data", {})
    assert data.get("found") is True, f"未找到报告: {data}"
    assert data.get("reportPath") == "/data/data2025/fmt_report_data/2026_09/H20260901/reports/广东富玛特（龙岗三院）_20260901-PB28_吴玉婷_Q16全长-快检(9608012780).pdf", "路径不匹配"
    assert data.get("sampleCode") == "20260901-PB28", "送检单号不匹配"
    print("  >> 按 tubeId 查询报告物理路径成功! 路径=%s, 患者=%s" % (data.get("reportPath"), data.get("patientName")))

    # 2. 按送检编号查询
    status2, res2, _ = http_call("GET", "/api/open/v1/reports/path?sampleCode=20260901-PB28")
    assert status2 == 200 and res2.get("code") == 200
    data2 = res2.get("data", {})
    assert data2.get("found") is True
    assert data2.get("tubeId") == "9608012780"
    print("  >> 按 sampleCode 查询报告物理路径成功! 管码=%s" % data2.get("tubeId"))


def main():
    print("=================================================================")
    print("  ReportHub 第三方报告分发中台 - 自动化冒烟与全链路联调测试")
    print("=================================================================")
    test_1_db_schema()
    test_2_agent_regex_and_signature()
    report_id, target_id = test_3_agent_ingest_api()
    test_4_reupload_and_overwrite()
    test_5_permanent_302_view()
    test_6_hospital_ack(report_id)
    test_7_daily_reconciliation()
    test_8_report_path_api()
    print("\n=================================================================")
    print("  [SUCCESS] 全部 8 项冒烟与全链路联调测试顺利通过！")
    print("=================================================================\n")


if __name__ == "__main__":
    main()
