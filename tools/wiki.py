#!/usr/bin/env python3
"""Builds the shareable Middle Management wiki (a static page) from the mod's own files.

    pip install markdown pillow
    python3 tools/wiki.py [out_dir]          # default: build/wiki

Reads the in-game handbook pages, the lang file, item/block models and textures, the recipes and SERVER_GUIDE.md, and
writes out_dir/index.html plus out_dir/icons.png (one sprite sheet of every item in the mod). The story chapters are
written here (lore overview only, never memo text). Nothing in the page is fetched from anywhere else.
"""
import html
import json
import math
import re
import sys
from pathlib import Path

import markdown
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/middlemanagement"
DATA = RES / "data/middlemanagement"
BOOK = ASSETS / "guides/middlemanagement/handbook"
NS = "middlemanagement"
CELL = 64

LANG = json.loads((ASSETS / "lang/en_us.json").read_text())


# ------------------------------------------------------------------------------------------------ names

def nice(path):
    return " ".join(w.capitalize() for w in path.replace("/", " ").replace("_", " ").split())


def name_of(id_):
    ns, _, path = id_.partition(":") if ":" in id_ else (NS, ":", id_)
    if ns == NS:
        for k in ("item", "block", "entity"):
            v = LANG.get(f"{k}.{NS}.{path}")
            if v:
                return v
    return nice(path)


# ------------------------------------------------------------------------------------------------ icons

def tex(ref):
    """A texture reference like middlemanagement:item/foo -> first frame as RGBA 16x16, or None for vanilla."""
    if not ref or ref.startswith("#"):
        return None
    ns, _, path = ref.partition(":") if ":" in ref else ("minecraft", ":", ref)
    if ns != NS:
        return None
    f = ASSETS / "textures" / (path + ".png")
    if not f.exists():
        return None
    im = Image.open(f).convert("RGBA")
    w = im.width
    if im.height > w:
        im = im.crop((0, 0, w, w))
    if w != 16:
        im = im.resize((16, 16), Image.NEAREST)
    return im


def model(ref):
    ns, _, path = ref.partition(":") if ":" in ref else ("minecraft", ":", ref)
    if ns != NS:
        return None
    f = ASSETS / "models" / (path + ".json")
    return json.loads(f.read_text()) if f.exists() else None


def textures_of(m):
    """Merges a model's textures with its parents' and resolves #references."""
    t = {}
    chain = []
    while m:
        chain.append(m)
        p = m.get("parent")
        m = model(p) if p else None
    for m in reversed(chain):
        t.update(m.get("textures", {}))
    for _ in range(4):
        for k, v in list(t.items()):
            if isinstance(v, str) and v.startswith("#"):
                t[k] = t.get(v[1:], v)
    return t, [c.get("parent", "") for c in chain]


def face(dst, im, origin, u, v, shade):
    """Draws a 16x16 texture onto dst as the parallelogram origin + s*u + t*v (s, t in texels)."""
    if im is None:
        return
    a, b, c, d = u[0], v[0], u[1], v[1]
    det = a * d - b * c
    ia, ib, ic, id_ = d / det, -b / det, -c / det, a / det
    ox, oy = origin
    # PIL maps output (x, y) to input (A x + B y + C, D x + E y + F)
    coeffs = (ia, ib, -(ia * ox + ib * oy), ic, id_, -(ic * ox + id_ * oy))
    src = im.copy()
    if shade < 1:
        px = src.load()
        for y in range(16):
            for x in range(16):
                r, g, bb, al = px[x, y]
                px[x, y] = (int(r * shade), int(g * shade), int(bb * shade), al)
    warped = src.transform((CELL, CELL), Image.AFFINE, coeffs, resample=Image.NEAREST)
    mask = Image.new("L", (CELL, CELL), 0)
    pts = [origin, (ox + 16 * u[0], oy + 16 * u[1]), (ox + 16 * (u[0] + v[0]), oy + 16 * (u[1] + v[1])), (ox + 16 * v[0], oy + 16 * v[1])]
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    alpha = Image.composite(warped.getchannel("A"), Image.new("L", (CELL, CELL), 0), mask)
    warped.putalpha(alpha)
    dst.alpha_composite(warped)


def pick(t, *keys):
    for k in keys:
        if k in t:
            im = tex(t[k])
            if im is not None:
                return im
    return None


def block_icon(t):
    top = pick(t, "top", "up", "end", "all", "shell", "particle", "side")
    front = pick(t, "front", "north", "side", "all", "shell", "particle")
    side = pick(t, "side", "east", "all", "shell", "particle", "front")
    core = pick(t, "core")
    out = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    if top is None and front is None:
        return None
    for img_top, img_front, img_side in ([(core, core, core)] if core is not None else []) + [(top, front, side)]:
        face(out, img_top, (0, 16), (2, -1), (2, 1), 1.0)
        face(out, img_front, (0, 16), (2, 1), (0, 2), 0.82)
        face(out, img_side, (32, 32), (2, -1), (0, 2), 0.64)
    return out


def item_icon(id_):
    path = id_.split(":")[1]
    m = model(f"{NS}:item/{path}")
    if m is None:
        bs = ASSETS / "blockstates" / f"{path}.json"
        if bs.exists():
            j = json.loads(bs.read_text())
            var = next(iter(j.get("variants", {}).values()), None)
            if isinstance(var, list):
                var = var[0]
            if var:
                m = model(var["model"])
    if m is None:
        return None
    t, parents = textures_of(m)
    if any("item/generated" in p or "item/handheld" in p for p in parents) and "layer0" in t:
        out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for k in ("layer0", "layer1", "layer2"):
            im = tex(t.get(k))
            if im is not None:
                out.alpha_composite(im)
        return out.resize((CELL, CELL), Image.NEAREST)
    return block_icon(t)


# Generic stand-ins for common vanilla ingredients: simple original shapes in the material's colour.
GLYPHS = {
    "minecraft:iron_ingot": ("ingot", "#d9d9d9"), "#c:ingots/iron": ("ingot", "#d9d9d9"),
    "minecraft:copper_ingot": ("ingot", "#e0794a"), "#c:ingots/copper": ("ingot", "#e0794a"),
    "minecraft:netherite_ingot": ("ingot", "#4d4246"), "minecraft:gold_nugget": ("nugget", "#f2c94c"),
    "minecraft:diamond": ("gem", "#61e2dc"), "minecraft:quartz": ("gem", "#eee7dc"), "minecraft:echo_shard": ("gem", "#11616b"),
    "minecraft:ender_pearl": ("pearl", "#1f7a66"), "minecraft:ender_eye": ("pearl", "#5aa04a"), "minecraft:egg": ("pearl", "#efe2c4"),
    "minecraft:redstone": ("dust", "#cc2a1d"), "minecraft:sugar": ("dust", "#f6f6f6"),
    "minecraft:redstone_block": ("cube", "#b8201a"), "minecraft:iron_block": ("cube", "#dadada"),
    "minecraft:diamond_block": ("cube", "#6fe5df"), "minecraft:white_concrete": ("cube", "#e9ebec"),
    "minecraft:glass": ("glass", "#cfeefa"), "#c:glass_blocks": ("glass", "#cfeefa"),
    "minecraft:glass_pane": ("pane", "#cfeefa"), "#c:glass_panes": ("pane", "#cfeefa"),
}


def _rgb(h, f=1.0):
    h = h.lstrip("#")
    return tuple(min(255, int(int(h[i:i + 2], 16) * f)) for i in (0, 2, 4)) + (255,)


