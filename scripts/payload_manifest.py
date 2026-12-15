#!/usr/bin/env python3
"""Read the payload catalogue of the app into a machine readable list.

The catalogue is the Kotlin file that names every build of the chain with
the md5 it has to arrive with.  The download and the verification both read
it through this module, so the two can never disagree about which file
belongs to which build.

The parser is strict on purpose: a build without an md5, or with a profile
but without its md5, is an error rather than a build that silently borrows
the digest of the next one.
"""

import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOGUE = os.path.join(
    ROOT,
    "app/src/main/java/com/gongshui/timerrootassistant/root/GsPayloadCatalogue.kt",
)

# The data class itself is not a build: the name is only read where it is
# used as a constructor.
CONSTRUCTOR = re.compile(r"(?<!class )GsPayloadVersion\(")
ID = re.compile(r"\bid\s*=\s*(\d+)")
MD5 = re.compile(r'\bmd5\s*=\s*"([0-9a-f]{32})"')
CONF_ASSET = re.compile(r'\bconfAsset\s*=\s*"([^"]+)"')
CONF_MD5 = re.compile(r'\bconfMd5\s*=\s*"([0-9a-f]{32})"')


class ManifestError(Exception):
    """The catalogue does not say what it has to say."""


class Entry:
    """One build of the chain, as the catalogue names it."""

    def __init__(self, build, digest, conf_asset=None, conf_digest=None):
        self.build = build
        self.md5 = digest
        self.conf_asset = conf_asset
        self.conf_md5 = conf_digest

    @property
    def asset(self):
        """The file name the payload takes on the device."""
        return "timer_vivo%d" % self.build

    @property
    def package_asset(self):
        """The path of the payload inside the APK."""
        return "assets/payload/%s" % self.asset

    @property
    def profile_package_asset(self):
        """The path of the kernel profile inside the APK."""
        if not self.conf_asset:
            return None
        return "assets/%s" % self.conf_asset

    def __repr__(self):
        return "Entry(build=%d, md5=%s)" % (self.build, self.md5)


def _blocks(text):
    """The argument list of every build in the catalogue."""
    for match in CONSTRUCTOR.finditer(text):
        depth = 0
        for index in range(match.end() - 1, len(text)):
            char = text[index]
            if char == "(":
                depth += 1
            elif char == ")":
                depth -= 1
                if depth == 0:
                    yield text[match.end():index]
                    break


def manifest_entries(catalogue=CATALOGUE):
    """Every build the catalogue names, in the order it names them."""
    with open(catalogue, encoding="utf-8") as handle:
        text = handle.read()

    entries = []
    for block in _blocks(text):
        build_match = ID.search(block)
        md5_match = MD5.search(block)
        if build_match is None:
            raise ManifestError("a build in the catalogue has no id")
        if md5_match is None:
            raise ManifestError(
                "build %s in the catalogue has no md5" % build_match.group(1)
            )
        conf_asset_match = CONF_ASSET.search(block)
        conf_md5_match = CONF_MD5.search(block)
        conf_asset = conf_asset_match.group(1) if conf_asset_match else None
        conf_md5 = conf_md5_match.group(1) if conf_md5_match else None
        if conf_asset and not conf_md5:
            raise ManifestError(
                "build %s names a kernel profile without its md5"
                % build_match.group(1)
            )
        entries.append(
            Entry(
                build=int(build_match.group(1)),
                digest=md5_match.group(1),
                conf_asset=conf_asset,
                conf_digest=conf_md5,
            )
        )

    if not entries:
        raise ManifestError("the catalogue lists no builds")

    seen = {}
    for entry in entries:
        if entry.build in seen:
            raise ManifestError("build %s is listed twice" % entry.build)
        seen[entry.build] = entry
    return entries


def profile_digests(entries=None):
    """Every md5 the catalogue names for a kernel profile."""
    if entries is None:
        entries = manifest_entries()
    return set(entry.conf_md5 for entry in entries if entry.conf_md5)


if __name__ == "__main__":
    for entry in manifest_entries():
        print(entry.build, entry.md5, entry.conf_md5 or "-")
