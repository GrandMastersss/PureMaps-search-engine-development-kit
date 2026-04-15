#!/usr/bin/python3
import os
import re
import time
import glob
import subprocess

BASE = "/home/defaultuser/android_storage/Download/GMapsToPureMaps"
PATTERN = os.path.join(BASE, "gmpm_coords*.txt")

last_coords = None
last_time = 0
coord_re = re.compile(r'^\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*$')

while True:
    try:
        files = sorted(glob.glob(PATTERN), key=os.path.getmtime)
        for path in files:
            try:
                with open(path, "r", encoding="utf-8") as f:
                    text = f.read().strip()

                m = coord_re.match(text)
                if not m:
                    continue

                lat, lon = m.group(1), m.group(2)
                coords = f"{lat},{lon}"
                now = time.time()

                if coords == last_coords and now - last_time < 3:
                    try:
                        os.remove(path)
                    except Exception:
                        pass
                    continue

                subprocess.Popen(["harbour-pure-maps", f"geo:{coords}"])
                last_coords = coords
                last_time = now

            finally:
                try:
                    if os.path.exists(path):
                        os.remove(path)
                except Exception:
                    pass

        time.sleep(0.7)
    except Exception:
        time.sleep(1.5)
