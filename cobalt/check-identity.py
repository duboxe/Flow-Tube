#!/usr/bin/env python3
"""Flow Tube: validate branding assets for native Cobalt packaging.

Only validates the asset files. This does not build or execute Cobalt.
"""
from pathlib import Path
import struct
import sys

ROOT = Path(__file__).resolve().parents[1]
ASSETS = {
    "icon": ROOT / "Flow_Tube_icone_original.png",
    "banner": ROOT / "Flow_Tube_banner_original.png",
}

def png_dimensions(path: Path) -> tuple[int, int]:
    with path.open("rb") as f:
        header = f.read(24)
    if len(header) != 24 or header[:8] != bytes.fromhex("89504e470d0a1a0a") or header[12:16] != b"IHDR":
        raise ValueError(f"{path.name}: not a valid PNG header")
    width, height = struct.unpack(">II", header[16:24])
    if width < 64 or height < 64 or width > 8192 or height > 8192:
        raise ValueError(f"{path.name}: unexpected dimensions {width}x{height}")
    return width, height

def main() -> int:
    for name, path in ASSETS.items():
        if not path.is_file():
            print(f"MISSING {name}: {path}", file=sys.stderr)
            return 1
        try:
            w, h = png_dimensions(path)
        except ValueError as exc:
            print(exc, file=sys.stderr)
            return 1
        print(f"{name}: {w}x{h} PNG ({path.stat().st_size:,} bytes)")
        if name == "banner" and w <= h:
            print("WARNING: TV banner should be landscape.", file=sys.stderr)
    print("Flow Tube branding assets: OK")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