def glyph(shape, colour):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    base, hi, lo, edge = _rgb(colour), _rgb(colour, 1.25), _rgb(colour, 0.7), _rgb(colour, 0.42)
    if shape == "ingot":
        d.polygon([(1, 10), (4, 6), (15, 6), (12, 10)], fill=hi)
        d.polygon([(1, 10), (12, 10), (12, 13), (1, 13)], fill=base)
        d.polygon([(12, 10), (15, 6), (15, 9), (12, 13)], fill=lo)
        d.line([(1, 13), (12, 13), (15, 9)], fill=edge)
    elif shape == "nugget":
        d.polygon([(5, 9), (8, 6), (11, 9), (8, 12)], fill=base, outline=edge)
        d.point([(7, 8), (8, 8)], fill=hi)
    elif shape == "gem":
        d.polygon([(8, 1), (14, 7), (8, 15), (2, 7)], fill=base, outline=edge)
        d.polygon([(8, 2), (12, 7), (8, 7), (4, 7)], fill=hi)
        d.polygon([(8, 7), (13, 7), (8, 14)], fill=lo)
    elif shape == "pearl":
        d.ellipse([2, 2, 13, 13], fill=base, outline=edge)
        d.ellipse([4, 4, 8, 8], fill=hi)
    elif shape == "dust":
        for x, y in [(4, 11), (6, 9), (8, 11), (10, 10), (7, 12), (5, 13), (9, 13), (11, 12), (8, 8), (12, 13), (3, 13)]:
            d.rectangle([x, y, x + 1, y + 1], fill=hi if y < 10 else base)
        d.line([(3, 14), (12, 14)], fill=lo)
    elif shape == "pane":
        d.rectangle([1, 1, 14, 14], outline=edge)
        d.rectangle([2, 2, 13, 13], fill=(*base[:3], 90))
        d.line([(4, 11), (11, 4)], fill=(255, 255, 255, 200))
    if shape in ("cube", "glass"):
        face_img = Image.new("RGBA", (16, 16), base if shape == "cube" else (*base[:3], 110))
        fd = ImageDraw.Draw(face_img)
        fd.rectangle([0, 0, 15, 15], outline=edge)
        if shape == "glass":
            fd.line([(3, 12), (12, 3)], fill=(255, 255, 255, 220))
        else:
            for x, y in [(3, 4), (10, 6), (6, 11), (12, 12), (4, 13)]:
                fd.point((x, y), fill=lo)
        out = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
        face(out, face_img, (0, 16), (2, -1), (2, 1), 1.0)
        face(out, face_img, (0, 16), (2, 1), (0, 2), 0.82)
        face(out, face_img, (32, 32), (2, -1), (0, 2), 0.64)
        return out
    return im.resize((CELL, CELL), Image.NEAREST)


def all_ids():
    ids = [f"{NS}:{p.stem}" for p in sorted((ASSETS / "models/item").glob("*.json")) if not p.stem.endswith("_blocking")]
    for p in sorted((ASSETS / "blockstates").glob("*.json")):
        if f"{NS}:{p.stem}" not in ids:
            ids.append(f"{NS}:{p.stem}")
    return ids


def build_atlas(out):
    icons = {}
    for id_ in all_ids():
        try:
            im = item_icon(id_)
        except Exception as e:  # a broken model shouldn't stop the wiki
            print("icon failed:", id_, e)
            im = None
        if im is not None:
            icons[id_] = im
    shared = {}
    for gid, (shape, colour) in GLYPHS.items():
        key = (shape, colour)
        if key not in shared:
            shared[key] = gid
            icons[gid] = glyph(shape, colour)
    cols = math.ceil(math.sqrt(len(icons)))
    rows = math.ceil(len(icons) / cols)
    sheet = Image.new("RGBA", (cols * CELL, rows * CELL), (0, 0, 0, 0))
    where = {}
    for i, (id_, im) in enumerate(icons.items()):
        c, r = i % cols, i // cols
        sheet.alpha_composite(im, (c * CELL, r * CELL))
        where[id_] = (c, r)
    for gid, key in GLYPHS.items():
        where.setdefault(gid, where[shared[key]])
    sheet.save(out / "icons.png", optimize=True)
    return where, cols


# ------------------------------------------------------------------------------------------------ recipes

def load_recipes():
    by_result = {}
    for f in sorted((DATA / "recipe").rglob("*.json")):
        j = json.loads(f.read_text())
        res = j.get("result", {})
        rid = res.get("id") or res.get("item")
        if rid:
            j["_compat"] = "compat" in f.parts
            by_result.setdefault(rid, []).append(j)
    return by_result


def ingredient(x):
    if isinstance(x, list):
        x = x[0] if x else {}
    if "item" in x:
        return x["item"], name_of(x["item"])
    if "tag" in x:
        tag = x["tag"].split(":")[1]
        return "#" + x["tag"], "Any " + nice(tag.split("/")[-1]).rstrip("s").replace("Ingot", "Ingot")
    return "", "?"


# ------------------------------------------------------------------------------------------------ handbook pages

FRONT = re.compile(r"^---\n(.*?)\n---\n", re.S)


def frontmatter(text):
    m = FRONT.match(text)
    if not m:
        return {}, text
    meta = {}
    nav = {}
    section = None
    for line in m.group(1).splitlines():
        if re.match(r"^\S", line):
            section = line.split(":")[0].strip()
            val = line.split(":", 1)[1].strip() if ":" in line else ""
            if val:
                meta[section] = val.strip('"')
        elif section == "navigation" and ":" in line:
            k, v = line.strip().split(":", 1)
            nav[k.strip()] = v.strip().strip('"')
    meta["navigation"] = nav
    return meta, text[m.end():]


def pid(stem):
    return stem.replace("_", "-")


def unlock_text(when):
    parts = []
    for group in when.split("|"):
        bits = []
        for tok in group.split(","):
            tok = tok.strip()
            if tok == "always":
                return ""
            if tok == "hired":
                bits.append("when you're hired")
            elif tok == "board":
                bits.append("after the ending")
            elif tok == "won":
                bits.append("after the fight")
            elif tok.startswith("level:"):
                bits.append("at Level " + tok[6:])
            elif tok.startswith("union:"):
                bits.append("at Union step " + tok[6:])
            elif tok.startswith("item:"):
                bits.append("when you first carry a " + name_of(tok[5:]))
        parts.append(" and ".join(bits))
    return "Opens in your handbook " + " or ".join(parts)


def read_pages():
    pages = {}
    for f in sorted(BOOK.glob("*.md")):
        meta, body = frontmatter(f.read_text())
        nav = meta.get("navigation", {})
        whens = re.findall(r'<Unlock when="([^"]+)"', body)
        title_m = re.search(r"^# (.+)$", body, re.M)
        pages[f.stem] = {
            "stem": f.stem, "id": pid(f.stem), "title": nav.get("title") or (title_m.group(1) if title_m else nice(f.stem)),
            "parent": nav.get("parent", "").replace(".md", ""), "pos": int(nav.get("position", 99)),
            "icon": nav.get("icon") or (re.search(r'(?:Item|Block)Image id="([^"]+)"', body) or [None, None])[1],
            "when": whens[0] if whens else "", "classified": f.stem.startswith("classified_"), "body": body,
        }
    return pages


FACTS = ROOT / "tools/wiki_facts"


def facts_html(stem):
    """The "At a glance" panel on top of a handbook page (the person's ask, 0.9.5): the numbers first. Wiki only."""
    f = FACTS / f"{stem}.md"
    if not f.exists():
        return ""
    h = markdown.markdown(f.read_text(), extensions=["tables", "sane_lists"])
    h = h.replace("<table>", '<div class="scroll"><table>').replace("</table>", "</table></div>")
    return f'<section class="facts"><h2>At a glance</h2>{h}</section><h2>From the handbook</h2>'


class Page:
    pass


def render_body(p, pages, where, recipes):
    body = p["body"]
    if p["stem"] == "index":
        body = re.sub(r'<Unlock[^>]*secret="true"[^>]*>.*?</Unlock>', "", body, flags=re.S)
    body = re.sub(r"^# .+$", "", body, count=1, flags=re.M)
    body = re.sub(r"</?Unlock[^>]*>", "", body)
    blocks = []

    def block(h):
        blocks.append(h)
        return f"\n\nWIKIBLOCK{len(blocks) - 1}X\n\n"

    def icon_html(id_, size=48, label=True):
        return icon(id_, where, size, label)

    def row(m):
        ids = re.findall(r'id="([^"]+)"', m.group(1))
        return block('<div class="shots">' + "".join(icon_html(i, 64) for i in ids) + "</div>")

    body = re.sub(r"<Row>(.*?)</Row>", row, body, flags=re.S)
    body = re.sub(r'<(?:Item|Block)Image id="([^"]+)"[^>]*/>', lambda m: block('<div class="shots">' + icon_html(m.group(1), 64) + "</div>"), body)
    body = re.sub(r'<Recipes?For id="([^"]+)"\s*/>', lambda m: block(recipe_html(m.group(1), where, recipes)), body)
    kids = sorted([c for c in pages.values() if c["parent"] == p["stem"]], key=lambda c: c["pos"])
    body = body.replace("<SubPages />", block(sub_list(kids, where)) if kids else "")
    body = re.sub(r"\]\(([a-z_]+)\.md(#[a-z0-9-]+)?\)", lambda m: f"](#{pid(m.group(1))})", body)
    out = markdown.markdown(body, extensions=["tables", "sane_lists"])
    first = re.match(r"\s*<p>WIKIBLOCK(\d+)X</p>", out)
    if first and p["icon"] and blocks[int(first.group(1))].count("<figure") == 1 and f'aria-label="{html.escape(name_of(p["icon"]))}"' in blocks[int(first.group(1))]:
        out = out[first.end():]
    out = re.sub(r"<p>WIKIBLOCK(\d+)X</p>", lambda m: blocks[int(m.group(1))], out)
    out = re.sub(r"WIKIBLOCK(\d+)X", lambda m: blocks[int(m.group(1))], out)
    out = out.replace("<table>", '<div class="scroll"><table>').replace("</table>", "</table></div>")
    return out


