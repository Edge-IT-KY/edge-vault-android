"""A throwaway Vaultwarden with one throwaway account, for tests that need a signed-in vault.

The live server is never used: min_json_proxy.py sends the app's vault.edgeitky.com traffic here. The account and
its random password exist only inside the job. Needs docker and the "cryptography" package.
"""
import base64
import hashlib
import hmac
import json
import os
import secrets
import subprocess
import time
import urllib.parse
import urllib.request

from cryptography.hazmat.primitives import hashes, padding, serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives.ciphers import Cipher, algorithms, modes
from cryptography.hazmat.primitives.kdf.hkdf import HKDFExpand

IMAGE = "vaultwarden/server:1.37.5"  # the version the live server runs
PORT = 8081
URL = f"http://127.0.0.1:{PORT}"
ITERATIONS = 600000


def b64(data):
    return base64.b64encode(data).decode()


def encrypt(data, key):
    """Bitwarden "type 2" string: AES-256-CBC, then HMAC-SHA256."""
    iv = os.urandom(16)
    pad = padding.PKCS7(128).padder()
    enc = Cipher(algorithms.AES(key[:32]), modes.CBC(iv)).encryptor()
    ct = enc.update(pad.update(data) + pad.finalize()) + enc.finalize()
    return f"2.{b64(iv)}|{b64(ct)}|{b64(hmac.new(key[32:], iv + ct, hashlib.sha256).digest())}"


def decrypt(text, key):
    iv, ct, mac = (base64.b64decode(p) for p in text.removeprefix("2.").split("|"))
    if not hmac.compare_digest(mac, hmac.new(key[32:], iv + ct, hashlib.sha256).digest()):
        raise ValueError("wrong key")
    dec = Cipher(algorithms.AES(key[:32]), modes.CBC(iv)).decryptor()
    unpad = padding.PKCS7(128).unpadder()
    return unpad.update(dec.update(ct) + dec.finalize()) + unpad.finalize()


class TestServer:
    def __init__(self):
        self.email = "tester@example.com"
        self.password = secrets.token_hex(10)
        master = hashlib.pbkdf2_hmac("sha256", self.password.encode(), self.email.encode(), ITERATIONS)
        self.login_hash = b64(hashlib.pbkdf2_hmac("sha256", master, self.password.encode(), 1))
        self.wrap_key = b"".join(HKDFExpand(hashes.SHA256(), 32, info).derive(master) for info in (b"enc", b"mac"))
        self.key = os.urandom(64)

    def start(self):
        subprocess.run(
            ["docker", "run", "-d", "--rm", "--name", "vaulttest", "-p", f"127.0.0.1:{PORT}:80",
             "-e", "I_REALLY_WANT_VOLATILE_STORAGE=true", "-e", "SIGNUPS_ALLOWED=true", "-e", "DOMAIN=https://vault.edgeitky.com", IMAGE],
            check=True, stdout=subprocess.DEVNULL,
        )
        for _ in range(60):
            try:
                urllib.request.urlopen(f"{URL}/alive", timeout=2)
                break
            except OSError:
                time.sleep(1)
        pair = rsa.generate_private_key(65537, 2048)
        private = pair.private_bytes(serialization.Encoding.DER, serialization.PrivateFormat.PKCS8,
                                     serialization.NoEncryption())
        public = pair.public_key().public_bytes(serialization.Encoding.DER,
                                                serialization.PublicFormat.SubjectPublicKeyInfo)
        token = self.request("/identity/accounts/register/send-verification-email",
                             {"email": self.email, "name": "Tester", "receiveMarketingEmails": False})
        self.request("/identity/accounts/register/finish", {
            "email": self.email, "emailVerificationToken": token, "masterPasswordHash": self.login_hash,
            "masterPasswordHint": None, "kdf": 0, "kdfIterations": ITERATIONS,
            "userSymmetricKey": encrypt(self.key, self.wrap_key),
            "userAsymmetricKeys": {"publicKey": b64(public), "encryptedPrivateKey": encrypt(private, self.key)},
        })

    def request(self, path, body=None, form=False, token=None):
        data = None
        headers = {"Content-Type": "application/x-www-form-urlencoded" if form else "application/json"}
        if body is not None:
            data = (urllib.parse.urlencode(body) if form else json.dumps(body)).encode()
        if token:
            headers["Authorization"] = f"Bearer {token}"
        with urllib.request.urlopen(urllib.request.Request(URL + path, data, headers), timeout=20) as response:
            text = response.read().decode()
            return json.loads(text) if text[:1] in ('{', '[', '"') else text

    def logins(self):
        """What the app really saved: name, username and addresses of every login, decrypted."""
        token = self.request("/identity/connect/token", {
            "grant_type": "password", "username": self.email, "password": self.login_hash, "scope": "api offline_access",
            "client_id": "cli", "deviceType": 8, "deviceIdentifier": "00000000-0000-4000-8000-000000000001",
            "deviceName": "test",
        }, form=True)["access_token"]
        found = []
        for item in self.request("/api/sync", token=token)["ciphers"]:
            key = decrypt(item["key"], self.key) if item.get("key") else self.key
            login = item.get("login") or {}
            found.append({
                "name": decrypt(item["name"], key).decode(),
                "username": decrypt(login["username"], key).decode() if login.get("username") else None,
                "uris": [decrypt(u["uri"], key).decode() for u in login.get("uris") or []],
            })
        return found


if __name__ == "__main__":
    server = TestServer()
    server.start()
    print(server.logins())
