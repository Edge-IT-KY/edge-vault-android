#!/usr/bin/env python3
"""Edge IT Vault fork: replaces the upstream product name in the app's UI strings.

    python3 scripts/edge/rebrand_strings.py

Only string *values* in res/values*/strings.xml change. Resource names (for example
login_to_bitwarden) stay as they are, so the Kotlin code and future upstream merges keep working.
Mentions of Bitwarden's separate Authenticator app and Bitwarden's own domains/products that
we do not host are left alone. Safe to re-run after merging a new upstream release.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BRAND = "Edge IT Vault"

# Phrases that must keep the Bitwarden name (they refer to Bitwarden's own products/services).
PROTECT = [
    r"Bitwarden Authenticator",
    r"Bitwarden Secrets Manager",
    r"Bitwarden Inc\.?",
    r"Bitwarden, Inc\.?",
]

# Ordered: longer phrases first.
RULES = [
    (re.compile(r"\bBitwarden Password Manager\b"), BRAND),
    (re.compile(r"\bBitwarden (?:web )?vault\b", re.I), BRAND),
    (re.compile(r"\bBitwarden Send\b"), "Send"),
    (re.compile(r"\bBitwarden\b"), BRAND),
    (re.compile(r"\bBITWARDEN\b"), BRAND.upper()),
    # Inflected forms in other languages (Czech "Bitwardenu", Polish "Bitwardena", ...).
    (re.compile(r"Bitwarden[^\W\d_]+"), BRAND),
    (re.compile(r"(?<![\w.])bitwarden(?!\w)"), BRAND),
    (re.compile(r"Bitwarden"), BRAND),
]

STRING_RE = re.compile(r"(<(string|item)\b[^>]*>)(.*?)(</\2>)", re.S)
PROTECT_RE = re.compile("|".join(PROTECT))


def rebrand_text(text: str) -> str:
    # Keep URLs and e-mail addresses untouched.
    pieces = re.split(r"(https?://\S+|\S+@\S+|\b[\w.-]*bitwarden\.(?:com|eu|net|pw)\S*)", text)
    out = []
    for i, piece in enumerate(pieces):
        if i % 2:
            out.append(piece)
            continue
        protected = PROTECT_RE.split(piece)
        keep = PROTECT_RE.findall(piece)
        fixed = []
        for j, part in enumerate(protected):
            for rx, to in RULES:
                part = rx.sub(to, part)
            fixed.append(part)
            if j < len(keep):
                fixed.append(keep[j])
        out.append("".join(fixed))
    return "".join(out)


def main():
    files = changed = 0
    for path in sorted(ROOT.glob("*/src/main/res/values*/strings.xml")):
        files += 1
        src = path.read_text(encoding="utf-8")
        out = STRING_RE.sub(lambda m: m.group(1) + rebrand_text(m.group(3)) + m.group(4), src)
        if out != src:
            path.write_text(out, encoding="utf-8")
            changed += 1
    print(f"strings files: {files}, changed: {changed}")


if __name__ == "__main__":
    main()