def icon(id_, where, size=48, label=True):
    nm = html.escape(name_of(id_))
    if id_ in where:
        c, r = where[id_]
        img = f'<i class="ic" style="--c:{c};--r:{r};--s:{size}px" role="img" aria-label="{nm}"></i>'
    else:
        initials = "".join(w[0] for w in name_of(id_).split()[:2]).upper()
        img = f'<i class="ic vanilla" style="--s:{size}px" role="img" aria-label="{nm}">{html.escape(initials)}</i>'
    return f'<figure class="chip">{img}<figcaption>{nm}</figcaption></figure>' if label else img


def slot(id_, where, title):
    if not id_:
        return '<span class="slot"></span>'
    t = html.escape(title)
    if id_ in where:
        c, r = where[id_]
        return f'<span class="slot" title="{t}"><i class="ic" style="--c:{c};--r:{r};--s:36px" role="img" aria-label="{t}"></i></span>'
    initials = "".join(w[0] for w in re.sub(r"^Any ", "", title).split()[:2]).upper()
    return f'<span class="slot v" title="{t}"><i class="ic vanilla" style="--s:36px" role="img" aria-label="{t}">{html.escape(initials)}</i></span>'


def recipe_html(rid, where, recipes):
    out = []
    for r in recipes.get(rid, []):
        res = r["result"]
        count = res.get("count", 1)
        need = {}
        grid = []
        typ = r["type"].split(":")[1]
        if typ == "crafting_shaped":
            pat = r["pattern"]
            for y in range(3):
                for x in range(3):
                    ch = pat[y][x] if y < len(pat) and x < len(pat[y]) else " "
                    if ch == " ":
                        grid.append(("", ""))
                    else:
                        grid.append(ingredient(r["key"][ch]))
        elif typ == "crafting_shapeless":
            for ing in r["ingredients"]:
                grid.append(ingredient(ing))
            grid += [("", "")] * (9 - len(grid))
        elif typ == "smithing_transform":
            grid = [ingredient(r["template"]), ingredient(r["base"]), ingredient(r["addition"])]
        else:
            continue
        for gid, gname in grid:
            if gid:
                need[gname] = need.get(gname, 0) + 1
        cls = "grid smith" if typ == "smithing_transform" else "grid"
        cells = "".join(slot(g, where, n) for g, n in grid)
        label = {"crafting_shaped": "Crafting table", "crafting_shapeless": "Crafting table (any shape)",
                 "smithing_transform": "Smithing table"}[typ]
        if r.get("_compat"):
            label += ", with Mekanism installed"
        parts = ", ".join(f"{n} {k}" for k, n in need.items())
        out.append(
            f'<div class="recipe"><div class="{cls}">{cells}</div><span class="arrow" aria-hidden="true">&#8594;</span>'
            f'<div class="out">{slot(rid, where, name_of(rid))}{f"<b>{count}</b>" if count > 1 else ""}</div>'
            f'<p><strong>{html.escape(name_of(rid))}{f" &#215; {count}" if count > 1 else ""}</strong><br>'
            f'<span class="muted">{label}: {html.escape(parts)}</span></p></div>')
    if not out:
        return f'<p class="muted">{html.escape(name_of(rid))} isn\'t crafted: the company issues it.</p>'
    return "".join(out)


def sub_list(kids, where):
    li = "".join(f'<a class="sub" href="#{k["id"]}">{icon(k["icon"], where, 32, False) if k["icon"] else ""}<span>{html.escape(k["title"])}</span></a>'
                 for k in kids)
    return f'<nav class="subs" aria-label="In this chapter">{li}</nav>'


# ------------------------------------------------------------------------------------------------ story (lore overview)

STORY = [
    ("The Company", False, [
        "A tower stands where no one built it. Walk in, answer a few odd questions at the front desk, and you have a job: "
        "a desk, a keycard, a goop ration and a list of assignments. Pay is good. The cafeteria never closes. Everyone is "
        "very pleasant.",
        "For most of a career that is all it is: tasks, promotions, a credit store that keeps growing, and machines that "
        "make life easier. The company is cheerful, a little dull, and always helpful. That's on purpose.",
    ]),
    ("Small things that don't add up", True, [
        "The company wants to know about everything: every mob, every block, every item from every corner of the world. "
        "It pays for samples, scans and photographs, and it never says what the research is for.",
        "Goop does too much. It feeds you, fuels machines, becomes ore in the Synthesizer and eats whatever stands on it. "
        "The outreach program puts company cameras in every village it can reach. And the faces: most people in the "
        "company share one.",
    ]),
    ("Home", True, [
        "The company isn't from here. It comes from another timeline its people call Home, where goop came through a door "
        "and turned out to be alive: one organism that can become anything. There was a war. Most of Home was lost.",
        "What survived made collecting power and understanding its only goal. Home went quiet. The goop in your lunch is "
        "the same goop, and it is hungry.",
    ]),
    ("The Founder", True, [
        "The man at the top of the company was born in your world. He argued with his brother Steven, and Steven trapped "
        "him in the Nether. When he found a way out, he came out at Home.",
        "The people there couldn't say his whole name, so he dropped the first part. You know it anyway. His eyes are "
        "goop now. The company harvests knowledge from world after world to build equipment that makes worlds submit, "
        "and the goal is total ownership. This world is the one he came from.",
    ]),
    ("The takeover", True, [
        "Reach the top floor, or get half the branch to the eighth, and the plan stops being subtle. Goop grass starts spreading across the world, and living "
        "goop crawls out of it. The company calls it an expansion.",
    ]),
    ("The Union", True, [
        "Dr. Pike in Research and Development has seen enough. Under a running signal jammer, where the company can't "
        "listen, he starts a union. Joining it means breaking company property, freeing villages, and sabotaging the "
        "uplinks to Home, until you can call the Founder out.",
    ]),
    ("Under new management, for now", True, [
        "Built from goop and crowned with enriched goop, a pyramid calls him down. He arrives in his suit and leaves as "
        "Herobrine. Beat him and the takeover stops: not a victory, a stalemate. Nothing you built is touched.",
        "The board needs someone to run the company. Pike takes the job and promises to use it for good. The goop is "
        "still alive. For now, the world is yours.",
    ]),
]


def story_html():
    out = []
    for i, (title, spoil, paras) in enumerate(STORY, 1):
        body = "".join(f"<p><span>{html.escape(t)}</span></p>" for t in paras)
        if spoil:
            out.append(f'<section class="file spoil" id="story-{i}"><h3><span class="no">File {i}</span> {html.escape(title)}</h3>'
                       f'<button class="reveal" type="button" aria-expanded="false">Declassify file {i}</button>'
                       f'<div class="redacted" aria-hidden="true">{body}</div></section>')
        else:
            out.append(f'<section class="file open" id="story-{i}"><h3><span class="no">File {i}</span> {html.escape(title)}</h3>'
                       f'<div class="redacted">{body}</div></section>')
    return "".join(out)


# ------------------------------------------------------------------------------------------------ server guide

def server_html():
    text = (ROOT / "SERVER_GUIDE.md").read_text()
    text = re.sub(r"^# .+$", "", text, count=1, flags=re.M)
    sections = re.split(r"(?m)^(?=### )|(?=^## )", text)
    out = []
    for s in sections:
        if not s.strip():
            continue
        h = markdown.markdown(s, extensions=["tables", "sane_lists"])
        h = h.replace("<table>", '<div class="scroll"><table>').replace("</table>", "</table></div>")
        head = s.strip().splitlines()[0]
        if head.startswith("### ") and ("spoiler" in head.lower() or "ending" in head.lower()):
            title = html.escape(head[4:])
            body = re.sub(r"^<h3>.*?</h3>", "", h, count=1, flags=re.S)
            out.append(f'<section class="gate spoil"><h3>{title}</h3><button class="reveal" type="button" aria-expanded="false">'
                       f'Show this section (story spoilers)</button><div class="hide" aria-hidden="true">{body}</div></section>')
        else:
            out.append(h)
    return "".join(out)


