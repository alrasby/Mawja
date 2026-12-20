#!/usr/bin/env python3
"""Check ELF 16 KiB compatibility and match every available release symbol by Build ID."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import tempfile
from zipfile import ZipFile

parser = argparse.ArgumentParser()
parser.add_argument("--apk", type=Path, default=Path("app/build/outputs/apk/release/app-release.apk"))
parser.add_argument("--aab", type=Path, default=Path("app/build/outputs/bundle/release/app-release.aab"))
parser.add_argument("--symbols", type=Path, default=Path("app/build/outputs/native-debug-symbols/release/native-debug-symbols.zip"))
parser.add_argument("--report", type=Path, default=Path("release-report/native-verification.json"))
args = parser.parse_args()


def elf_metadata(data):
    with tempfile.NamedTemporaryFile() as image:
        image.write(data)
        image.flush()
        output = subprocess.check_output(["readelf", "-W", "-l", "-n", "-S", image.name], text=True)
    build_id = re.search(r"Build ID:\s*([0-9a-f]+)", output)
    assert build_id, "ELF has no Build ID"
    segments = []
    for line in output.splitlines():
        fields = line.strip().split()
        if fields and fields[0] == "LOAD":
            offset, address, align = (int(fields[i], 16) for i in (1, 2, -1))
            segments.append((offset, address, align))
    return build_id[1], segments, bool(re.search(r"\.(?:symtab|debug_info)\s", output))


def native_libraries(archive):
    libraries = {}
    for member in archive.namelist():
        match = re.search(r"(?:^|/)lib/([^/]+/[^/]+\.so)$", member)
        if not match:
            continue
        key = match[1]
        build_id, segments, symbols = elf_metadata(archive.read(member))
        assert segments and all(align >= 16384 and (address-offset) % 16384 == 0
                                for offset, address, align in segments), f"16 KiB ELF alignment failed: {key}"
        assert key not in libraries, f"Duplicate native library: {key}"
        libraries[key] = {"buildId": build_id, "symbolTablePresent": symbols,
                          "minimumLoadAlignment": min(segment[2] for segment in segments)}
    return libraries


def match_symbols(archive, members, libraries):
    matches = set()
    for member in members:
        key = re.search(r"([^/]+/[^/]+\.so)(?:\.(?:dbg|sym))?$", member)
        if not key:
            continue
        build_id, _, symbol_table = elf_metadata(archive.read(member))
        assert key[1] in libraries, f"Symbols have no shipped library: {member}"
        assert symbol_table and build_id == libraries[key[1]]["buildId"], f"Invalid or mismatched symbols: {member}"
        matches.add(key[1])
    return matches


with ZipFile(args.apk) as apk, ZipFile(args.aab) as aab:
    apk_libraries = native_libraries(apk)
    bundle_libraries = native_libraries(aab)
    assert apk_libraries == bundle_libraries, "APK and AAB native libraries differ"
    bundle_symbols = match_symbols(aab, (
        member for member in aab.namelist()
        if member.startswith("BUNDLE-METADATA/com.android.tools.build.debugsymbols/")
    ), bundle_libraries)

archive_symbols = set()
if args.symbols.is_file():
    with ZipFile(args.symbols) as archive:
        archive_symbols = match_symbols(archive, archive.namelist(), bundle_libraries)

report = {
    "elfPageAlignment": "16 KiB",
    "libraries": bundle_libraries,
    "matchingBundleSymbols": sorted(bundle_symbols),
    "matchingArchiveSymbols": sorted(archive_symbols),
    "librariesWithoutBundledSymbols": sorted(bundle_libraries.keys() - bundle_symbols),
}
args.report.parent.mkdir(parents=True, exist_ok=True)
args.report.write_text(json.dumps(report, indent=2) + "\n")
print(json.dumps(report, indent=2))
