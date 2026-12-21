#!/usr/bin/env python3
"""Record the source and SHA-256 of the build files saved by GitHub Actions."""
import argparse
import hashlib
import json
import os
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("variant")
parser.add_argument("output", type=Path)
parser.add_argument("files", type=Path, nargs="+")
args = parser.parse_args()

files = sorted(args.files, key=lambda file: file.name)
if len({file.name for file in files}) != len(files):
    parser.error("Archived file names must be unique")

records = []
for file in files:
    if not file.is_file() or not file.stat().st_size:
        parser.error(f"Missing or empty build file: {file}")
    with file.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    records.append({"file": file.name, "bytes": file.stat().st_size, "sha256": digest})

provenance = {
    "schema": 1,
    "variant": args.variant,
    "repository": os.environ["GITHUB_REPOSITORY"],
    "commit": os.environ["GITHUB_SHA"],
    "ref": os.environ["GITHUB_REF"],
    "runId": os.environ["GITHUB_RUN_ID"],
    "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"],
    "files": records,
}
args.output.mkdir(parents=True, exist_ok=True)
(args.output / "provenance.json").write_text(json.dumps(provenance, indent=2) + "\n")
(args.output / "SHA256SUMS.txt").write_text(
    "".join(f"{record['sha256']}  {record['file']}\n" for record in records)
)