# ------------------------------------------------------------------------------------------------ credits

# Where ideas came from. The person's rule: if an idea is borrowed from another mod, modpack or game, the wiki says so.
# (The in-game handbook and memos never name other mods; this page is the one place that does.)
# (name, what it is, what we took, spoiler)
INSPIRATIONS = [
    ("The Backrooms", "internet folklore", "The endless, humming, too-quiet office look of the tower's upper floors, and the whole of the Unpaid Overtime: no-clipping out of the world through a wall, yellow rooms that go on forever, the pool rooms, and exits you have to hunt for. Our zones, creatures and items are our own.", False),
    ("The Backrooms wiki's entities and items", "internet folklore", "Round 29's Overtime additions are loose takes on Backrooms stories: Grinners on the Smilers (a grin in the dark that light drives off), Strays on the Hounds (they come when you run), Team Builders on the Partygoers (too cheerful, wants you to join in), and Almond Water, the drink that keeps wanderers going. Names, looks and behaviour are ours.", False),
    ("The TVA, from Marvel's Loki", "TV series", "A cheerful bureaucracy with forms for everything that answers to someone you never meet. The company's whole tone.", False),
    ("Fallout", "game series", "The green-on-black terminals: the hiring interview and the desk computer.", False),
    ("ProjectE (Equivalent Exchange)", "mod", "Every item has a value, anchored on a few base items (cobblestone 1, iron 256, gold 2,048, diamond 8,192), and goop can be turned into items in the Synthesizer. With ProjectE installed the shop reads its values directly. Ours differs: items unlock by level, modded ones only after you scan that exact item, and goop has no cheap recipe.", False),
    ("Botania", "mod", "Handbook entries that unlock as you progress, the way the Lexica Botania does.", False),
    ("Mekanism", "mod", "Company armor aims at MekaSuit level with modules, and the Goop Enricher is our take on the Enrichment Chamber. Mekanism also works with the mod directly (see below).", False),
    ("Minecraft's sculk", "vanilla", "Goop grass spreading where something has died.", False),
    ("Create Aeronautics", "mod", "A friend's favourite and the reference point for the company's vehicles and cargo ships.", False),
    ("The SCP Foundation", "collaborative fiction", "The containment breach: something the lab was studying gets loose on a floor and staff are told to stay calm. Ours is living goop, it lasts three minutes, and catching it pays.", False),
    ("Severance", "TV series", "Departments with their own wings, their own perks and a strange pride in each other. Ours are R&D, Security, Logistics and Facilities, you can switch once a week, and R&D gets a lab joined to the tower by a glass sky bridge.", False),
    ("Wartime recruiting posters", "history", "The company posters in partner villages, after the 1917 \"I Want You\" army poster and the cheerful home-front posters of the 1940s.", False),
    ("Herobrine", "Minecraft community legend", "The one behind the company. Our version has his own story; the handbook and the Story files tell it. The shrine by his cabin at Home (gold, netherrack, an undying fire, redstone torches) is the one from the old legend.", True),
    ("The Flood, from Halo", "game series", "Goop grass as one organism taking the land; the animals and monsters that linger on it and come away changed; and the drifting infection forms that carry it to new ground. Ours wants people alive and working, so it leaves players, staff, villagers, pets and harmless animals alone, and never takes a pet or a named animal.", True),
    ("The Elder Scrolls V: Skyrim", "game", "Townsfolk who remark on the world as you walk past: what's happening around them, the news from other places, and what you've done. Villagers, mayors and guards do the same here, and pass on other players' deeds by name once the news reaches them. Becoming a village's Thane by helping its people is borrowed from Skyrim's holds too.", False),
    ("Millénaire", "mod", "Villages that grow over time, with new buildings going up one block at a time. Ours are put up by a company contractor in partner villages, every few days while the village is doing well.", False),
    ("Mount & Blade", "game series", "Village prosperity that rises with trade and falls with trouble, and caravans travelling between towns with an escort. Ours are a wandering trader, two llamas and two company guards, and they carry the news.", False),
    ("The Stanley Parable", "game", "An office where your coworkers are simply not at their desks one day. Ours go one at a time as the goop spreads, leave a mug behind, and get crossed off the Staff Directory. About half come back, not quite the same.", True),
    ("The Hunger Games", "books and films", "The Peacekeepers and the reaping: the village guards' noon assembly once the takeover starts.", True),
    ("Botania", "mod", "The Gaia Guardian calling in reinforcements: Herobrine raises goopified monsters during the final fight. The Gaia Guardian is also the floor for its difficulty: Herobrine should be clearly harder.", True),
    ("Draconic Evolution", "mod", "The Chaos Guardian is the ceiling for the final fight's difficulty: Herobrine should be a step short of it.", True),
    ("Mekanism's creative energy cube", "mod", "The Executive Goop Fusion Battery as an endgame power source.", True),
    ("Tinkers' Construct", "mod", "Hammers and excavators that dig 3 x 3, and the lumber axe that brings a whole tree down: the Goop-Forged pickaxe, shovel and axe.", False),
    ("Dune", "books and films", "The Deflector Belt (a personal shield that stops anything fast while a slow blade gets through), Prescience Goop (a spice that lets you see what's coming) the ornithopter, flapping wings and all, and the desert's worms: little Sandbiters, the huge Elder Worm and the Thumper that calls it (our own names and designs). Lifeblood's deep blue is the Water of Life's, and the Sandbiters hunting in packs and bursting up under anything that walks the sand are the worms' habits, scaled down.", False),
    ("Mahou Tsukai", "mod", "Morgan, the sword that grows with what it kills. The Hostile Takeover takes the idea and adds funding rounds: anvil upgrades that cost twice as much each time.", False),
    ("Science fiction EMPs", "genre", "The Severance Pulse: a countdown, a flash, and every battery and suit nearby goes dark.", False),
    ("Mekanism", "mod", "The Dosimeter Badge works through Mekanism's own radiation shielding, the same way its hazmat suit does.", False),
]

# Mods the company works with when they're installed. None is required.
INTEGRATIONS = [
    ("GuideME", "Runs the in-game Employee Handbook."),
    ("JEI", "Recipes and uses for company items."),
    ("Jade", "Shows company block details when you look at them."),
    ("JourneyMap and FTB Chunks", "Company places show on your map, and the Signal Jammer hides you from their player tracking."),
    ("Curios", "Company accessories go in accessory slots."),
    ("Mekanism", "Goop is a Mekanism chemical and infusion type; goop machines and tanks connect to Mekanism pipes. Villagers take the Mekanism Trader job from its Enrichment Chamber (one comes with every village market stall)."),
    ("Just Enough Professions", "Shows the Stallkeeper, Grocer and Broker job sites in JEI."),
    ("Advanced Peripherals", "The Signal Jammer also blocks its player detector."),
    ("Create", "Goop goes through Create's machines: a heated mixer enriches it, a press compacts blobs and Liquid Goop into Company Goop, fans wash goop grass and husk back to dirt and logs, and millstones and crushing wheels break them down. None of it makes goop from nothing."),
]


def credits_html():
    def rows(items):
        return "".join(f'<li><b>{html.escape(n)}</b> <span class="muted">({html.escape(k)})</span><br>{html.escape(w)}</li>'
                       for n, k, w, _ in items)
    open_ = [i for i in INSPIRATIONS if not i[3]]
    spoil = [i for i in INSPIRATIONS if i[3]]
    integ = "".join(f'<li><b>{html.escape(n)}</b>: {html.escape(w)}</li>' for n, w in INTEGRATIONS)
    return (f'<p>Middle Management borrows from a lot of places. When an idea came from another mod, modpack or game, it is '
            f'listed here with what we took and what we changed.</p><h2>Inspirations</h2><ul class="credits">{rows(open_)}</ul>'
            f'<section class="gate spoil"><h3>Inspirations for the late game</h3><button class="reveal" type="button" '
            f'aria-expanded="false">Show these (story spoilers)</button><div class="hide" aria-hidden="true">'
            f'<ul class="credits">{rows(spoil)}</ul></div></section>'
            f'<h2>Works with</h2><p>Optional: the mod runs without any of these.</p><ul class="credits">{integ}</ul>'
            f'<p class="muted">The mod was vibe coded with Claude. All textures are drawn from code for this mod; none are '
            f'copied from Minecraft or any other mod.</p>')


