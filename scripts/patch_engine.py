#!/usr/bin/env python3
"""Apply GsRoot's own changes to the vendored exploit engine.

The engine in the repository is the upstream code, byte for byte, at the
revision third_party/lsprivilege/UPSTREAM_REVISION records.  The few changes
GsRoot needs on top of it live as patches next to it, so that the difference
between upstream and this app is one file per change instead of an edited
tree nobody can audit.

The script is idempotent: a patch that is already applied is skipped, and a
patch that does not apply is an error rather than a silent no-op.

    python3 scripts/patch_engine.py
"""

import glob
import os
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATCH_DIR = os.path.join(ROOT, "third_party/lsprivilege/patches")


def git_apply(patch, reverse=False):
    """Run git apply on one patch; returns the exit code."""
    command = ["git", "-C", ROOT, "apply"]
    if reverse:
        command.append("--reverse")
    command.append("--check")
    command.append(patch)
    result = subprocess.run(command, capture_output=True, text=True, check=False)
    return result.returncode, result.stderr


def main():
    patches = sorted(glob.glob(os.path.join(PATCH_DIR, "*.patch")))
    if not patches:
        print("the engine has no GsRoot patches to apply.")
        return 0

    applied = 0
    for patch in patches:
        name = os.path.relpath(patch, ROOT)
        code, _ = git_apply(patch, reverse=True)
        if code == 0:
            print("  already applied: %s" % name)
            continue
        code, error = git_apply(patch)
        if code != 0:
            print("! %s does not apply:" % name)
            print(error.strip())
            print("the engine is not the revision the patches were made for.")
            return 1
        subprocess.run(
            ["git", "-C", ROOT, "apply", patch],
            check=True,
            capture_output=True,
            text=True,
        )
        applied += 1
        print("  applied: %s" % name)

    if applied:
        print("%d patch(es) applied to the engine." % applied)
    else:
        print("the engine already carries every GsRoot patch.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
