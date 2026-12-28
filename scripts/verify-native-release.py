#!/usr/bin/env python3
"""Validate native packaging and report FULL debug-symbol coverage independently."""

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
from zipfile import ZipFile

SYMBOLS_PREFIX = "BUNDLE-METADATA/com.android.tools.build.debugsymbols/"
SECTION = re.compile(r"^\s*\[\s*\d+\]\s+(\S+)\s+\S+\s+[0-9a-f]+\s+[0-9a-f]+\s+([0-9a-f]+)", re.MULTILINE | re.IGNORECASE)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def elf_metadata(data, readelf):
    with tempfile.NamedTemporaryFile() as image:
        image.write(data)
        image.flush()
        output = subprocess.check_output(
            [readelf, "-W", "-l", "-n", "-S", image.name], text=True,
        )
    build_ids = re.findall(r"Build ID:\s*([0-9a-f]+)", output, re.IGNORECASE)
    require(len(set(build_ids)) == 1, "ELF has no unique Build ID")
    sections = {name for name, size in SECTION.findall(output) if int(size, 16)}
    segments = []
    for line in output.splitlines():
        fields = line.split()
        if fields and fields[0] == "LOAD":
            segments.append(tuple(int(fields[i], 16) for i in (1, 2, -1)))
    return {
        "buildId": build_ids[0].lower(),
        "sha256": hashlib.sha256(data).hexdigest(),
        "symbolTablePresent": ".symtab" in sections,
        "debugInfoPresent": bool(sections & {".debug_info", ".zdebug_info"}),
        "minimumLoadAlignment": min((align for _, _, align in segments), default=0),
        "elf16KiB": bool(segments) and all(
            align >= 16384 and (address - offset) % 16384 == 0
            for offset, address, align in segments
        ),
    }


def native_libraries(archive, readelf):
    libraries = {}
    for member in archive.infolist():
        match = re.search(r"(?:^|/)lib/([^/]+/[^/]+\.so)$", member.filename)
        if not match:
            continue
        key = match[1]
        require(key not in libraries, f"Duplicate native library: {key}")
        libraries[key] = elf_metadata(archive.read(member), readelf)
    return libraries


def match_symbols(archive, members, libraries, readelf, dwarfdump=None):
    matches = {}
    for member in members:
        key = re.search(r"(?:^|/)([^/]+/[^/]+\.so)(?:\.(?:dbg|sym))?$", member.filename)
        if not key:
            continue
        key = key[1]
        require(key not in matches, f"Duplicate native symbols: {member.filename}")
        require(key in libraries, f"No shipped library for {member.filename}")
        data = archive.read(member)
        metadata = elf_metadata(data, readelf)
        if dwarfdump and metadata["debugInfoPresent"]:
            with tempfile.NamedTemporaryFile() as image:
                image.write(data)
                image.flush()
                result = subprocess.run([dwarfdump, "--verify", image.name], capture_output=True, text=True)
                require(result.returncode == 0,
                        f"Invalid DWARF in {member.filename}: {result.stdout[-800:]} {result.stderr[-400:]}")
        require(metadata["buildId"] == libraries[key]["buildId"],
                f"Build ID mismatch: {member.filename}")
        require(metadata["symbolTablePresent"] or metadata["debugInfoPresent"],
                f"No genuine debug sections or static symbols: {member.filename}")
        matches[key] = {
            "entry": member.filename,
            "buildId": metadata["buildId"],
            "debugInfoPresent": metadata["debugInfoPresent"],
            "symbolTablePresent": metadata["symbolTablePresent"],
        }
    return matches


