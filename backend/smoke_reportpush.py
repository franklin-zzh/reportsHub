# -*- coding: utf-8 -*-
"""ReportPush 报告推送模块冒烟测试"""
import json
import sys
import urllib.request
import urllib.error

BASE = "http://localhost:13001"


def call(method, path, body=None, headers=None):
    url = BASE + path
    data = None
    h = {"Content-Type": "application/json"}
    if headers:
        for k, v in headers.items():
            h[k] = v.encode("utf-8").decode("latin-1") if any(ord(c) > 127 for c in str(v)) else v
    if body is not None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers=h, method=method)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8"))
        except Exception:
            return e.code, e.read().decode("utf-8", "ignore")


def login(username, password):
    s, r = call("POST", "/api/auth/login", {"username": username, "password": password})
    assert s == 200 and r.get("code") == 200, f"login failed: {s} {r}"
    token = r["data"].get("accessToken") or r["data"].get("token")
    assert token, f"no token in response: {list(r['data'].keys())}"
    return {"Authorization": "Bearer " + token}


def main():
    which = sys.argv[1] if len(sys.argv) > 1 else "A"
    auth = login("admin", "fumate")
    print("== admin 登录 OK ==")

    if which == "A":
        print("== A1. 订单列表（机构=芜湖诺维医疗科技有限公司 销售=贾华） ==")
        s, r = call("GET", "/api/reportpush/manage/orders?agentName=" + urllib.parse.quote("芜湖诺维医疗科技有限公司")
                    + "&seller=" + urllib.parse.quote("贾华") + "&page=1&size=5", headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))
        if r.get("data"):
            total = r["data"]["total"]
            rows = r["data"]["records"]
            print("total=", total, "rows=", len(rows))
            for row in rows[:3]:
                print("  ", row["sampleCode"], row["patientName"], "| 状态:", row["pushStatus"],
                      "| 检测文件:", row["detectedCount"], row.get("detectedFiles"))
        else:
            print("  NO DATA:", r)

        print("== A2. 机构列表 / 销售列表 ==")
        s, r = call("GET", "/api/reportpush/manage/agents", headers=auth)
        agents = r.get("data") or []
        print("agents count=", len(agents), "含芜湖诺维:", "芜湖诺维医疗科技有限公司" in agents)
        s, r = call("GET", "/api/reportpush/manage/sellers?agentName=" + urllib.parse.quote("芜湖诺维医疗科技有限公司"), headers=auth)
        print("sellers:", r.get("data"))

        print("== A3. 确认上传 20260803-A100（目录内有 PDF，RustFS 未配置应报存储错误） ==")
        s, r = call("POST", "/api/reportpush/manage/orders/20260803-A100/upload",
                    {"sampleCode": "20260803-A100"}, headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))

        print("== A4. 确认上传 20260803-A10（瑞思德/何志华，目录不存在应报未找到） ==")
        s, r = call("POST", "/api/reportpush/manage/orders/20260803-A10/upload",
                    {"sampleCode": "20260803-A10"}, headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))

        print("== A5. 推送未上传订单（应校验拒绝） ==")
        s, r = call("POST", "/api/reportpush/manage/orders/20260803-A100/push", headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))

    elif which == "B":
        print("== B1. 推送（mock 返回 code=200 → 应成功，状态2） ==")
        s, r = call("POST", "/api/reportpush/manage/orders/20260803-A100/push", headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))
        if r.get("data"):
            d = r["data"]
            print("   pushStatus=", d.get("pushStatus"), "pushTime=", d.get("pushTime"),
                  "failReason=", d.get("failReason"), "fileUrl=", d.get("fileUrl"))

        print("== B2. 再次推送（mock 改为 code=500 → 应失败，状态3） ==")
        s, r = call("POST", "/api/reportpush/manage/orders/20260803-A100/push", headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))
        if r.get("data"):
            d = r["data"]
            print("   pushStatus=", d.get("pushStatus"), "failReason=", d.get("failReason"))

        print("== B3. 状态筛选：推送成功(2) ==")
        s, r = call("GET", "/api/reportpush/manage/orders?status=2&page=1&size=5", headers=auth)
        rows = (r.get("data") or {}).get("records") or []
        print("   rows=", len(rows), [x["sampleCode"] for x in rows[:5]])

        print("== B4. 状态筛选：未上传(0) ==")
        s, r = call("GET", "/api/reportpush/manage/orders?status=0&page=1&size=5", headers=auth)
        print("   total=", (r.get("data") or {}).get("total"), "rows=", len((r.get("data") or {}).get("records") or []))

        print("== B5. 删除报告（状态回未上传） ==")
        s, r = call("DELETE", "/api/reportpush/manage/orders/20260803-A100", headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))
        s, r = call("GET", "/api/reportpush/manage/orders?sampleCodeKeyword=20260803-A100&page=1&size=5", headers=auth)
        rows = (r.get("data") or {}).get("records") or []
        print("   删除后该订单状态:", rows[0]["pushStatus"] if rows else "N/A")

    elif which == "C":
        print("== C1. 创建销售测试用户（ROLE_SALES） ==")
        s, r = call("POST", "/api/users",
                    {"username": "sales_test", "password": "123456", "displayName": "测试销售",
                     "status": 1, "roleIds": [4]}, headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))
        uid = (r.get("data") or {}).get("id")
        print("   userId=", uid)
        assert uid, "创建用户失败"

        print("== C2. 绑定机构 芜湖诺维医疗科技有限公司 ==")
        s, r = call("POST", "/api/reportpush/manage/org-bindings",
                    {"userId": uid, "agentName": "芜湖诺维医疗科技有限公司"}, headers=auth)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))

        sales = login("sales_test", "123456")
        print("== C3. 销售登录 OK，机构列表应只有绑定的机构 ==")
        s, r = call("GET", "/api/reportpush/manage/agents", headers=sales)
        print("   agents=", r.get("data"))

        print("== C4. 销售订单列表（不带机构过滤，应只见绑定机构订单） ==")
        s, r = call("GET", "/api/reportpush/manage/orders?page=1&size=20", headers=sales)
        rows = (r.get("data") or {}).get("records") or []
        agents = {x["agentName"] for x in rows}
        print("   rows=", len(rows), "agents=", agents, "total=", (r.get("data") or {}).get("total"))

        print("== C5. 销售上传（应 403 无权限） ==")
        s, r = call("POST", "/api/reportpush/manage/orders/20260803-A100/upload",
                    {"sampleCode": "20260803-A100"}, headers=sales)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))

        print("== C6. 销售推送（应 403） ==")
        s, r = call("POST", "/api/reportpush/manage/orders/20260803-A100/push", headers=sales)
        print(s, "code=", r.get("code"), "msg=", r.get("msg"))

        print("== C7. 清理：删除绑定与测试用户 ==")
        s, r = call("DELETE", "/api/reportpush/manage/org-bindings?userId=" + str(uid) + "&agentName="
                    + urllib.parse.quote("芜湖诺维医疗科技有限公司"), headers=auth)
        print("   删绑定:", s, r.get("msg"))
        s, r = call("DELETE", "/api/users/" + str(uid), headers=auth)
        print("   删用户:", s, r.get("msg"))


if __name__ == "__main__":
    import urllib.parse
    main()
