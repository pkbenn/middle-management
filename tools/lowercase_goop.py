"""Lowercase "goop" in prose (round 15). Item and block names keep Title Case; so does a sentence's first word.

Run from the repo root: python3 tools/lowercase_goop.py [--check]
--check only lists what would change (exit 1 if anything would).
"""
import json, collections, re, sys

# Names of things you can hold or place: these stay in Title Case. Longest first.
NAMES = [
    "Liquid Enriched Goop", "Bucket of Enriched Goop", "Enriched Goop Blocks", "Enriched Goop Block",
    "Enriched Goop", "Company Goop", "Liquid Goop", "Bucket of Goop", "Tenure Goop",
    "Goop Blobs", "Goop Blob", "Goop Blocks", "Goop Block", "Goop Dispensers", "Goop Dispenser",
    "Goop Enrichers", "Goop Enricher", "Goop Canisters", "Goop Canister", "Goop Gummies", "Goop Sushi",
    "Goop Smoothies", "Goop Smoothie", "Goop Pies", "Goop Pie",
    "Goop Portals", "Goop Portal", "Goop Shards", "Goop Shard", "Goop Cores", "Goop Core", "Goop Shell",
    "Bucket of Mother Goop", "Mother Goop"]
NAME_RE = re.compile("|".join(re.escape(n).replace(r"\ ", r"\s+") for n in NAMES))
# A word "Goop" (also "Goop's", "Goop Grass") that isn't part of a name.
WORD_RE = re.compile(r"\bGoop(\s+Grass)?\b")
# Counts as the start of a sentence: start of text, after . ! ? (and closing quotes), after a newline with
# optional list/heading markers, after a formatting code at the start.
START_RE = re.compile(r'(?:^|[.!?]["\')\]]*\s+|\n[ \t]*(?:[-*#>|]+[ \t]*|\d+\.[ \t]*)?|^(?:§.)+|"\s*$|\\n[ \t]*(?:[-*#]+[ \t]*)?)$')

def lower(text):
    out, last = [], 0
    protected = [(m.start(), m.end()) for m in NAME_RE.finditer(text)]
    def inside(i):
        return any(a <= i < b for a, b in protected)
    for m in WORD_RE.finditer(text):
        i = m.start()
        if inside(i):
            continue
        before = text[max(0, i - 40):i]
        start = START_RE.search(before) or i == 0
        if start and not m.group(1):
            continue
        # Code-ish contexts: identifiers like GoopFuel never match \bGoop\b; skip "Goop" right after a quote
        # that opens a title-cased label such as "Goop" alone.
        word = ("Goop" if start else "goop") + (m.group(1).replace("Grass", "grass") if m.group(1) else "")
        out.append(text[last:i]); out.append(word); last = m.end()
    out.append(text[last:])
    return "".join(out)

LANG = "src/main/resources/assets/middlemanagement/lang/en_us.json"
NAME_KEYS = re.compile(r"^(item|block|chemical|fluid|entity|fluid_type)\.middlemanagement\.[a-z_]+$")

def fix_lang(check):
    raw = open(LANG).read()
    d = json.loads(raw, object_pairs_hook=collections.OrderedDict)
    changed = []
    for k, v in d.items():
        if NAME_KEYS.match(k) or not isinstance(v, str):
            continue
        nv = lower(v)
        if nv != v:
            changed.append((k, v, nv)); d[k] = nv
    if not check and changed:
        json.dump(d, open(LANG, "w"), indent=2, ensure_ascii=False); open(LANG, "a").write("\n")
    return changed

# Text files where every string is prose (Python generators: only inside string literals).
PY_FILES = ["tools/handbook_pages.py", "tools/notes.py", "tools/quests.py"]
MD_FILES = ["SERVER_GUIDE.md", "README.md"]
STR_RE = re.compile(r'("""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\')')

def fix_py(path, check):
    src = open(path).read()
    def rep(m):
        s = m.group(0)
        if s.startswith('"""'):
            if m.start() < 5:
                return s  # the module docstring
            return '"""' + lower(s[3:-3]) + '"""'
        q = s[0]
        return q + lower(s[1:-1]) + q
    new = STR_RE.sub(rep, src)
    if new != src and not check:
        open(path, "w").write(new)
    return new != src

def fix_text(path, check):
    src = open(path).read()
    new = lower(src)
    if new != src and not check:
        open(path, "w").write(new)
    return new != src

JAVA_COMMENTS = ["src/main/java/com/middlemanagement/OfficeConfig.java"]
COMMENT_RE = re.compile(r'(\.comment\()([\s\S]*?)(\)\s*\n\s*\.define)')

def fix_config(path, check):
    src = open(path).read()
    new = COMMENT_RE.sub(lambda m: m.group(1) + STR_RE.sub(lambda s: s.group(0)[0] + lower(s.group(0)[1:-1]) + s.group(0)[0], m.group(2)) + m.group(3), src)
    if new != src and not check:
        open(path, "w").write(new)
    return new != src

if __name__ == "__main__":
    check = "--check" in sys.argv
    ch = fix_lang(check)
    for k, v, nv in ch:
        print("LANG", k, "|", nv[:160].replace("\n", "\\n"))
    files = [p for p in PY_FILES if fix_py(p, check)] + [p for p in MD_FILES if fix_text(p, check)] \
        + [p for p in JAVA_COMMENTS if fix_config(p, check)]
    print("files:", files)
    sys.exit(1 if check and (ch or files) else 0)
