"""mitmproxy addon: answers for min.json with what control.json says; everything else passes through."""
import asyncio
import json
import os
import time

from mitmproxy import http

WORK = os.environ["WORK"]


def log(line):
    with open(f"{WORK}/requests.log", "a") as f:
        f.write(f"{time.time():.1f} {line}\n")


class MinJson:
    def http_connect(self, flow):
        log(f"CONNECT {flow.request.host}")

    async def request(self, flow):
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
