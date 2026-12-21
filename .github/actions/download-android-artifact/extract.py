"""Extract a single APK or AAB from a digest-verified Actions artifact."""

import re
import shutil
import sys
from pathlib import Path
from zipfile import ZipFile


def extract(staging: Path, destination: Path) -> None:
    archives = list(staging.iterdir())
    if len(archives) != 1:
        raise ValueError("Expected one downloaded artifact archive")

    with ZipFile(archives[0]) as archive:
        members = archive.infolist()
        if len(members) != 1 or not re.fullmatch(r"[\w.-]+\.(apk|aab)", members[0].filename):
            raise ValueError("Expected one top-level Android package")
        member = members[0]
        if member.file_size == 0:
            raise ValueError("Android package is empty")

        destination.mkdir(parents=True, exist_ok=True)
        with archive.open(member) as source, (destination / member.filename).open("xb") as target:
            shutil.copyfileobj(source, target)


if __name__ == "__main__":
    extract(Path(sys.argv[1]), Path(sys.argv[2]))
