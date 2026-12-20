#!/usr/bin/env python3
"""Verify the kernel profiles inside the APK.

The app picks the profile that matches the kernel it reads from the device,
so a profile that is corrupt, that names another kernel, or that belongs to
another exploit chain would send the chain at the wrong offsets.  This check
proves that every profile in the package is the one the repository holds and
that each one names the kernel it is filed under.

It also proves the package carries every profile the catalogue names, so a
profile cannot be dropped from the APK while its row stays in the table.
"""

import argparse
import json
import os
import sys
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kernel_profile_bin

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROFILE_DIR = os.path.join(ROOT, "app/src/main/assets/payload/profiles")
CATALOGUE = os.path.join(ROOT, "scripts/kernel_profiles.json")


def load_catalogue(path):
    """The releases the catalogue names."""
    with open(path, encoding="utf-8") as handle:
        catalogue = json.load(handle)
    return [entry["release"] for entry in catalogue["entries"]]


def bundled_releases(directory):
    """The releases the repository holds a profile for."""
    return sorted(
        name[: -len(".bin")]
        for name in os.listdir(directory)
        if name.endswith(".bin")
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "apk",
        nargs="?",
        default="app/build/outputs/apk/debug/app-debug.apk",
        help="the APK to look into",
    )
    parser.add_argument(
        "--catalogue",
        default=CATALOGUE,
        help="the catalogue to read the releases from",
    )
    parser.add_argument(
        "--profile-dir",
        default=PROFILE_DIR,
        help="the directory the repository keeps its profiles in",
    )
    args = parser.parse_args()

    releases = load_catalogue(args.catalogue)
    held = bundled_releases(args.profile_dir)
    if sorted(releases) != held:
        missing = sorted(set(releases) - set(held))
        extra = sorted(set(held) - set(releases))
        if missing:
            print("the catalogue names profiles the repository lacks: %s" % ", ".join(missing))
        if extra:
            print("the repository holds profiles the catalogue does not name: %s" % ", ".join(extra))
        return 1

    with zipfile.ZipFile(args.apk) as archive:
        entries = set(archive.namelist())
        for release in releases:
            asset = "assets/payload/profiles/%s.bin" % release
            if asset not in entries:
                print("the APK does not carry %s" % asset)
                return 1
            packaged = archive.read(asset)
            with open(os.path.join(args.profile_dir, "%s.bin" % release), "rb") as handle:
                original = handle.read()
            if packaged != original:
                print("%s: the APK does not carry the profile the repository holds" % asset)
                return 1
            try:
                parsed = kernel_profile_bin.parse(packaged)
            except kernel_profile_bin.ProfileError as error:
                print("%s: %s" % (asset, error))
                return 1
            if parsed.release != release:
                print("%s: the profile names %s" % (asset, parsed.release))
                return 1
            if not parsed.app_chain:
                print("%s: the profile belongs to another exploit chain" % asset)
                return 1

    print("%d kernel profiles verified inside the APK." % len(releases))
    return 0


if __name__ == "__main__":
    sys.exit(main())
