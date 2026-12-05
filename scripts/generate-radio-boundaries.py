#!/usr/bin/env python3
"""Convert Natural Earth 5.1.2 1:50m admin-0 map units GeoJSON to a radio asset."""

import gzip
import json
import re
import struct
import sys
from pathlib import Path


def main(source, destination):
    features = json.loads(Path(source).read_bytes())["features"]
    countries = {}
    for feature in features:
        code = feature["properties"]["ISO_A2_EH"]
        if not re.fullmatch(r"[A-Z]{2}", code):
            continue
        geometry = feature["geometry"]
        polygons = geometry["coordinates"]
        if geometry["type"] == "Polygon":
            polygons = [polygons]
        elif geometry["type"] != "MultiPolygon":
            raise ValueError(geometry["type"])
        countries.setdefault(code, []).extend(polygons)

    with Path(destination).open("wb") as output, gzip.GzipFile(
        filename="", fileobj=output, mode="wb", mtime=0
    ) as data:
        data.write(b"MRB1")
        data.write(struct.pack(">H", len(countries)))
        for code, polygons in sorted(countries.items()):
            data.write(code.encode("ascii"))
            data.write(struct.pack(">H", len(polygons)))
            for polygon in polygons:
                data.write(struct.pack(">H", len(polygon)))
                for ring in polygon:
                    data.write(struct.pack(">H", len(ring)))
                    for lon, lat in ring:
                        data.write(struct.pack(">ii", round(lon * 10_000), round(lat * 10_000)))


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("Usage: generate-radio-boundaries.py input.geojson output.bin")
    main(*sys.argv[1:])