# ------------------------------------------------------------------------------------------------ how it works

MECHANICS = ROOT / "tools/wiki_mechanics"
GATE = re.compile(r"<!-- gate: (.*?) -->(.*?)<!-- /gate -->", re.S)


def mechanics_pages():
    """
    The "How it works" pages (the person's ask, 0.6.0): detailed mechanics, written for the wiki only (the in-game
    handbook stays in the company's voice). Pages sit behind a spoiler button unless their front matter says
    "spoilers: false" (the machines guide, 0.6.1), and the biggest spoilers inside a page behind a second one.
    Returns [(id, title, summary, html, spoiler)].
    """
    out = []
    for f in sorted(MECHANICS.glob("*.md")):
        meta, body = frontmatter(f.read_text())
        h = markdown.markdown(body, extensions=["tables", "sane_lists"])
        h = h.replace("<table>", '<div class="scroll"><table>').replace("</table>", "</table></div>")
        h = GATE.sub(lambda m: (f'<div class="gate spoil"><button class="reveal" type="button" aria-expanded="false">'
                                f'{html.escape(m.group(1))}</button><div class="hide" aria-hidden="true">{m.group(2)}</div></div>'), h)
        stem = re.sub(r"^\d+_", "", f.stem)
        spoil = meta.get("spoilers", "true").lower() != "false"
        out.append(("how-" + stem.replace("_", "-"), meta.get("title", nice(stem)), meta.get("summary", ""), h, spoil))
    return out


VILLAGES = ROOT / "tools/wiki_villages"


def village_pages():
    """
    The Villages section (the person's ask, 0.8.0): plain, spoiler-free pages about what changes in villages. Trade
    lists stay out on purpose (the person: "do not spoil the new trades"); the numbers live on the spoiler-gated
    How it works page. Returns [(id, title, summary, html, gallery)], the first being the section's landing page.
    """
    out = []
    for f in sorted(VILLAGES.glob("*.md")):
        meta, body = frontmatter(f.read_text())
        h = markdown.markdown(body, extensions=["tables", "sane_lists"])
        h = h.replace("<table>", '<div class="scroll"><table>').replace("</table>", "</table></div>")
        stem = re.sub(r"^\d+_", "", f.stem)
        pid = "villages" if not out else "villages-" + stem.replace("_", "-")
        out.append((pid, meta.get("title", nice(stem)), meta.get("summary", ""), h, meta.get("gallery", "")))
    return out


# ------------------------------------------------------------------------------------------------ pictures

WIKI_IMAGES = ROOT / "tools/wiki_images"


