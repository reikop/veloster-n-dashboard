#!/usr/bin/env python3
"""Generate shared/src/com/veloster/vehicle/TaxiZoneData.java: the taxi business areas (사업구역) the meter tells apart.

Source: vuski/admdongkor sgg_<date>.parquet (시군구 boundaries, EPSG:5179), itself derived from Statistics Korea SGIS
(KOGL Type 1, CC BY 4.0 for the modifications). Needs shapely, pyarrow and pyproj (a throwaway venv is fine):

    python scripts/taxi_zones.py sgg_20261001.parquet

One zone per special / metropolitan city and Sejong and Jeju (the whole city or island is one fare area), one per 시 or 군
in the provinces (일반구 merged into their 시). Since the 2026 merger the old Gwangju districts sit in 전남광주통합특별시;
the fare table still lists 광주 and 전남 apart, so those five 구 become the 광주 zone. Rings are simplified to SIMPLIFY_M
and coded as Google polyline strings (1e-5 degrees). Each ring has its own inclusive bounding box, computed from
the same rounded coordinates as the polyline. Keep the original zone order for overlapping boundaries.
"""
import re
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TARGET = ROOT / "shared/src/com/veloster/vehicle/TaxiZoneData.java"
SIMPLIFY_M = 200
MIN_PART_M2 = 3e6   # islands smaller than this are dropped (a zone keeps at least its biggest part)
# Fare-table name (TaxiTariff) per 시도 code; metropolitan ones are one zone each.
WHOLE = {"11": "서울", "26": "부산", "27": "대구", "28": "인천", "30": "대전", "31": "울산", "36": "세종", "50": "제주"}
PROVINCE = {"41": "경기", "51": "강원", "43": "충북", "44": "충남", "52": "전북", "47": "경북", "48": "경남", "12": "전남"}
GWANGJU = {"12210", "12240", "12270", "12300", "12330"}   # 동구 서구 남구 북구 광산구 of the old 광주광역시


def zone_of(row):
    sido, code, name = row["sidocd"], row["sggcd"], row["sggnm"]
    if sido in WHOLE:
        return WHOLE[sido], WHOLE[sido]
    if code in GWANGJU:
        return "광주", "광주"
    m = re.match(r"^(\S+?시)\S+구$", name)   # 수원시장안구 -> 수원시
    return PROVINCE[sido], m.group(1) if m else name


def polyline(points):
    out, plat, plon = [], 0, 0
    for ilat, ilon in points:
        for d in (ilat - plat, ilon - plon):
            v = ~(d << 1) if d < 0 else d << 1
            while v >= 0x20:
                out.append(chr((0x20 | (v & 0x1F)) + 63))
                v >>= 5
            out.append(chr(v + 63))
        plat, plon = ilat, ilon
    return "".join(out)


def java_string(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def main():
    import pyarrow.parquet as pq
    import shapely
    from pyproj import Transformer
    from shapely.ops import unary_union

    table = pq.read_table(sys.argv[1])
    geoms = shapely.from_wkb(table.column("geom").to_pylist())
    rows = table.drop(["geom"]).to_pylist()
    parts = defaultdict(list)
    for row, geom in zip(rows, geoms):
        parts[zone_of(row)].append(geom)
    to_wgs = Transformer.from_crs("EPSG:5179", "EPSG:4326", always_xy=True).transform
    zones, points = [], 0
    for (tariff, name), gs in sorted(parts.items()):
        merged = unary_union(gs).buffer(0).simplify(SIMPLIFY_M, preserve_topology=True)
        polys = sorted(getattr(merged, "geoms", [merged]), key=lambda p: -p.area)
        polys = [p for i, p in enumerate(polys) if i == 0 or p.area >= MIN_PART_M2]
        rings = []
        for p in polys:
            for ring in [p.exterior, *p.interiors]:
                xs, ys = to_wgs(*zip(*ring.coords[:-1]))
                pts = [(round(lat * 1e5), round(lon * 1e5)) for lon, lat in zip(xs, ys)]
                if len(pts) >= 3:
                    rings.append(pts)
                    points += len(pts)
        zones.append((tariff, name, rings))
    TARGET.write_text(render(zones, Path(sys.argv[1]).name), encoding="utf-8")
    print(f"{len(zones)} zones, {points} points, {TARGET.stat().st_size} bytes -> {TARGET.relative_to(ROOT)}")


def render(zones, source):
    bounds, rings = [], []
    for z, (_, _, parts) in enumerate(zones):
        for part in parts:
            ys, xs = zip(*part)
            bounds.append((z, min(ys), min(xs), max(ys), max(xs), len(part)))
            rings.append(polyline(part))

    def cases(values):
        return "\n".join(f"            case {i}: return {java_string(s)};" for i, s in enumerate(values))

    # Separate classes keep verification of the first fix local even on old Android runtimes.
    group_size = 16
    groups, dispatch = [], []
    for start in range(0, len(rings), group_size):
        group = start // group_size
        statements = cases(rings[start:start + group_size])
        dispatch.append(f"            case {group}: return Rings{group}.get(index % {group_size});")
        groups.append(f"""    private static final class Rings{group} {{
        static String get(int i){{
            switch(i){{
{statements}
            default: throw new IndexOutOfBoundsException();
            }}
        }}
    }}""")
    group_code = "\n".join(groups)
    dispatch_code = "\n".join(dispatch)
    boxes = "\n".join("        " + ",".join(map(str, b)) + "," for b in bounds)
    tariffs = ",".join(java_string(t) for t, _, _ in zones)
    return f"""// Generated by scripts/taxi_zones.py from {source}. Do not edit.
package com.veloster.vehicle;

/**
 * Taxi business areas. Boundaries: Statistics Korea SGIS (https://sgis.kostat.go.kr, KOGL Type 1) as modified by
 * vuski/admdongkor (https://github.com/vuski/admdongkor, CC BY 4.0); simplified to {SIMPLIFY_M} m here.
 */
final class TaxiZoneData {{
    private TaxiZoneData(){{}}
    static final int SOUTH={min(b[1] for b in bounds)}, WEST={min(b[2] for b in bounds)};
    static final int NORTH={max(b[3] for b in bounds)}, EAST={max(b[4] for b in bounds)};
    static final String[] TARIFFS={{{tariffs}}};
    // Zone, south, west, north, east (1e-5 degrees), point count. Rings are grouped by zone.
    static final int STRIDE=6;
    static final int[] BOXES={{
{boxes}
    }};

    // Resolve each literal on demand. An array of all the strings would load every island at the first fix.
    static String ring(int index){{
        switch(index / {group_size}){{
{dispatch_code}
            default: throw new IndexOutOfBoundsException();
        }}
    }}

{group_code}

    static String name(int zone){{
        switch(zone){{
{cases(n for _, n, _ in zones)}
            default: throw new IndexOutOfBoundsException();
        }}
    }}
}}
"""


if __name__ == "__main__":
    main()
