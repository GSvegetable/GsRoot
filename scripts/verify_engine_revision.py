#!/usr/bin/env python3
"""Prove that the vendored exploit engine is exactly one upstream revision.

GsRoot builds its exploit binary from a copy of the upstream engine that
lives in the repository.  A copy is only worth anything when it is known to
be the upstream code and nothing else, so this check compares every file of
the copy with the upstream revision the repository records: the git blob
hash of each file has to be the one upstream has at that revision.

A copy that was edited by hand, that drifted from the revision it claims to
be, or that lost a file, fails the build.  That is what makes the record in
UPSTREAM_REVISION mean something.

    python3 scripts/verify_engine_revision.py
"""

import argparse
import os
import subprocess
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ENGINE = os.path.join(ROOT, "third_party/lsprivilege")
LOCAL = os.path.join(ENGINE, "src")
REVISION_FILE = os.path.join(ENGINE, "UPSTREAM_REVISION")

API = "https://api.github.com/repos/LSPosed/LSPrivilege"
# The upstream tree the copy mirrors.
PREFIX = "userspace/"


def fetch(url, attempts=5):
    """Download one URL, retrying while the network is flaky."""
    last = None
    for _ in range(attempts):
        try:
            request = urllib.request.Request(
                url,
                headers={
                    "User-Agent": "GsRoot-engine-check",
                    "Accept": "application/vnd.github+json",
                },
            )
            with urllib.request.urlopen(request, timeout=120) as response:
                return response.read()
        except Exception as error:  # noqa: BLE001 - the next attempt may work
            last = error
    raise SystemExit("could not download %s: %s" % (url, last))


def upstream_tree(revision):
    """Every file of the upstream tree the copy mirrors."""
    import json

    payload = json.loads(fetch("%s/git/trees/%s?recursive=1" % (API, revision)))
    files = {}
    for entry in payload.get("tree", []):
        if entry.get("type") != "blob":
            continue
        path = entry["path"]
        if not path.startswith(PREFIX):
            continue
        files[path[len(PREFIX):]] = entry["sha"]
    if not files:
        raise SystemExit("the upstream tree at %s holds no files" % revision)
    return files


def upstream_license(revision):
    """The blob hash of the upstream license at that revision."""
    import json

    payload = json.loads(fetch("%s/git/trees/%s" % (API, revision)))
    for entry in payload.get("tree", []):
        if entry.get("path") == "LICENSE" and entry.get("type") == "blob":
            return entry["sha"]
    return None


def blob_hash(path):
    """The git blob hash of a file."""
    result = subprocess.run(
        ["git", "hash-object", path],
        capture_output=True,
        text=True,
        check=False,
    )
    return result.stdout.strip()


def local_files():
    """Every file the copy holds, relative to the copy root."""
    files = {}
    for root, _, names in os.walk(LOCAL):
        for name in names:
            path = os.path.join(root, name)
            files[os.path.relpath(path, LOCAL)] = path
    return files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--revision",
        default=None,
        help="the upstream revision to compare against",
    )
    args = parser.parse_args()

    revision = args.revision
    if revision is None:
        if not os.path.exists(REVISION_FILE):
            raise SystemExit("the engine records no upstream revision")
        with open(REVISION_FILE, encoding="utf-8") as handle:
            revision = handle.read().strip().split()[0]

    upstream = upstream_tree(revision)
    local = local_files()

    problems = []
    for relative, expected in sorted(upstream.items()):
        path = local.get(relative)
        if path is None:
            problems.append("missing from the copy: %s" % relative)
            continue
        got = blob_hash(path)
        if got != expected:
            problems.append(
                "differs from upstream: %s (%s, expected %s)" % (relative, got, expected)
            )

    for relative in sorted(set(local) - set(upstream)):
        problems.append("not part of the upstream tree: %s" % relative)

    license_sha = upstream_license(revision)
    if license_sha is not None:
        local_license = os.path.join(ENGINE, "LICENSE")
        if not os.path.exists(local_license):
            problems.append("the upstream license is not in the repository")
        else:
            got = blob_hash(local_license)
            if got != license_sha:
                problems.append(
                    "the upstream license differs: %s, expected %s" % (got, license_sha)
                )

    if problems:
        print("the vendored engine is not upstream %s:" % revision)
        for problem in problems:
            print("  " + problem)
        return 1

    print(
        "the vendored engine is upstream %s, %d files, byte for byte."
        % (revision, len(upstream))
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
