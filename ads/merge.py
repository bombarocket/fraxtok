"""Builds ads/base.txt from the answers of the report form.

  py -3 merge.py answers.csv base.txt

A mark is added when two reports agree on it to within 1.5 s, because anyone can fill in the form.
A false_ad report within a mark removes it until two more reports than complaints agree. Existing marks are kept.
"""
import csv, re, sys, collections

LINE = re.compile(r"^(\d{8,24}),(\d{1,6}),(\d{1,6}),([A-Z]{2,12})$")
NEAR = 15  # tenths of a second

def reports(path):
    with open(path, encoding="utf-8-sig", newline="") as f:
        for row in csv.reader(f):
            for cell in row:
                if re.match(r"kind: (ad_mark|false_ad)\b", cell): yield cell.replace("\r", "")

def parse(text):
    m = re.search(r"^video: (\d{8,24})$", text, re.M)
    if not m: return None
    if text.startswith("kind: false_ad"):
        s = re.search(r"^second: (\d{1,5})$", text, re.M)
        return ("false", m[1], int(s[1]) * 10) if s else None
    length = re.search(r"^length: (\d{1,6})$", text, re.M)
    ads = [(int(a), int(b), k) for a, b, k in re.findall(r"^ad: (\d{1,6}),(\d{1,6}),([A-Z]{2,12})$", text, re.M)]
    if not length or not ads or len(ads) > 12: return None
    if any(b <= a + 8 or b > int(length[1]) + 3 for a, b, _ in ads) or sum(b - a for a, b, _ in ads) * 2 > int(length[1]): return None
    return ("ads", m[1], ads)

def merge(old, texts):
    groups = collections.defaultdict(list)  # video -> [[start, end, kinds, votes]]
    for v, a, b, k in old: groups[v].append([a, b, [k], 2])
    false = collections.Counter(); places = collections.defaultdict(list)
    for r in filter(None, map(parse, texts)):
        if r[0] == "false": places[r[1]].append(r[2]); continue
        for a, b, k in r[2]:
            for g in groups[r[1]]:
                if abs(g[0] - a) <= NEAR and abs(g[1] - b) <= NEAR: g[2].append(k); g[3] += 1; break
            else: groups[r[1]].append([a, b, [k], 1])
    out = []
    for v, gs in groups.items():
        for a, b, ks, votes in gs:
            bad = sum(a - NEAR <= p < b for p in places[v])
            if votes - bad >= 2: out.append((v, a, b, collections.Counter(ks).most_common(1)[0][0]))
    return sorted(out)

def read_base(path):
    try: lines = open(path, encoding="ascii").read().splitlines()
    except FileNotFoundError: return []
    return [(m[1], int(m[2]), int(m[3]), m[4]) for m in map(LINE.match, lines) if m]

def selftest():
    v = "7300000000000000001"
    ad = lambda a, b, k="VPN", n=600: f"kind: ad_mark\nvideo: {v}\nlength: {n}\nbuild: 42\nad: {a},{b},{k}"
    assert merge([], [ad(100, 150)]) == []
    assert merge([], [ad(100, 150), ad(108, 145)]) == [(v, 100, 150, "VPN")]
    assert merge([], [ad(100, 150), ad(300, 350)]) == []
    assert merge([], [ad(0, 500), ad(0, 500)]) == []
    assert merge([(v, 100, 150, "VPN")], []) == [(v, 100, 150, "VPN")]
    assert merge([(v, 100, 150, "VPN")], [f"kind: false_ad\nvideo: {v}\nsecond: 10\nbuild: 42"]) == []
    assert merge([], ["kind: ad_mark\nvideo: x\nad: 1,2,VPN"]) == []
    print("PASS: 7 ad list merge checks")

if __name__ == "__main__":
    if sys.argv[1:] == ["test"]: selftest(); sys.exit()
    base = merge(read_base(sys.argv[2]), reports(sys.argv[1]))
    with open(sys.argv[2], "w", encoding="ascii", newline="\n") as f:
        f.write("# FraxTok shared ad list: video id, start, end (tenths of a second), kind\n")
        f.writelines(f"{v},{a},{b},{k}\n" for v, a, b, k in base)
    print(len(base), "marks,", len({x[0] for x in base}), "videos")
