#!/usr/bin/env python3
"""Keep the bundled kernel profiles in step with the upstream release.

GsRoot drives the CVE-2026-43499 kernel chain, and that chain needs one
kernel profile per device: a small binary holding the offsets of the kernel
it was extracted from.  The profiles and the table of devices they belong to
are published by LSPosed/LSPrivilege.  This script takes both from there and
writes them into the app, so the app never carries a hand-copied table that
quietly falls behind the upstream.

    python3 scripts/sync_kernel_profiles.py           # write the profiles
    python3 scripts/sync_kernel_profiles.py --check   # fail when out of date
    python3 scripts/sync_kernel_profiles.py --print   # show the catalogue

The device names come from the upstream table.  A few of its cells name a
device by a family ("Xiaomi 17 / 17 Pro"), so the reader completes the
family from the row it is in, and it lifts the model codes out of the
parentheses into the alias table, because those are what a vendor puts into
ro.product.model.
"""

import argparse
import io
import json
import os
import re
import sys
import urllib.request
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kernel_profile_bin

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROFILE_DIR = os.path.join(ROOT, "app/src/main/assets/payload/profiles")
CATALOGUE = os.path.join(ROOT, "scripts/kernel_profiles.json")
GENERATED = os.path.join(
    ROOT,
    "app/src/main/java/com/gongshui/timerrootassistant/root/GsGhostLockProfiles.kt",
)

UPSTREAM = "https://github.com/LSPosed/LSPrivilege"
BUNDLE_URL = UPSTREAM + "/releases/download/pre-release/LSPrivilege-kernel-profiles.zip"
# The upstream publishes the same tree in several places.  One of them is
# always reachable, and the script tries them in turn.
DOC_URLS = [
    (
        "https://raw.githubusercontent.com/LSPosed/LSPrivilege/main"
        "/docs/kernel_profiles/SUPPORTED_DEVICES.md",
        {},
    ),
    (
        "https://cdn.jsdelivr.net/gh/LSPosed/LSPrivilege@main"
        "/docs/kernel_profiles/SUPPORTED_DEVICES.md",
        {},
    ),
    (
        "https://api.github.com/repos/LSPosed/LSPrivilege/contents"
        "/docs/kernel_profiles/SUPPORTED_DEVICES.md",
        {"Accept": "application/vnd.github.raw"},
    ),
]

# The upstream bundle carries one profile for a chain the app does not run.
# It has no device and the orchestrator would refuse it, so it stays out.
SKIP_RELEASES = {"dirtywrap-default"}

# The brand a device name starts with.  A cell that continues a family
# ("Xiaomi 17 / 17 Pro") is completed with the brand of the name before it.
BRANDS = [
    "Google Pixel", "Nothing Phone", "Red Magic", "RedMagic", "Black Shark",
    "Xiaomi", "Redmi", "REDMI", "POCO", "OnePlus", "OPPO", "vivo",
    "iQOO", "IQOO", "Samsung", "Pixel", "Motorola", "Honor", "Huawei", "TECNO",
    "Tecno", "Infinix", "Sharp", "ASUS", "Asus", "Sony", "MEIZU", "Meizu",
    "Nothing", "NX", "Lenovo", "ZTE", "Nokia", "realme", "Realme", "Google",
    "Acer", "Alcatel", "iBall", "Cubot", "Umidigi", "Fairphone", "HMD",
]
BRANDS = sorted(set(BRANDS), key=len, reverse=True)


class SyncError(Exception):
    """The upstream release does not say what it has to say."""


def fetch(url, attempts=5, headers=None):
    """Download one URL, retrying while the network is flaky."""
    last = None
    for _ in range(attempts):
        try:
            request_headers = {"User-Agent": "GsRoot-profile-sync"}
            request_headers.update(headers or {})
            request = urllib.request.Request(url, headers=request_headers)
            with urllib.request.urlopen(request, timeout=180) as response:
                return response.read()
        except Exception as error:  # noqa: BLE001 - the next attempt may work
            last = error
    raise SyncError("could not download %s: %s" % (url, last))


