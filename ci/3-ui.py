#!/usr/bin/env python3
"""ui.py dump | tap TEXT [index] | count-cards | has TEXT   (uiautomator-based, no instrumentation)"""
import subprocess, sys, re, time
import xml.etree.ElementTree as ET
def sh(*a):
    return subprocess.run(["adb"]+list(a), capture_output=True, text=True).stdout
def dump():
    for _ in range(5):
        sh("shell","uiautomator","dump","/sdcard/w.xml")
        x = sh("exec-out","cat","/sdcard/w.xml")
        try: return ET.fromstring(x)
        except Exception: time.sleep(1)
    raise SystemExit("no ui dump")
def nodes(root):
    for n in root.iter("node"):
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds",""))
        if m: yield n, tuple(map(int,m.groups()))
cmd = sys.argv[1]
r = dump()
if cmd == "tap":
    want = sys.argv[2]; idx = int(sys.argv[3]) if len(sys.argv)>3 else 0
    hits = [b for n,b in nodes(r) if n.get("text")==want or n.get("content-desc")==want]
    if len(hits) <= idx: print("NOTFOUND", want, len(hits)); sys.exit(2)
    b = hits[idx]; x=(b[0]+b[2])//2; y=(b[1]+b[3])//2
    sh("shell","input","tap",str(x),str(y)); print("TAP", want, x, y)
elif cmd == "chip":
    want = sys.argv[2]
    for attempt in range(6):
        hits = [b for n,b in nodes(r) if n.get("text")==want]
        if hits:
            b=hits[0]; x=(b[0]+b[2])//2; y=(b[1]+b[3])//2
            sh("shell","input","tap",str(x),str(y)); print("TAP chip", want, x, y); sys.exit(0)
        if attempt < 3: sh("shell","input","swipe","60","185","300","185","250")
        else: sh("shell","input","swipe","300","185","60","185","250")
        time.sleep(1); r = dump()
    print("NOTFOUND chip", want); sys.exit(2)
elif cmd == "tap-class":
    cls = sys.argv[2]
    hits = [b for n,b in nodes(r) if n.get("class")==cls]
    if not hits: print("NOTFOUND", cls); sys.exit(2)
    b = hits[0]; x=(b[0]+b[2])//2; y=(b[1]+b[3])//2
    sh("shell","input","tap",str(x),str(y)); print("TAP", cls, x, y)
elif cmd == "texts":
    for n,b in nodes(r):
        t = n.get("text")
        if t: print(t, b)
elif cmd == "has":
    sys.exit(0 if any(n.get("text")==sys.argv[2] for n,b in nodes(r)) else 1)
elif cmd == "count-stars":
    print(sum(1 for n,b in nodes(r) if n.get("text") in ("☆","★")))
