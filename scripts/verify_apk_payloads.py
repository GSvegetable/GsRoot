#!/usr/bin/env python3
"""Verify that the payloads inside the APK are the ones the catalogue names.

The app verifies the same md5 again on the device before it runs anything;
this is the half of that check that happens on the build machine.
"""

import argparse
import hashlib
import sys
import zipfile

from payload_manifest import CATALOGUE, manifest_entries, profile_digests


def read_asset(apk, path):
    """The bytes of one file inside the APK."""
    with zipfile.ZipFile(apk) as archive:
        try:
            return archive.read(path)
        except KeyError:
            raise SystemExit("the APK does not carry %s" % path)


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
        help="the catalogue to read the builds from",
    )
    args = parser.parse_args()

    entries = manifest_entries(args.catalogue)
    for entry in entries:
        data = read_asset(args.apk, entry.package_asset)
        got = hashlib.md5(data).hexdigest()
        if got != entry.md5:
            print(
                "payload %s: md5 %s, expected %s"
                % (entry.asset, got, entry.md5)
            )
            return 1
    print("%d payloads verified inside the APK." % len(entries))

    digests = profile_digests(entries)
    profiles = sorted(
        set(
            entry.profile_package_asset
            for entry in entries
            if entry.profile_package_asset
        )
    )
    for path in profiles:
        data = read_asset(args.apk, path)
        got = hashlib.md5(data).hexdigest()
        if got not in digests:
            print("%s: md5 %s is not one the catalogue names" % (path, got))
            return 1
        print("kernel profile verified: %s" % got)

    return 0


if __name__ == "__main__":
    sys.exit(main())