def fetch_any(sources, attempts=4):
    """Download from the first source that answers."""
    last = None
    for url, headers in sources:
        try:
            return fetch(url, attempts=attempts, headers=headers)
        except SyncError as error:
            last = error
    raise SyncError(str(last))


def upstream_profiles():
    """Every profile in the upstream release bundle, keyed by kernel release."""
    data = fetch(BUNDLE_URL)
    profiles = {}
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        for name in archive.namelist():
            if not name.endswith(".bin"):
                continue
            release = name[: -len(".bin")]
            profiles[release] = archive.read(name)
    if not profiles:
        raise SyncError("the upstream bundle holds no profiles")
    return profiles


def upstream_table():
    """The upstream device table: kernel release -> the cell that names it."""
    text = fetch_any(DOC_URLS).decode("utf-8")
    rows = {}
    for line in text.splitlines():
        match = re.match(r"^\|\s*\`([^\`]+)\`\s*\|(.*)\|\s*$", line)
        if not match:
            continue
        release = match.group(1).strip()
        if release.lower().startswith("kernel"):
            continue
        rows.setdefault(release, match.group(2).strip())
    if not rows:
        raise SyncError("the upstream table holds no rows")
    return rows


def brand_of(name):
    """The brand a device name starts with, or None."""
    lowered = name.lower()
    for brand in BRANDS:
        if lowered.startswith(brand.lower()):
            rest = name[len(brand):]
            if rest and rest[0] not in " -/":
                continue
            return name[: len(brand)]
    return None


def split_groups(cell):
    """Split a cell on the commas that are not inside a parenthesis."""
    groups = []
    current = []
    depth = 0
    for char in cell:
        if char == "(":
            depth += 1
        elif char == ")":
            depth = max(0, depth - 1)
        if char == "," and depth == 0:
            groups.append("".join(current))
            current = []
            continue
        current.append(char)
    groups.append("".join(current))
    return [group.strip() for group in groups if group.strip()]


def split_devices(cell):
    """The device names of one upstream cell, and the model codes in it.

    A cell names several devices with a comma and continues a family with a
    slash.  A continuation takes the brand of the name before it, so
    "Xiaomi 17 / 17 Pro" reads as two devices.  A parenthesis holds either a
    model code, which becomes an alias, or a part of the name.
    """
    cell = re.sub(r"\s*[·—–-]\s*Shizuku recommended\s*$", "", cell).strip()
    cell = re.sub(r"\s*·\s*推荐Shizuku\s*$", "", cell).strip()
    names = []
    codes = {}
    brand = None

    for group in split_groups(cell):
        group_codes = []

        def lift(match):
            inner = match.group(1).strip()
            # A chip is a note, not a name and not a model code.
            if re.match(r"^Tensor\s+G\d+$", inner, re.IGNORECASE):
                return " "
            # A short marker that starts with a digit ("3a") is part of the
            # product name; "S" in "9(S) Pro" and a firmware version are too.
            if re.match(r"^\d", inner) and len(inner) < 4:
                return match.group(0)
            # A model code carries a digit and a letter.
            if re.search(r"\d", inner) and re.search(r"[A-Za-z]", inner):
                group_codes.extend(
                    part.strip() for part in inner.split("/") if part.strip()
                )
                return " "
            return match.group(0)

        body = re.sub(r"\(([^()]*)\)", lift, group)
        group_names = []
        for part in [p.strip() for p in body.split("/") if p.strip()]:
            if brand and brand_of(part) is None:
                name = "%s %s" % (brand, part)
            else:
                name = part
            name = " ".join(name.split())
            group_names.append(name)
            found = brand_of(name)
            if found:
                brand = found
        for name in group_names:
            names.append(name)
            if not group_codes:
                continue
            aliases = codes.setdefault(name, [])
            for code in group_codes:
                if code not in aliases:
                    aliases.append(code)
    return names, codes


