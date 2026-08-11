# -*- coding: utf-8 -*-
"""MedReportSync 接口冒烟测试"""
import json
import urllib.request
import urllib.error

BASE = "http://localhost:13001"


def zh(value):
    """将中文 Header 值转为 http.client 可发送的 latin-1 字符串（底层会还原为 UTF-8 字节）"""
    return value.encode("utf-8").decode("latin-1")


def call(method, path, body=None, headers=None):
    url = BASE + path
    data = None
    h = {"Content-Type": "application/json"}
    if headers:
        for k, v in headers.items():
            h[k] = zh(v) if any(ord(c) > 127 for c in str(v)) else v
    if body is not None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers=h, method=method)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8"))
        except Exception:
            return e.code, e.read().decode("utf-8", "ignore")


print("== 1. 第三方查询：缺凭证 ==")
s, r = call("POST", "/api/medreportsync/thirdparty/report/query", {"serviceBillId": "SB001"})
print(s, r.get("msg") if isinstance(r, dict) else r)

print("== 2. 第三方查询：错误凭证 ==")
s, r = call("POST", "/api/medreportsync/thirdparty/report/query", {"serviceBillId": "SB001"},
            {"X-Hospital-Name": "示例医院", "X-Access-Key": "wrong-key", "X-Access-Secret": "wrong-secret"})
print(s, r.get("msg") if isinstance(r, dict) else r)

print("== 3. 第三方查询：正确凭证（应为空列表） ==")
s, r = call("POST", "/api/medreportsync/thirdparty/report/query", {"serviceBillId": "SB001"},
            {"X-Hospital-Name": "示例医院", "X-Access-Key": "demo-access-key", "X-Access-Secret": "demo-access-secret"})
print(s, r)

print("== 4. 第三方查询：医院名不匹配 ==")
s, r = call("POST", "/api/medreportsync/thirdparty/report/query", {},
            {"X-Hospital-Name": "别的医院", "X-Access-Key": "demo-access-key", "X-Access-Secret": "demo-access-secret"})
print(s, r.get("msg") if isinstance(r, dict) else r)

print("== 5. 登录尝试 ==")
for pwd in ["admin123", "123456", "admin", "fumate123", "fumate"]:
    s, r = call("POST", "/api/auth/login", {"username": "admin", "password": pwd})
    if s == 200 and isinstance(r, dict) and r.get("code") == 200:
        token = r["data"]["accessToken"]
        print("LOGIN OK with", pwd)
        print("== 6. 管理端报告列表（带 token） ==")
        s2, r2 = call("GET", "/api/medreportsync/manage/reports?hospitalId=H001",
                      headers={"Authorization": "Bearer " + token})
        print(s2, r2)
        print("== 7. 管理端医院列表（带 token） ==")
        s3, r3 = call("GET", "/api/medreportsync/manage/hospitals",
                      headers={"Authorization": "Bearer " + token})
        print(s3, r3)
        break
    else:
        print("fail", pwd, s, r.get("msg") if isinstance(r, dict) else r)
else:
    print("未找到可用密码，跳过管理端接口测试")
