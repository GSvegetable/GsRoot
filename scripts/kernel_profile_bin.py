#!/usr/bin/env python3
"""Read the binary kernel profile format that the app ships.

The profile is the binary layout the LSPrivilege fork reads with
``--load-prebuilt-profile``: a header, the kernel release the profile belongs
to, and one section per group of offsets.  This reader is the Python twin of
``third_party/lsprivilege/src/core/profile/binary.cpp``.

It is used for two things: the sync script checks that every profile it
writes is readable and names the kernel it claims, and the CI check re-reads
the profiles inside the built APK.
"""

import struct

MAGIC = 0x0D000721  # the LSPrivilege binary profile magic
VERSION = 2
HEADER_SIZE = 16
# The component ids the orchestrator accepts.
FRONTENDS = (1, 2)
BACKENDS = (1, 2)
# The chain this app drives: the root child frontend and the
# CVE-2026-43499 backend.
FRONTEND_APP = 1
BACKEND_APP = 1


class ProfileError(Exception):
    """The bytes are not a kernel profile."""


class Profile:
    """One parsed kernel profile."""

    def __init__(self, magic, version, frontend, backend, route, release, sections, trailing):
        self.magic = magic
        self.version = version
        self.frontend = frontend
        self.backend = backend
        self.route = route
        self.release = release
        self.sections = sections
        self.trailing = trailing

    @property
    def app_chain(self):
        """Whether the app's own chain can drive this profile.

        The upstream publishes profiles for more than one exploit chain.  The
        app runs the CVE-2026-43499 chain, so a profile built for another
        backend has to stay out of the APK.
        """
        return self.frontend == FRONTEND_APP and self.backend == BACKEND_APP

    @property
    def fields(self):
        """Every offset the profile carries, flattened to one name."""
        out = {}
        for section, entries in self.sections.items():
            for key, value in entries.items():
                out["%s.%s" % (section, key)] = value
        return out

    def describe(self):
        lines = [
            "release   : %s" % self.release,
            "magic     : 0x%08x" % self.magic,
            "version   : %d" % self.version,
            "frontend  : %d" % self.frontend,
            "backend   : %d" % self.backend,
            "route     : %d" % self.route,
        ]
        for name in sorted(self.fields):
            lines.append("%-42s %d" % (name, self.fields[name]))
        return "\n".join(lines)


def parse(data):
    """Parse one profile document."""
    if len(data) < HEADER_SIZE:
        raise ProfileError("profile is shorter than its header")
    magic, = struct.unpack_from("<I", data, 0)
    version, frontend, backend, route = struct.unpack_from("<HHHH", data, 4)
    release_length, = struct.unpack_from("<H", data, 12)
    if magic != MAGIC:
        raise ProfileError("bad magic 0x%08x" % magic)
    if version != VERSION:
        raise ProfileError("unsupported profile version %d" % version)
    if HEADER_SIZE + release_length > len(data):
        raise ProfileError("the release string runs past the end of the file")
    release = data[HEADER_SIZE:HEADER_SIZE + release_length].decode("utf-8")
    offset = HEADER_SIZE + release_length
    count, = struct.unpack_from("<H", data, offset)
    offset += 2
    sections = {}
    for _ in range(count):
        if offset + 1 > len(data):
            raise ProfileError("a section header runs past the end of the file")
        name_length = data[offset]
        offset += 1
        name = data[offset:offset + name_length].decode("utf-8")
        offset += name_length
        entries, = struct.unpack_from("<I", data, offset)
        offset += 4
        values = {}
        for _ in range(entries):
            key_length = data[offset]
            offset += 1
            key = data[offset:offset + key_length].decode("utf-8")
            offset += key_length
            raw, = struct.unpack_from("<Q", data, offset)
            offset += 8
            values[key] = raw
        sections[name] = values
    return Profile(magic, version, frontend, backend, route, release, sections, len(data) - offset)


def read(path):
    """Read and parse the profile stored at [path]."""
    with open(path, "rb") as handle:
        return parse(handle.read())


if __name__ == "__main__":
    import sys
    if len(sys.argv) < 2:
        raise SystemExit("usage: kernel_profile_bin.py <profile.bin> [...]")
    for argument in sys.argv[1:]:
        print("=== %s ===" % argument)
        print(read(argument).describe())