def resolve_cell(table, release):
    """The upstream cell for a release, tolerating a stale suffix.

    The upstream table and the upstream bundle are published together, but the
    table is written by hand and sometimes keeps an older suffix than the
    bundle, so the longest prefix that matches wins.
    """
    if release in table:
        return table[release]
    best = None
    for candidate, cell in table.items():
        if release.startswith(candidate) or candidate.startswith(release):
            if best is None or len(candidate) > len(best[0]):
                best = (candidate, cell)
    return best[1] if best else None


def uncovered_devices():
    """The devices the support catalogue lists as known but not supported.

    The list lives in the Kotlin source, and it is the one place that can go
    stale: a device that upstream publishes later is covered, and saying it
    is not would be wrong.  The names are read from the source so the check
    needs no second list to keep in step.
    """
    path = os.path.join(
        ROOT,
        "app/src/main/java/com/gongshui/timerrootassistant/root/GsSupportCatalogue.kt",
    )
    if not os.path.exists(path):
        return []
    with open(path, encoding="utf-8") as handle:
        source = handle.read()
    # Only the uncovered targets name a device with a literal; the entries
    # that are built from the profiles take it from the profile.
    return re.findall(r'device = "([^"]+)"', source)


def version_key(release):
    """The kernel version of a release, for ordering."""
    head = release.split("-", 1)[0]
    parts = []
    for piece in head.split("."):
        parts.append(int(piece) if piece.isdigit() else 0)
    return tuple(parts)


def build_catalogue(profiles, table):
    """The device table the app shows, built from the upstream release."""
    entries = []
    aliases = {}
    for release in sorted(profiles, key=lambda r: (version_key(r), r), reverse=True):
        cell = resolve_cell(table, release)
        if cell is None:
            raise SyncError("the upstream table has no row for %s" % release)
        names, codes = split_devices(cell)
        if not names:
            raise SyncError("the upstream row for %s names no device" % release)
        entries.append({"release": release, "devices": names})
        for name, model_codes in codes.items():
            aliases.setdefault(name, [])
            for code in model_codes:
                if code not in aliases[name]:
                    aliases[name].append(code)
    return {"entries": entries, "aliases": aliases}


def kotlin_string(value):
    """A Kotlin string literal."""
    return '"%s"' % value.replace("\\", "\\\\").replace('"', '\\"')


def render_kotlin(catalogue):
    """The generated Kotlin file that names every bundled profile."""
    lines = [
        "package com.gongshui.timerrootassistant.root",
        "",
        "/**",
        " * The kernel profiles the app ships, and the devices they belong to.",
        " *",
        " * Generated by scripts/sync_kernel_profiles.py from the LSPosed/LSPrivilege",
        " * release bundle.  Do not edit by hand: the sync script rewrites this file,",
        " * and the build refuses a package whose profiles are out of date.",
        " *",
        " * The names are the upstream names.  They are what the device sheet shows;",
        " * which profile runs on which device is decided by the kernel release, not",
        " * by the name, so a name that upstream words differently changes nothing but",
        " * the wording.",
        " */",
        "object GsGhostLockProfiles {",
        "",
        "    /** Every kernel release the APK can drive, newest kernel line first. */",
        "    val profiles: List<GsGhostLockCatalogue.KernelProfile> = listOf(",
    ]
    for entry in catalogue["entries"]:
        devices = ", ".join(kotlin_string(name) for name in entry["devices"])
        lines.append(
            "        GsGhostLockCatalogue.KernelProfile("
        )
        lines.append("            release = %s," % kotlin_string(entry["release"]))
        lines.append("            devices = listOf(%s)," % devices)
        lines.append(
            "            asset = %s,"
            % kotlin_string("payload/profiles/%s.bin" % entry["release"])
        )
        lines.append("        ),")
    lines += [
        "    )",
        "",
        "    /**",
        "     * Model codes vendors put into ro.product.model.",
        "     *",
        "     * A phone reports a code, not a marketing name, so the name alone is",
        "     * not enough to recognise it.",
        "     */",
        "    val aliases: Map<String, List<String>> = mapOf(",
    ]
    for name in sorted(catalogue["aliases"]):
        codes = ", ".join(kotlin_string(code) for code in catalogue["aliases"][name])
        lines.append("        %s to listOf(%s)," % (kotlin_string(name), codes))
    lines += [
        "    )",
        "}",
        "",
    ]
    return "\n".join(lines)


