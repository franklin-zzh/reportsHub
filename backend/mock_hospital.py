# -*- coding: utf-8 -*-
"""Mock 医院推送接口：记录 query 参数，按 mode 返回成功/失败"""
import json
import sys
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import urlparse, parse_qs

MODE_FILE = r"D:\projects\xiansheng\backend\.mock_mode"
LOG_FILE = r"D:\projects\xiansheng\backend\.mock_log.txt"


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        parsed = urlparse(self.path)
        qs = parse_qs(parsed.query)
        with open(LOG_FILE, "a", encoding="utf-8") as f:
            f.write(json.dumps({"path": parsed.path, "query": qs}, ensure_ascii=False) + "\n")
        try:
            mode = open(MODE_FILE, encoding="utf-8").read().strip()
        except Exception:
            mode = "ok"
        if mode == "fail":
            body = json.dumps({"code": 500, "message": "服务异常"}, ensure_ascii=False).encode("utf-8")
        else:
            body = json.dumps({"code": 200, "message": "推送成功", "data": None}, ensure_ascii=False).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, fmt, *args):
        pass


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 18080
    server = HTTPServer(("127.0.0.1", port), Handler)
    print("mock listening on", port)
    server.serve_forever()
