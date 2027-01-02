"""Prints the failed tests of JUnit XML reports. Usage: print_test_failures.py <folder> [lines per failure]"""
import pathlib
import sys
import xml.etree.ElementTree as ET

lines = int(sys.argv[2]) if len(sys.argv) > 2 else 12
for f in sorted(pathlib.Path(sys.argv[1]).rglob("*.xml")):
    try:
        root = ET.parse(f).getroot()
    except ET.ParseError:
        continue
    for case in root.iter("testcase"):
        for bad in list(case.findall("failure")) + list(case.findall("error")):
            print("TEST FAILED", case.get("classname"), case.get("name"))
            print("\n".join("    " + x for x in (bad.text or bad.get("message") or "").splitlines()[:lines]))