def inspect(args):
    expected = json.loads(args.prestripped.read_text())
    readelf = args.readelf or shutil.which("llvm-readelf") or "readelf"
    with ZipFile(args.apk) as apk, ZipFile(args.aab) as aab:
        apk_libraries = native_libraries(apk, readelf)
        libraries = native_libraries(aab, readelf)
        require(apk_libraries == libraries, "APK and AAB native libraries differ")
        required = {
            f"{abi}/{lib}"
            for abi in ("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
            for lib in ("libandroidx.graphics.path.so", "libdatastore_shared_counter.so")
        }
        require(required <= libraries.keys(), f"Missing JNI binaries: {sorted(required - libraries.keys())}")
        for key in required:
            require(not libraries[key]["debugInfoPresent"], f"DWARF leaked into installed binary: {key}")
        bundled = match_symbols(aab, (
            entry for entry in aab.infolist() if entry.filename.startswith(SYMBOLS_PREFIX)
        ), libraries, readelf, args.dwarfdump)

    archived = {}
    if args.symbols.is_file():
        with ZipFile(args.symbols) as archive:
            archived = match_symbols(archive, archive.infolist(), libraries, readelf)
        require(archived.keys() == libraries.keys(), "Incomplete native symbols archive")
        require(all(info["debugInfoPresent"] for info in archived.values()), "ZIP lacks FULL debug info")

    missing = []
    full = {key for key, info in bundled.items() if info["debugInfoPresent"]}
    for key in sorted(libraries.keys() - full):
        library = libraries[key]
        origin = expected.get(key, {})
        prestripped = (
            origin.get("sha256") == library["sha256"]
            and not library["symbolTablePresent"]
            and not library["debugInfoPresent"]
        )
        reason = "verified-prestripped-dependency" if prestripped else "unexplained-missing-full-symbols"
        missing.append({"library": key, "reason": reason, "origin": origin.get("origin") if prestripped else None})

    aligned = all(item["elf16KiB"] for item in libraries.values())
    total = len(libraries)
    covered = len(full)
    return {
        "elfPageAlignment": "16 KiB" if aligned else "failed",
        "elf16KiBStatus": "pass" if aligned else "fail",
        "libraries": libraries,
        "nativeLibraryCount": total,
        "bundledFullSymbolCount": covered,
        "bundledFullSymbolCoveragePercent": round(100 * covered / total, 2) if total else None,
        "symbolCompleteness": "fail" if missing else "pass",
        "knownPrestrippedOnly": bool(missing) and all(
            item["reason"] == "verified-prestripped-dependency" for item in missing
        ),
        "symbolArchivePresent": args.symbols.is_file(),
        "matchingBundleSymbols": sorted(bundled),
        "matchingArchiveSymbols": sorted(archived),
        "bundledSymbolDetails": bundled,
        "archiveSymbolDetails": archived,
        "librariesWithoutBundledSymbols": [item["library"] for item in missing],
        "missingFullSymbols": missing,
    }


def summary(report):
    coverage = report["bundledFullSymbolCoveragePercent"]
    coverage_text = "N/A, no native libraries" if coverage is None else f"{coverage}%"
    lines = [
        "### Native release verification",
        "",
        f"- ELF 16 KB alignment: **{report['elf16KiBStatus']}**",
        f"- Bundled FULL symbols: **{report['symbolCompleteness']}** "
        f"({report['bundledFullSymbolCount']}/{report['nativeLibraryCount']}, {coverage_text})",
        f"- Symbols ZIP: {'verified' if report['symbolArchivePresent'] else 'not generated'} "
        f"({len(report['matchingArchiveSymbols'])} Build ID matches)",
    ]
    lines.extend(
        f"- `{item['library']}`: {item['reason']}"
        + (f" (`{item['origin']}`)" if item["origin"] else "")
        for item in report["missingFullSymbols"]
    )
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, default=Path("app/build/outputs/apk/release/app-release.apk"))
    parser.add_argument("--aab", type=Path, default=Path("app/build/outputs/bundle/release/app-release.aab"))
    parser.add_argument("--symbols", type=Path, default=Path("app/build/outputs/native-debug-symbols/release/native-debug-symbols.zip"))
    parser.add_argument("--report", type=Path, default=Path("release-report/native-verification.json"))
    parser.add_argument("--prestripped", type=Path, default=Path(__file__).with_name("native-prestripped.json"))
    parser.add_argument("--summary", type=Path)
    parser.add_argument("--readelf")
    parser.add_argument("--dwarfdump", help="Verify the bundled DWARF with the NDK tool")
    parser.add_argument("--require-complete-symbols", action="store_true")
    args = parser.parse_args()

    if args.require_complete_symbols:
        result = json.loads(args.report.read_text())
        if result["symbolCompleteness"] != "pass":
            print("Bundled FULL native symbols are incomplete.")
            return 1
        return 0

    result = inspect(args)
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(result, indent=2) + "\n")
    rendered = summary(result)
    if args.summary:
        with args.summary.open("a") as output:
            output.write(rendered)
    print(rendered, end="")
    return 0 if result["elf16KiBStatus"] == "pass" else 1


if __name__ == "__main__":
    raise SystemExit(main())
