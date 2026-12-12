"""Tap the first on-screen element whose text matches one of the given patterns (uiautomator dump)."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True)
    return subprocess.run(["adb", "exec-out", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout


def main(patterns, tries=6):
    for _ in range(tries):
        xml = dump()
        try:
            root = ET.fromstring(xml)
        except ET.ParseError:
            time.sleep(2)
            continue
        for node in root.iter("node"):
            label = (node.get("text") or "") + " " + (node.get("content-desc") or "")
            if any(re.search(p, label, re.I) for p in patterns):
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
                print("tap:", label.strip(), (x1 + x2) // 2, (y1 + y2) // 2)
                subprocess.run(["adb", "shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)])
                return 0
        time.sleep(2)
    print("not found:", patterns)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