def lawn_picture(out):
    """
    A patch of goop grass drawn from the current textures (so the wiki always shows the lawn as it looks now): the
    three tissue variants picked at random per block, and the frayed edge overlay on every side that meets plain ground.
    """
    import random
    tex_dir = ASSETS / "textures/block"
    def frame0(name):
        im = Image.open(tex_dir / f"{name}.png").convert("RGBA")
        return im.crop((0, 0, 16, 16))
    tops = [frame0(n) for n in ("goop_grass_top", "goop_grass_top_b", "goop_grass_top_c")]
    edge = Image.open(tex_dir / "goop_grass_edge.png").convert("RGBA").crop((0, 0, 16, 16))
    rng = random.Random(18)
    w, h = 12, 7
    shape = set()
    for y in range(h):
        for x in range(w):
            dx, dy = (x - 6.5) / 5.2, (y - 3.2) / 3.0
            if dx * dx + dy * dy + rng.uniform(-0.25, 0.25) < 1.0:
                shape.add((x, y))
    img = Image.new("RGBA", (w * 16, h * 16))
    for y in range(h):
        for x in range(w):
            if (x, y) in shape:
                tile = tops[rng.randrange(3)].copy()
                for (nx, ny, rot) in ((0, -1, 0), (1, 0, -90), (0, 1, 180), (-1, 0, 90)):
                    if (x + nx, y + ny) not in shape:
                        tile.alpha_composite(edge.rotate(rot))
            else:
                tile = Image.new("RGBA", (16, 16))
                px = tile.load()
                for j in range(16):
                    for i in range(16):
                        g = rng.randint(-14, 14)
                        px[i, j] = (88 + g // 2, 128 + g, 58 + g // 3, 255)   # plain ground: an original green, not a game texture
            img.alpha_composite(tile, (x * 16, y * 16))
    img = img.resize((w * 16 * 4, h * 16 * 4), Image.NEAREST)
    img.save(out / "goop-grass-lawn.png", optimize=True)


# Pictures for a page, by handbook page name: (file in the wiki folder, caption). Files are made by lawn_picture or
# copied from tools/wiki_images.
GALLERY = {
    "market_square": [
        ("market-square-ingame.jpg", "In game: a partner village's market square, with two of the village watch at the entrance and the bell in front."),
        ("market-stalls-ingame.jpg", "Inside the square: the covered stalls, each trader working from behind the counter."),
    ],
    "requests": [
        ("notice-board-ingame.jpg", "In game: the notice board, with three requests (one finished) and your standing in the village."),
    ],
    "market_day": [
        ("market-day-ingame.jpg", "Market day: rugs in front of the stalls, crates and banners at the entrance."),
        ("festival-ingame.jpg", "A festival at dusk: feast tables, banners and fireworks over the square."),
    ],
    "watch": [
        ("village-watch-ingame.jpg", "In game: two of the village watch, Sentry Norah and Sentry Cedric. Every villager has a name too."),
    ],
    "overtime": [
        ("overtime-open-plan-ingame.jpg", "In game: the Open Plan, where most people land after slipping through a wall. It hums."),
        ("overtime-cubicles-ingame.jpg", "The Cubicle Farm. Every desk is empty. Some still have paperwork on them."),
        ("overtime-pool-rooms-ingame.jpg", "The Wellness Center: tiled pool rooms with high ceilings."),
        ("overtime-flooded-ingame.jpg", "The Flooded Break Room. The water is ankle deep and the carpet is not dry."),
        ("overtime-pasture-ingame.jpg", "The Back Forty: the office just stops, and there is a field. It is always night here."),
        ("overtime-housing-ingame.jpg", "Company Housing: streetlights and houses with the lights on. Nobody answers the door."),
        ("overtime-overgrowth-ingame.jpg", "The Overgrowth, where the building has been left alone too long."),
        ("overtime-exit-door-ingame.jpg", "An Exit Door in its frame. This is the way out. They are rare, so remember where you saw one."),
        ("overtime-custodian-ingame.jpg", "The Night Custodian. It can't see you. It can hear you, unless you sneak."),
        ("overtime-break-room-ingame.jpg", "A break room: vending, goop on tap, and an after-hours terminal. The lights here never go out."),
        ("overtime-grinner-ingame.jpg", "A Grinner. It lives where the lights are out, and the light is the only thing it minds."),
        ("overtime-strays-ingame.jpg", "Strays in the Back Forty. Walk and they barely look up. Run and they all do."),
        ("overtime-team-builder-ingame.jpg", "A Team Builder. It would love for you to join in."),
        ("overtime-lab-ingame.jpg", "Somewhere the rooms turn white. Somebody was watching something here."),
        ("overtime-lab-breach-ingame.jpg", "Whatever was in the tank didn't stay in it."),
    ],
    "home_office": [
        ("home-ash-flats-ingame.jpg", "In game: the Home Office. Grey ash under a sun that never finishes setting."),
        ("home-ruined-branch-ingame.jpg", "A ruined branch office. Some of them still have something locked away underneath."),
        ("home-vault-ingame.jpg", "The vault under a ruined branch, and the last person still on the payroll."),
        ("home-hamlet-ingame.jpg", "A hamlet on the ash flats: a bell in the square, a few cottages, a field that gave up."),
        ("home-pale-field-ingame.jpg", "A hamlet's field of Pale Wheat, with goop where the hay bales should be. It's all they eat now."),
        ("home-goop-villagers-ingame.jpg", "The people who still live there. They're friendly. They'll trade, if you have goop."),
        ("home-hall-ingame.jpg", "Inside a Recruitment Hall. The terminal at the far end still holds interviews."),
        ("home-front-ingame.jpg", "The front line: a trench, alloy barricades, the odd guard post with supplies left in it."),
        ("home-cabin-ingame.jpg", "Out west, the only place on Home where it snows."),
        ("home-shrine-ingame.jpg", "Something out by the cabin that everyone has heard stories about."),
        ("home-mother-pool-ingame.jpg", "Far to the east, past the trenches, the ground falls away. At the bottom: the Mother Pool. Take a bucket or two. Not three."),
    ],
    "grounds": [
        ("goop-grass-lawn.png", "Goop grass, drawn from the mod's current textures: one living tissue with veins that run on "
                                "from block to block, three variants so a lawn never repeats, and a frayed edge where it meets plain ground."),
        ("goop-grass-ingame.jpg", "In game: the edge of a company lawn. In motion, a slow pulse rolls through the veins."),
        ("wildlife-ingame.jpg", "In game: goop animals on a goop lawn, with Goop Drifters circling a nest on a rotted tree."),
        ("goopified-lineup.png", "Goopified monsters, drawn from the mod's current textures: a zombie, skeleton, spider, creeper "
                                 "and enderman that died on goop grass and got back up. They leave you alone until you hit one."),
        ("goopified-ingame.jpg", "In game: goopified monsters on a goop lawn."),
        ("goopified-night.jpg", "The same lawn at night. The faint blue light in their eyes shows in the dark."),
        ("creatures-ingame.jpg", "In game, left to right: a Dune Strider, a Veinworm, a Lost Intern, a Goop Moth and a Courier Drone carrying its parcel."),
        ("nest-queen-ingame.jpg", "In game: the Nest Queen with her egg sacs. She can't be hurt while a sac lives."),
    ],
    "incidents": [
        ("auditor.png", "The Auditor, drawn from the mod's current texture. The Auditor turns up for surprise audits with three questions from this handbook."),
        ("auditor-ingame.jpg", "In game: a surprise audit in the lobby."),
    ],
    "coworkers": [
        ("coworkers-lineup.png", "The eight coworker looks, drawn from the mod's current textures. Each tower hires its own roster with its own names."),
        ("staff-directory.png", "The Staff Directory board by reception, and a Company Mug."),
        ("coworkers-ingame.jpg", "In game: coworkers standing at their desks on floor 1."),
    ],
    "field_staff": [
        ("barracks-ingame.jpg", "In game: the Company Barracks, the low building beside the tower, with the R&D Annex behind it."),
        ("barracks-bunks.jpg", "After dark: field staff asleep in the barracks bunks."),
    ],
    "partnership": [
        ("company-posters.png", "The company posters, drawn from the mod's current textures. Partner villages get a few on their "
                                "outside walls, more as the company grows, and lose them all when liberated."),
        ("posters-ingame.jpg", "In game: company posters on a village house."),
    ],
    "markets": [
        ("market-job-sites.png", "The market job sites, drawn from the mod's current textures: the Market Counter (Stallkeeper), "
                                 "the Produce Stand (Grocer) and the Ledger Desk (Broker)."),
    ],
    "vehicles": [
        ("vehicles-ingame.jpg", "In game: the freighter and the carrier parked at the dockyard, thruster pods glowing at the back."),
    ],
    "desk_computer": [
        ("terminal-ingame.jpg", "In game: the desk computer's task board, in its company monitor."),
    ],
    "rnd_annex": [
        ("annex-ingame.jpg", "In game: the R&D Annex west of the tower, joined to floor 3 by the glass sky bridge."),
    ],
}


def skin_front(path, scale=6):
    """The front of a 64x64 player-style skin, base layer and overlay, as a flat standing figure."""
    im = Image.open(path).convert("RGBA")
    fig = Image.new("RGBA", (16, 32))
    parts = [((8, 8, 16, 16), (4, 0)), ((20, 20, 28, 32), (4, 8)), ((44, 20, 48, 32), (0, 8)), ((36, 52, 40, 64), (12, 8)),
             ((4, 20, 8, 32), (4, 20)), ((20, 52, 24, 64), (8, 20)),
             ((40, 8, 48, 16), (4, 0)), ((20, 36, 28, 48), (4, 8)), ((44, 36, 48, 48), (0, 8)), ((52, 52, 56, 64), (12, 8)),
             ((4, 36, 8, 48), (4, 20)), ((4, 52, 8, 64), (8, 20))]
    for box, at in parts:
        fig.alpha_composite(im.crop(box), at)
    return fig.resize((16 * scale, 32 * scale), Image.NEAREST)


def people_pictures(out):
    """Round 18 people and boards, drawn from the current textures each build: the coworker line-up, the Auditor, the
    Staff Directory and a Company Mug."""
    ent, blk, itm = ASSETS / "textures/entity", ASSETS / "textures/block", ASSETS / "textures/item"
    bg = (34, 36, 40, 255)
    skins = [ent / f"coworker_{i}.png" for i in range(8) if (ent / f"coworker_{i}.png").exists()]
    if skins:
        sheet = Image.new("RGBA", (len(skins) * 112 + 16, 224), bg)
        for i, p in enumerate(skins):
            sheet.alpha_composite(skin_front(p), (16 + i * 112, 16))
        sheet.save(out / "coworkers-lineup.png", optimize=True)
    if (ent / "auditor.png").exists():
        sheet = Image.new("RGBA", (128, 224), bg)
        sheet.alpha_composite(skin_front(ent / "auditor.png"), (16, 16))
        sheet.save(out / "auditor.png", optimize=True)
    if (blk / "staff_directory_0.png").exists() and (itm / "company_mug.png").exists():
        board = Image.open(blk / "staff_directory_0.png").convert("RGBA").resize((192, 192), Image.NEAREST)
        mug = Image.open(itm / "company_mug.png").convert("RGBA").resize((96, 96), Image.NEAREST)
        sheet = Image.new("RGBA", (336, 224), bg)
        sheet.alpha_composite(board, (16, 16))
        sheet.alpha_composite(mug, (224, 112))
        sheet.save(out / "staff-directory.png", optimize=True)


def goopified_pictures(out):
    """Round 19: the five goopified monsters from the front, built from their current textures (eyes lit)."""
    ent = ASSETS / "textures/entity"
    names = ["goopified_zombie", "goopified_skeleton", "goopified_spider", "goopified_creeper", "goopified_enderman"]
    if not all((ent / f"{n}.png").exists() for n in names):
        return

    def front(im, u, v, w, h, d):
        return im.crop((u + d, v + d, u + d + w, v + d + h))

    # Each figure: (texture box (u, v, w, h, d), where its front face goes) on a 40 x 52 canvas, feet on the bottom.
    layouts = {
        "goopified_zombie": [((0, 0, 8, 8, 8), (16, 20)), ((16, 16, 8, 12, 4), (16, 28)), ((40, 16, 4, 12, 4), (12, 28)),
                             ((32, 48, 4, 12, 4), (24, 28)), ((0, 16, 4, 12, 4), (16, 40)), ((16, 48, 4, 12, 4), (20, 40))],
        "goopified_skeleton": [((0, 0, 8, 8, 8), (16, 20)), ((16, 16, 8, 12, 4), (16, 28)), ((40, 16, 2, 12, 2), (14, 28)),
                               ((40, 16, 2, 12, 2), (24, 28)), ((0, 16, 2, 12, 2), (17, 40)), ((0, 16, 2, 12, 2), (21, 40))],
        "goopified_spider": [((0, 12, 10, 8, 12), (15, 40)), ((32, 4, 8, 8, 8), (16, 38))],
        "goopified_creeper": [((0, 0, 8, 8, 8), (16, 22)), ((16, 16, 8, 12, 4), (16, 30)), ((0, 16, 4, 6, 4), (16, 42)),
                              ((0, 16, 4, 6, 4), (20, 42))],
        "goopified_enderman": [((0, 0, 8, 8, 8), (16, 0)), ((32, 16, 8, 12, 4), (16, 8)), ((56, 0, 2, 30, 2), (14, 8)),
                               ((56, 0, 2, 30, 2), (24, 8)), ((56, 0, 2, 30, 2), (17, 20)), ((56, 0, 2, 30, 2), (21, 20))],
    }
    scale, bg = 5, (34, 36, 40, 255)
    sheet = Image.new("RGBA", (len(names) * 44 * scale + 16, 54 * scale + 16), bg)
    for i, n in enumerate(names):
        fig = Image.new("RGBA", (44, 54), (0, 0, 0, 0))
        im = Image.open(ent / f"{n}.png").convert("RGBA")
        eyes = Image.open(ent / f"{n}_eyes.png").convert("RGBA") if (ent / f"{n}_eyes.png").exists() else None
        if n == "goopified_spider":
            leg = im.crop((20, 2, 36, 4))
            for k in range(4):
                fig.alpha_composite(leg, (2, 40 + k * 3))
                fig.alpha_composite(leg.transpose(Image.FLIP_LEFT_RIGHT), (26, 40 + k * 3))
        for (u, v, w, h, d), at in layouts[n]:
            part = front(im, u, v, w, h, d)
            if eyes is not None:
                glow = front(eyes, u, v, w, h, d)
                part = Image.composite(glow, part, glow.split()[3])
            if fig.height < at[1] + part.height:
                part = part.crop((0, 0, part.width, fig.height - at[1]))
            fig.alpha_composite(part, at)
        sheet.alpha_composite(fig.resize((44 * scale, 54 * scale), Image.NEAREST), (8 + i * 44 * scale, 8))
    sheet.save(out / "goopified-lineup.png", optimize=True)


def poster_pictures(out):
    """Round 19: the six company posters side by side at their real proportions, drawn from the current textures."""
    pdir = ASSETS / "textures/painting"
    names = ["we_want_you", "goop_is_good", "happy_village", "friendly_guards", "now_hiring", "smile"]
    ims = [Image.open(pdir / f"{n}.png").convert("RGBA") for n in names if (pdir / f"{n}.png").exists()]
    if not ims:
        return
    scale, pad, bg = 3, 16, (34, 36, 40, 255)
    width = sum(im.width * scale for im in ims) + pad * (len(ims) + 1)
    height = max(im.height * scale for im in ims) + pad * 2
    sheet = Image.new("RGBA", (width, height), bg)
    x = pad
    for im in ims:
        big = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
        sheet.alpha_composite(big, (x, height - pad - big.height))
        x += big.width + pad
    sheet.save(out / "company-posters.png", optimize=True)


def market_pictures(out):
    """Round 20: the three market job sites (front with the top above it), drawn from the current textures."""
    blk = ASSETS / "textures/block"
    names = ["market_counter", "produce_stand", "ledger_desk"]
    if not all((blk / f"{n}_front.png").exists() and (blk / f"{n}_top.png").exists() for n in names):
        return
    scale, pad, bg = 6, 16, (34, 36, 40, 255)
    w = 16 * scale
    sheet = Image.new("RGBA", (len(names) * (w + pad) + pad, w + w // 2 + pad * 2), bg)
    for i, n in enumerate(names):
        top = Image.open(blk / f"{n}_top.png").convert("RGBA").resize((w, w // 2), Image.NEAREST)
        front = Image.open(blk / f"{n}_front.png").convert("RGBA").resize((w, w), Image.NEAREST)
        x = pad + i * (w + pad)
        sheet.alpha_composite(top, (x, pad))
        sheet.alpha_composite(front, (x, pad + w // 2))
    sheet.save(out / "market-job-sites.png", optimize=True)


def gallery_html(stem, out):
    pics = GALLERY.get(stem, [])
    figs = []
    for name, caption in pics:
        src = WIKI_IMAGES / name
        if src.exists():
            (out / name).write_bytes(src.read_bytes())
        if not (out / name).exists():
            continue
        figs.append(f'<figure><img src="{name}" alt="{html.escape(caption)}" loading="lazy"><figcaption>{html.escape(caption)}</figcaption></figure>')
    return f'<div class="gallery">{"".join(figs)}</div>' if figs else ""


# ------------------------------------------------------------------------------------------------ page assembly

def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "build/wiki"
    out.mkdir(parents=True, exist_ok=True)
    where, cols = build_atlas(out)
    lawn_picture(out)
    people_pictures(out)
    poster_pictures(out)
    goopified_pictures(out)
    market_pictures(out)
    recipes = load_recipes()
    pages = read_pages()
    chapters = sorted([p for p in pages.values() if not p["parent"] and not p["classified"] and p["stem"] != "index"],
                      key=lambda p: p["pos"])
    endgame = [pages[s] for s in ("classified_union", "classified_founder", "classified_shards", "classified_board") if s in pages]
    titles = {"classified_union": "Off the Record", "classified_founder": "The Founder's Visit",
              "classified_shards": "Goop Shards", "classified_board": "Under New Management"}
    for p in endgame:
        p["title"] = titles.get(p["stem"], p["title"])

    articles, toc, search = [], [], []

    def add(p, cat, cat_id, spoil=False, extra_html=""):
        body = facts_html(p["stem"]) + render_body(p, pages, where, recipes)
        badge = unlock_text(p["when"]) if p["when"] and not spoil else ""
        kids_of = [c for c in pages.values() if c["parent"] == p["stem"]]
        head_icon = icon(p["icon"], where, 64, False) if p["icon"] else ""
        content = f'<div class="prose">{body}{extra_html}</div>'
        if spoil:
            content = (f'<div class="gate spoil page"><p><strong>Endgame spoilers.</strong> This page explains part of the ending. '
                       f'It stays hidden in the in-game handbook until you get there.</p><button class="reveal" type="button" '
                       f'aria-expanded="false">Show the page</button><div class="hide" aria-hidden="true">{content}</div></div>')
        articles.append(
            f'<article id="{p["id"]}" data-cat="{cat_id}" hidden><p class="crumb"><a href="#{cat_id}">{html.escape(cat)}</a></p>'
            f'<header class="ph">{head_icon}<div><h1>{html.escape(p["title"])}</h1>'
            f'{f"<p class=stamp>{html.escape(badge)}</p>" if badge else ""}</div></header>{content}</article>')
        plain = re.sub(r"<[^>]+>", " ", body)
        plain = html.unescape(re.sub(r"\s+", " ", plain)).strip()
        search.append({"id": p["id"], "t": p["title"], "c": cat, "x": "" if spoil else plain[:4000], "s": 1 if spoil else 0})
        _ = kids_of

    unused = {f.stem for f in FACTS.glob("*.md")} - set(pages)
    assert not unused, f"wiki_facts without a handbook page: {unused}"
    for ch in chapters:
        kids = sorted([c for c in pages.values() if c["parent"] == ch["stem"]], key=lambda c: c["pos"])
        add(ch, ch["title"], ch["id"], extra_html=gallery_html(ch["stem"], out))
        def walk(ps):  # grandchildren too (e.g. grounds -> overtime)
            for k in ps:
                add(k, ch["title"], ch["id"], extra_html=gallery_html(k["stem"], out))
                walk(sorted([c for c in pages.values() if c["parent"] == k["stem"]], key=lambda c: c["pos"]))
        walk(kids)
        toc.append((ch, kids))
    for p in endgame:
        add(p, "Endgame (spoilers)", "endgame", spoil=True)
    villages = village_pages()
    for vid, title, summary, body, gal in villages:
        sub = ""
        if vid == "villages":
            sub = "<nav class=\"subs\">" + "".join(f'<a class="sub" href="#{v[0]}"><span>{html.escape(v[1])}</span></a>'
                                                for v in villages[1:]) + "</nav>"
        crumb = "" if vid == "villages" else '<p class="crumb"><a href="#villages">Villages</a></p>'
        articles.append(f'<article id="{vid}" data-cat="villages" hidden>{crumb}'
                        f'<header class="ph"><div><h1>{html.escape(title)}</h1><p class="stamp">{html.escape(summary)}</p></div></header>'
                        f'<div class="prose">{body}{gallery_html(gal, out) if gal else ""}{sub}</div></article>')
        plain = re.sub(r"<[^>]+>", " ", body)
        search.append({"id": vid, "t": title, "c": "Villages", "x": html.unescape(re.sub(r"\s+", " ", plain))[:4000], "s": 0})
    mechanics = mechanics_pages()
    for mid, title, summary, body, spoil in mechanics:
        head = (f'<article id="{mid}" data-cat="mechanics" hidden><p class="crumb"><a href="#mechanics">How it works</a></p>'
                f'<header class="ph"><div><h1>{html.escape(title)}</h1><p class="stamp">{html.escape(summary)}</p></div></header>')
        if spoil:
            articles.append(head +
                f'<div class="gate spoil page"><p><strong>Spoilers.</strong> This page explains how things work under the hood, '
                f'with real numbers, including parts of the game you may not have reached yet.</p><button class="reveal" type="button" '
                f'aria-expanded="false">Show the page</button><div class="hide" aria-hidden="true"><div class="prose">{body}</div></div></div></article>')
            search.append({"id": mid, "t": title, "c": "How it works", "x": summary, "s": 1})
        else:
            articles.append(head + f'<div class="prose">{body}</div></article>')
            plain = re.sub(r"<[^>]+>", " ", GATE.sub("", body))
            search.append({"id": mid, "t": title, "c": "How it works", "x": html.unescape(re.sub(r"\s+", " ", plain))[:4000], "s": 0})

    # Start page content comes from the handbook's own index.
    start = render_body(pages["index"], pages, where, recipes)
    start = re.sub(r"<p>Pick a chapter.*?</p>", "", start, flags=re.S)
    start = re.sub(r"<ul>.*?</ul>", "", start, count=1, flags=re.S)
    start = re.sub(r'<div class="shots">.*?</div>', "", start, count=1, flags=re.S)

    toc_html = []
    for ch, kids in toc:
        items = "".join(f'<li><a href="#{k["id"]}">{html.escape(k["title"])}</a></li>' for k in kids)
        toc_html.append(f'<li class="cat"><a class="ch" href="#{ch["id"]}">{icon(ch["icon"], where, 24, False) if ch["icon"] else ""}'
                        f'<span>{html.escape(ch["title"])}</span></a><ul>{items}</ul></li>')
    if villages:
        toc_html.append('<li class="cat"><a class="ch" href="#villages"><i class="ic glyph" aria-hidden="true">&#8962;</i><span>Villages</span></a><ul>'
                        + "".join(f'<li><a href="#{v[0]}">{html.escape(v[1])}</a></li>' for v in villages[1:]) + "</ul></li>")
    toc_html.append('<li class="cat"><a class="ch" href="#endgame"><i class="ic glyph" aria-hidden="true">!</i><span>Endgame (spoilers)</span></a><ul>'
                    + "".join(f'<li><a href="#{p["id"]}">{html.escape(p["title"])}</a></li>' for p in endgame) + "</ul></li>")
    toc_html.append('<li class="cat"><a class="ch" href="#mechanics"><i class="ic glyph" aria-hidden="true">?</i><span>How it works</span></a><ul>'
                    + "".join(f'<li><a href="#{m[0]}">{html.escape(m[1])}{" (spoilers)" if m[4] else ""}</a></li>' for m in mechanics) + "</ul></li>")
    toc_html.append('<li class="cat"><a class="ch" href="#story"><i class="ic glyph" aria-hidden="true">&#167;</i><span>Story (spoilers)</span></a></li>')
    toc_html.append('<li class="cat"><a class="ch" href="#server-owners"><i class="ic glyph" aria-hidden="true">#</i><span>Server owners</span></a></li>')
    toc_html.append('<li class="cat"><a class="ch" href="#inspirations"><i class="ic glyph" aria-hidden="true">&#9733;</i><span>Credits and inspirations</span></a></li>')

    cards = []
    for ch, kids in toc:
        cards.append(f'<a class="card" href="#{ch["id"]}">{icon(ch["icon"], where, 48, False) if ch["icon"] else ""}'
                     f'<span><b>{html.escape(ch["title"])}</b><small>{len(kids) + 1} pages</small></span></a>')
    if villages:
        cards.append('<a class="card" href="#villages"><i class="ic glyph big" aria-hidden="true">&#8962;</i>'
                     f'<span><b>Villages</b><small>{len(villages)} pages</small></span></a>')
    cards.append('<a class="card hazard" href="#endgame"><i class="ic glyph big" aria-hidden="true">!</i>'
                 f'<span><b>Endgame</b><small>{len(endgame)} pages, spoilers</small></span></a>')

    cards.append('<a class="card hazard" href="#mechanics"><i class="ic glyph big" aria-hidden="true">?</i>'
                 f'<span><b>How it works</b><small>{len(mechanics)} pages, mostly spoilers</small></span></a>')
    mech_list = "".join(f'<a class="sub" href="#{m[0]}"><span>{html.escape(m[1])}{" (spoilers)" if m[4] else ""}</span></a>' for m in mechanics)
    articles.append(
        '<article id="mechanics" data-cat="mechanics" hidden><header class="ph"><div><h1>How it works</h1>'
        '<p class="stamp">The numbers and rules behind the mod</p></div></header><div class="prose">'
        '<p>Creatures and enemies, goop grass, goop farms, guards and villages, office life, and how the machines work '
        'together, with real numbers. Spoiler pages ask before they show anything, and the biggest spoilers inside a page '
        'ask again. The machines guide is safe to read.</p>' f'<nav class="subs">{mech_list}</nav></div></article>')
    endgame_list = "".join(f'<a class="sub" href="#{p["id"]}"><span>{html.escape(p["title"])}</span></a>' for p in endgame)
    articles.append(
        '<article id="endgame" data-cat="endgame" hidden><header class="ph"><div><h1>Endgame (spoilers)</h1>'
        '<p class="stamp">Hidden in the in-game handbook until you reach each part</p></div></header><div class="prose">'
        '<p>These pages cover the last part of the mod: the Union, the boss fight, its rewards and what happens after. Each one '
        'asks before it shows anything.</p>' f'<nav class="subs">{endgame_list}</nav></div></article>')
    articles.append(
        '<article id="story" data-cat="story" hidden><header class="ph"><div><h1>The story so far</h1>'
        '<p class="stamp">Every file after the first is a spoiler. Declassify them one at a time.</p></div></header>'
        f'<div class="prose files">{story_html()}<p class="muted">An outline only: the memos and mail in game tell it properly, '
        'and they aren\'t quoted here.</p></div></article>')
    articles.append(
        '<article id="server-owners" data-cat="server-owners" hidden><header class="ph"><div><h1>Server owners</h1>'
        '<p class="stamp">Settings, commands, data packs and performance</p></div></header>'
        f'<div class="prose">{server_html()}</div></article>')
    articles.append(
        '<article id="inspirations" data-cat="inspirations" hidden><header class="ph"><div><h1>Credits and inspirations</h1>'
        '<p class="stamp">Where the ideas came from, and the mods it works with</p></div></header>'
        f'<div class="prose">{credits_html()}</div></article>')
    search.append({"id": "inspirations", "t": "Credits and inspirations", "c": "Credits",
                   "x": " ".join(f"{n} {w}" for n, _, w, sp in INSPIRATIONS if not sp) + " " + " ".join(f"{n} {w}" for n, w in INTEGRATIONS),
                   "s": 0})
    search.append({"id": "story", "t": "The story so far", "c": "Story", "x": "story lore chapters spoilers", "s": 1})
    search.append({"id": "server-owners", "t": "Server owners", "c": "Server owners",
                   "x": re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", server_html()))).strip()[:8000], "s": 0})

    wall_ids = ["middlemanagement:company_goop", "middlemanagement:keycard", "middlemanagement:employee_handbook",
                "middlemanagement:goop_block", "middlemanagement:enriched_goop", "middlemanagement:company_alloy_rifle",
                "middlemanagement:pocket_computer", "middlemanagement:signal_jammer", "middlemanagement:goop_canister",
                "middlemanagement:transit_pad", "middlemanagement:company_camera", "middlemanagement:company_alloy",
                "middlemanagement:synthesizer", "middlemanagement:goop_enricher", "middlemanagement:locator",
                "middlemanagement:tenure_goop", "middlemanagement:filing_cabinet", "middlemanagement:company_alloy_shield",
                "middlemanagement:goop_pie", "middlemanagement:coffee", "middlemanagement:armor_station",
                "middlemanagement:enriched_goop_block", "middlemanagement:company_scanner", "middlemanagement:world_seed"]
    wall = "".join(icon(i, where, 64, False) for i in wall_ids if i in where)

    template = (ROOT / "tools/wiki_template.html").read_text()
    page = (template.replace("{{COLS}}", str(cols)).replace("{{TOC}}", "".join(toc_html)).replace("{{CARDS}}", "".join(cards))
            .replace("{{START}}", start).replace("{{ARTICLES}}", "".join(articles)).replace("{{WALL}}", wall)
            .replace("{{SEARCH}}", json.dumps(search, ensure_ascii=False).replace("</", "<\\/"))
            .replace("{{COUNT}}", str(len(pages) - 1)).replace("{{ITEMS}}", str(len(where))))
    (out / "index.html").write_text(page)
    print(f"wrote {out / 'index.html'} ({len(page) // 1024} KB), {len(where)} icons, {len(articles)} pages")


if __name__ == "__main__":
    main()
