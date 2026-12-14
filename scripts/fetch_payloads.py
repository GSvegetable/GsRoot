#!/usr/bin/env python3
"""Fetch the CVE-2026-98260 payloads from the TimerRoot-vivo line.

The app carries the whole catalogue of builds, so a build needs every build of
the chain.  They live in the TimerRoot-vivo repository; this script takes them
from there and refuses anything whose md5 does not match the catalogue, so the
app can never ship a payload that is not the one that was reviewed.
"""

import hashlib
import os
import re
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOGUE = os.path.join(
    ROOT,
    "app/src/main/java/com/gongshui/timerrootassistant/root/GsPayloadCatalogue.kt",
)
TARGET = os.path.join(ROOT, "app/src/main/assets/payload")
SOURCES = [
    ("https://cdn.jsdelivr.net/gh/GSvegetable/TimerRoot-vivo@main/ipa2453/{name}", {}),
    ("https://raw.githubusercontent.com/GSvegetable/TimerRoot-vivo/main/ipa2453/{name}", {}),
    (
        "https://api.github.com/repos/GSvegetable/TimerRoot-vivo/contents/ipa2453/{name}",
        {"Accept": "application/vnd.github.raw"},
    ),
]


def catalogue_entries():
    """Every build in the catalogue with the md5 it has to arrive with."""
    text = open(CATALOGUE, encoding="utf-8").read()
    entries = re.findall(r'id = (\d+),.*?md5 = "([0-9a-f]{32})"', text, re.S)
    return [(int(build), digest) for build, digest in entries]


def fetch(name, expected):
    """Takes one payload from the first source that serves the expected bytes."""
    # The payload repository stays private, so every source that can read a
    # private repository gets the token the build keeps in its secrets. The
    # CDN cannot read private repositories and needs no token.
    token = os.environ.get("PAYLOAD_TOKEN") or os.environ.get("GITHUB_TOKEN", "")
    for template, headers in SOURCES:
        url = template.format(name=name)
        request_headers = dict(headers)
        if token and ("api.github.com" in url or "raw.githubusercontent.com" in url):
            request_headers["Authorization"] = "Bearer " + token
        try:
            request = urllib.request.Request(url, headers=request_headers)
            with urllib.request.urlopen(request, timeout=180) as response:
                data = response.read()
        except Exception as error:  # noqa: BLE001 - the next source may work
            print("    ! %s: %s" % (url, error))
            continue
        digest = hashlib.md5(data).hexdigest()
        if digest != expected:
            print("    ! %s: md5 %s, expected %s" % (url, digest, expected))
            continue
        with open(os.path.join(TARGET, name), "wb") as handle:
            handle.write(data)
        return True
    return False


def main():
    os.makedirs(TARGET, exist_ok=True)
    entries = catalogue_entries()
    if not entries:
        print("! the catalogue lists no builds")
        return 1
    print("    %d builds in the catalogue" % len(entries))
    missing = []
    for build, digest in entries:
        name = "timer_vivo%d" % build
        if fetch(name, digest):
            print("    + %s" % name)
        else:
            missing.append(name)
            print("    - %s (missing)" % name)
    if missing:
        print("! could not fetch: %s" % ", ".join(missing))
        return 1
    print("    every payload fetched and verified")
    return 0


if __name__ == "__main__":
    sys.exit(main())