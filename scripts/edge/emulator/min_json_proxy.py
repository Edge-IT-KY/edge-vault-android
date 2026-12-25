"""mitmproxy addon: answers for min.json with what control.json says; everything else passes through.

With MODE=vault or passkey it also sends vault.edgeitky.com to test_server.py, so nothing reaches the live server, and serves a
sign-in page on www.example.com.
"""
import asyncio
import json
import os
import time

from mitmproxy import http

WORK = os.environ["WORK"]
VAULT = os.environ.get("MODE") in ("vault", "passkey", "biometric")
FORM = """<!doctype html><html><head><title>Example shop</title>
<meta name="viewport" content="width=device-width, initial-scale=1"></head><body><h1>Example shop</h1>
<form method="post" action="/welcome">
<p><input type="text" name="username" autocomplete="username" placeholder="User name"></p>
<p><input type="password" name="password" autocomplete="current-password" placeholder="Password"></p>
<p><button type="submit">Sign in now</button></p></form></body></html>"""
WELCOME = "<!doctype html><html><head><title>Welcome</title></head><body><h1>You are signed in</h1></body></html>"

# A website that makes and uses a passkey, and hands the browser's answer back to the test.
PASSKEY = """<!doctype html><html><head><title>Example shop</title>
<meta name="viewport" content="width=device-width, initial-scale=1"></head><body><h1>Example shop</h1>
<p><button onclick="make()">Make passkey</button></p><p><button onclick="use()">Use passkey</button></p>
<p id="state">Ready</p><script>
const q = new URLSearchParams(location.search), bytes = s => new TextEncoder().encode(s);
const text = b => btoa(String.fromCharCode(...new Uint8Array(b))).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
const raw = s => Uint8Array.from(atob(s.replaceAll("-", "+").replaceAll("_", "/")), c => c.charCodeAt(0));
const challenge = raw("dGVzdC1jaGFsbGVuZ2UtdGVzdC1jaGFsbGVuZ2U");
async function send(kind, ask) {
  let answer;
  try {
    const c = await ask(), response = {};
    for (const k of ["clientDataJSON", "attestationObject", "authenticatorData", "signature", "userHandle"])
      if (c.response[k]) response[k] = text(c.response[k]);
    answer = {id: c.id, rawId: text(c.rawId), type: c.type, response};
  } catch (e) { answer = {error: e.name + ": " + e.message}; }
  await fetch("/passkey-answer-" + kind, {method: "POST", body: JSON.stringify(answer)});
  document.getElementById("state").textContent = answer.error || "Done";
}
const make = () => send("MAKE", () => navigator.credentials.create({publicKey: {
  challenge, rp: {id: "example.com", name: "Example shop"},
  user: {id: bytes(q.get("user")), name: q.get("user"), displayName: q.get("user")},
  pubKeyCredParams: [{type: "public-key", alg: -7}], timeout: 120000, attestation: "none",
  authenticatorSelection: {residentKey: "required", requireResidentKey: true, userVerification: "discouraged"}}}));
const use = () => send("USE", () => navigator.credentials.get({publicKey: {
  challenge, rpId: "example.com", timeout: 120000, userVerification: "discouraged",
  allowCredentials: [{type: "public-key", id: raw(q.get("allow"))}]}}));
</script></body></html>"""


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
            if flow.request.path.startswith("/passkey-answer-"):
                with open(f"{WORK}/web-{flow.request.path.rsplit('-', 1)[1]}.json", "w") as f:
                    f.write(flow.request.get_text())
            page = WELCOME if flow.request.path == "/welcome" else PASSKEY if "/passkey" in flow.request.path else FORM
            flow.response = http.Response.make(200, page, {"Content-Type": "text/html"})
            return
        if VAULT and host == "digitalassetlinks.googleapis.com":
            log(f"LINKS {flow.request.path}")
            flow.response = http.Response.make(
                200, json.dumps({"linked": True, "maxAge": "60s", "debugString": ""}), {"Content-Type": "application/json"})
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
