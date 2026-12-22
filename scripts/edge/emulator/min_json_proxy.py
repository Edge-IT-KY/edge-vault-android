"""mitmproxy addon: answers for min.json with what control.json says; everything else passes through.

With MODE=vault it also sends vault.edgeitky.com to test_server.py, so nothing reaches the live server, and serves a
sign-in page on www.example.com.
"""
import asyncio
import json
import os
import time

from mitmproxy import http

WORK = os.environ["WORK"]
VAULT = os.environ.get("MODE") == "vault"
FORM = """<!doctype html><html><head><title>Example shop</title>
<meta name="viewport" content="width=device-width, initial-scale=1"></head><body><h1>Example shop</h1>
<form method="post" action="/welcome">
<p><input type="text" name="username" autocomplete="username" placeholder="User name"></p>
<p><input type="password" name="password" autocomplete="current-password" placeholder="Password"></p>
<p><button type="submit">Sign in now</button></p></form></body></html>"""
WELCOME = "<!doctype html><html><head><title>Welcome</title></head><body><h1>You are signed in</h1></body></html>"


def log(line):
    with open(f"{WORK}/requests.log", "a") as f:
        f.write(f"{time.time():.1f} {line}\n")


class MinJson:
    def http_connect(self, flow):
        log(f"CONNECT {flow.request.host}")

    async def request(self, flow):
        host = flow.request.pretty_host
        if VAULT and host == "vault.edgeitky.com":
            flow.request.scheme, flow.request.host, flow.request.port = "http", "127.0.0.1", 8081
            flow.request.host_header = host
            return
        if VAULT and host == "www.example.com":
            page = WELCOME if flow.request.path == "/welcome" else FORM
            flow.response = http.Response.make(200, page, {"Content-Type": "text/html"})
            return
        if not flow.request.path.endswith("/app-min/min.json"):
            return
        with open(f"{WORK}/control.json") as f:
            control = json.load(f)
        if control.get("real"):
            return
        await asyncio.sleep(control.get("delay", 0))
        flow.response = http.Response.make(
            control.get("status", 200), control["body"], {"Content-Type": "text/plain"}
        )

    def response(self, flow):
        if flow.request.path.endswith("/app-min/min.json"):
            log(f"MIN {flow.response.status_code} {' '.join(flow.response.get_text().split())}")


addons = [MinJson()]
