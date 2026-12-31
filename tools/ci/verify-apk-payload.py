#!/usr/bin/env python3
"""Prove that alignment/test APK signing does not change any APK ZIP entry bytes."""
import argparse
import hashlib
import json
import zipfile
from pathlib import Path


def fingerprint(path):
    with zipfile.ZipFile(path) as archive:
        entries = [entry for entry in archive.infolist() if not entry.is_dir()]
        names = [entry.filename for entry in entries]
        if len(names) != len(set(names)):
            raise ValueError(f"Unexpected duplicate APK ZIP entries: {path}")
        result = {
            entry.filename: {
                "size": entry.file_size,
                "sha256": hashlib.sha256(archive.read(entry)).hexdigest(),
            }
            for entry in entries
        }
    if "AndroidManifest.xml" not in result or "classes.dex" not in result:
        raise ValueError(f"Missing manifest or DEX: {path}")
    return result


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("original", type=Path)
    parser.add_argument("comparison", type=Path)
    parser.add_argument("--write-manifest", type=Path)
    parser.add_argument("--compare-manifest", type=Path)
    options = parser.parse_args()
    original = fingerprint(options.original)
    changed = fingerprint(options.comparison)
    if original != changed:
        differing = sorted(key for key in original.keys() | changed.keys()
                           if original.get(key) != changed.get(key))
        raise SystemExit(f"APK payload mismatch: {differing[:20]}")
    if options.compare_manifest and original != json.loads(options.compare_manifest.read_text()):
        raise SystemExit("APK payload differs from the saved release fingerprint")
    if options.write_manifest:
        options.write_manifest.write_text(json.dumps(original, sort_keys=True, indent=2) + "\n")
    print(f"Verified {len(original)} identical APK ZIP entries including AndroidManifest.xml and all DEX files")


if __name__ == "__main__":
    main()
