#!/usr/bin/env python3
"""Prove that the vendored exploit engine is exactly one upstream revision.

GsRoot builds its exploit binary from a copy of the upstream engine that
lives in the repository.  A copy is only worth anything when it is known to
be the upstream code and nothing else, so this check compares every file of
the copy with the upstream revision the repository records.

The record is a manifest: one git blob hash per file, together with the
revision it belongs to.  Comparing against it needs no network, so the build
never depends on GitHub being reachable.  With --refresh the manifest is
fetched again from the upstream tree, which is how the record is renewed
when the engine is moved to a newer revision.

    python3 scripts/verify_engine_revision.py            # check, offline
    python3 scripts/verify_engine_revision.py --refresh  # renew the record
    python3 scripts/verify_engine_revision.py --check-upstream

A copy that was edited by hand, that drifted from the revision it claims to
be, or that lost a file, fails the check.
"""

import argparse
import json
import os
import subprocess
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ENGINE = os.path.join(ROOT, "third_party/lsprivilege")
LOCAL = os.path.join(ENGINE, "src")
REVISION_FILE = os.path.join(ENGINE, "UPSTREAM_REVISION")
MANIFEST = os.path.join(ENGINE, "UPSTREAM_MANIFEST")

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


def read_manifest():
    """The recorded blob hashes, as a mapping of path to hash."""
    recorded = {}
    with open(MANIFEST, encoding="utf-8") as handle:
        for line in handle:
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            digest, _, path = line.partition("  ")
            recorded[path] = digest
    return recorded


def write_manifest(revision, files, license_sha):
    """Record the upstream tree, so the check needs no network later."""
    lines = [
        "# The upstream tree %s mirrors, one git blob hash per file." % revision,
        "# Recorded by scripts/verify_engine_revision.py --refresh.",
    ]
    for path in sorted(files):
        lines.append("%s  %s" % (files[path], path))
    if license_sha:
        lines.append("")
        lines.append("# The upstream license, at the repository root.")
        lines.append("%s  ../LICENSE" % license_sha)
    with open(MANIFEST, "w", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--refresh",
        action="store_true",
        help="fetch the upstream tree again and record it",
    )
    parser.add_argument(
        "--check-upstream",
        action="store_true",
        help="also compare the record with the upstream tree right now",
    )
    args = parser.parse_args()

    if args.refresh:
        if not os.path.exists(REVISION_FILE):
            raise SystemExit("the engine records no upstream revision")
        with open(REVISION_FILE, encoding="utf-8") as handle:
            revision = handle.read().strip().split()[0]
        files = upstream_tree(revision)
        write_manifest(revision, files, upstream_license(revision))
        print("recorded the upstream tree of %s: %d files." % (revision, len(files)))
        return 0

    if not os.path.exists(REVISION_FILE):
        raise SystemExit("the engine records no upstream revision")
    with open(REVISION_FILE, encoding="utf-8") as handle:
        revision = handle.read().strip().split()[0]

    if not os.path.exists(MANIFEST):
        raise SystemExit("the engine records no upstream manifest")

    recorded = read_manifest()
    local = local_files()

    problems = []
    for relative, expected in sorted(recorded.items()):
        if relative == "../LICENSE":
            path = os.path.join(ENGINE, "LICENSE")
        else:
            path = local.get(relative)
        if path is None or not os.path.exists(path):
            problems.append("missing from the copy: %s" % relative)
            continue
        got = blob_hash(path)
        if got != expected:
            problems.append(
                "differs from upstream: %s (%s, expected %s)" % (relative, got, expected)
            )

    for relative in sorted(set(local) - set(recorded) - {"../LICENSE"}):
        problems.append("not part of the upstream tree: %s" % relative)

    if problems:
        print("the vendored engine is not upstream %s:" % revision)
        for problem in problems:
            print("  " + problem)
        return 1

    print(
        "the vendored engine is upstream %s, %d files, byte for byte."
        % (revision, len(recorded) - 1)
    )

    if args.check_upstream:
        try:
            files = upstream_tree(revision)
        except SystemExit as error:
            print("! the upstream tree could not be read: %s" % error)
            return 1
        if files != {k: v for k, v in recorded.items() if k != "../LICENSE"}:
            print("! the record does not match the upstream tree any more.")
            print("  run: python3 scripts/verify_engine_revision.py --refresh")
            return 1
        print("the record matches the upstream tree.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