def write_if_changed(path, content, report, check, changes):
    """Write a file, or report that it has to change."""
    binary = isinstance(content, bytes)
    existing = None
    if os.path.exists(path):
        mode = "rb" if binary else "r"
        with open(path, mode, **({} if binary else {"encoding": "utf-8"})) as handle:
            existing = handle.read()
    if existing == content:
        return False
    if check:
        changes.append("out of date: %s" % os.path.relpath(path, ROOT))
        return True
    mode = "wb" if binary else "w"
    with open(path, mode, **({} if binary else {"encoding": "utf-8"})) as handle:
        handle.write(content)
    report.append("written: %s" % os.path.relpath(path, ROOT))
    return True


def sync(check=False):
    """Bring the bundled profiles and the generated catalogue up to date."""
    profiles = upstream_profiles()
    table = upstream_table()

    report = []
    # Notes are for the reader; only changes make the check fail.
    changes = []

    # The bundle carries profiles for more than one chain.  Only the ones the
    # app can drive may go into the APK.
    bundled = {}
    for release, data in profiles.items():
        if release in SKIP_RELEASES:
            report.append("skipped %s: it is not a device" % release)
            continue
        parsed = kernel_profile_bin.parse(data)
        if not parsed.app_chain:
            report.append("skipped %s: it belongs to another chain" % release)
            continue
        if parsed.release != release:
            raise SyncError("the profile for %s names %s" % (release, parsed.release))
        bundled[release] = data

    catalogue = build_catalogue(bundled, table)

    # A device that upstream covers is covered, whatever the local list says.
    upstream_devices = set()
    for entry in catalogue["entries"]:
        upstream_devices.update(entry["devices"])
    stale = [
        device
        for device in uncovered_devices()
        if device in upstream_devices
    ]
    if stale:
        raise SyncError(
            "the support catalogue still lists covered devices as uncovered: %s"
            % ", ".join(stale)
        )

    os.makedirs(PROFILE_DIR, exist_ok=True)
    for release in sorted(bundled):
        path = os.path.join(PROFILE_DIR, "%s.bin" % release)
        write_if_changed(path, bundled[release], report, check, changes)

    # A profile the upstream no longer publishes must not stay in the APK.
    for name in sorted(os.listdir(PROFILE_DIR)):
        if not name.endswith(".bin"):
            continue
        release = name[: -len(".bin")]
        if release in bundled:
            continue
        report.append("removed: %s" % name)
        changes.append("out of date: %s" % name)
        if not check:
            os.remove(os.path.join(PROFILE_DIR, name))

    write_if_changed(
        CATALOGUE,
        json.dumps(catalogue, ensure_ascii=False, indent=2) + "\n",
        report,
        check,
        changes,
    )
    write_if_changed(GENERATED, render_kotlin(catalogue), report, check, changes)

    devices = set()
    for entry in catalogue["entries"]:
        devices.update(entry["devices"])
    print("profiles: %d" % len(bundled))
    print("devices : %d" % len(devices))
    for line in report:
        print("  %s" % line)
    if check and changes:
        print("the bundled profiles are behind the upstream release")
        print("run: python3 scripts/sync_kernel_profiles.py")
        return 1
    return 0


def show():
    """Print the catalogue the app would ship."""
    with open(CATALOGUE, encoding="utf-8") as handle:
        catalogue = json.load(handle)
    for entry in catalogue["entries"]:
        print("%-52s %s" % (entry["release"], ", ".join(entry["devices"])))
    print("")
    print("aliases:")
    for name in sorted(catalogue["aliases"]):
        print("  %-28s %s" % (name, ", ".join(catalogue["aliases"][name])))
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--check",
        action="store_true",
        help="report what is out of date instead of writing it",
    )
    parser.add_argument(
        "--print",
        action="store_true",
        help="print the catalogue and exit",
    )
    arguments = parser.parse_args()
    if arguments.print:
        return show()
    try:
        return sync(check=arguments.check)
    except SyncError as error:
        print("! %s" % error, file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
