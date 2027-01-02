#!/usr/bin/env python3
"""Checks every translation against values/strings.xml and lists English still typed into Kotlin."""
import re, sys, glob, pathlib, xml.etree.ElementTree as ET
root = pathlib.Path(__file__).resolve().parent.parent / "app/src/main"

def load(path):
    out = {}
    for e in ET.parse(path).getroot():
        text = " ".join("".join(x.itertext()) for x in (e if len(e) else [e]))
        out[e.get("name")] = sorted(set(re.findall(r"%(?:\d\$)?[.\d]*[sdf]", text)))
    return out

base, failed = load(root / "res/values/strings.xml"), False
for path in sorted(root.glob("res/values-*/strings.xml")):
    name = path.parent.name
    if name.startswith("values-en"):  # spelling overrides only
        continue
    other = load(path)
    problems = [f"missing {k}" for k in base if k not in other and k != "app_name"]
    problems += [f"unknown {k}" for k in other if k not in base]
    problems += [f"placeholders differ {k}" for k in other if k in base and other[k] != base[k]]
    failed |= bool(problems)
    print(f"{name}: {len(problems)} problem(s)", *problems, sep="\n  ")

# Names and brands that are meant to stay as they are. Add here only on purpose.
SAME_AS_ENGLISH = {"app_name", "ui_avefiles", "s_158_pip", "w_abc", "m_60_play_store", "ed_nightcore",
                   "z_unit_seconds", "z_unit_hz", "z_unit_khz", "z_unit_db", "z_unit_kbps", "z_unit_bytes"}
# Words one language writes the same way as English.
SAME_IN = {"tr": set("alarm_tone ed_karaoke ed_mono ed_video w_letter w_polaroid w_neon w_oval w_mono w_noir z_p0 z_p8 z_p9 lic_g_video".split()),
    "pt": set("""set_normal place_downloads ap_links apps playlists zoom lock_one lock_five vt_volume vt_original ed_original ed_mono ed_auto s_42_apps s_109_volume s_156_keyframe w_fade w_pop w_zoom w_polaroid w_neon w_original w_mono w_noir w_volume w_auto dup_original c_days z_c5 z_p0 z_p2 z_p4 z_p5 z_p6 z_p7 z_p8 z_p9 language_bengali""".split()),
    "es": set("""set_normal apps lock_one lock_five zoom vt_original ed_original ed_mono ed_auto ed_karaoke s_42_apps w_audio w_pop w_zoom w_polaroid w_original w_mono w_noir w_sans w_serif w_abc w_auto w_sepia z_c2 z_c5 z_p0 z_p4 z_p6 z_p7 z_p8 z_p9 z_p2 dup_original only_audio only_videos details info language_hindi ui_info vt_sticker ed_video s_85_info w_videos w_info w_sticker z_c1 lic_g_video""".split()),
    "in": set("""set_normal set_default zoom bass only_videos only_audio details info playlists ed_video ed_mono ed_8d ed_karaoke ed_nightcore ed_bass_value ed_treble_value s_109_volume s_85_info s_156_keyframe ui_info ui_album vt_edit vt_volume vt_zoom w_videos w_audio w_info w_folder w_format w_margin w_detail w_abc w_zoom w_polaroid w_sans w_serif w_label w_neon w_oval w_sepia w_mono w_noir w_volume w_preset z_c1 z_c2 z_c7 z_p0 z_p2 z_p4 z_p6 z_p7 z_p8 z_p9 lic_g_video lic_markdown file_count folder_count m_62_package_nversion_n w_files w_letter language_hindi language_bengali language_swahili language_thai s_42_apps viewer_edit edit_audio alarm_tone s_2_edit s_92_internal w_internal""".split())}
# Plural forms each language must have. Add a language here before translating it.
FORMS = {code: {"one", "other"} for code in ("bn", "hi", "es", "pt", "it", "fr", "de", "tr", "sw")}
# CLDR also gives these a form for large round numbers; lint asks for it.
FORMS |= {code: {"one", "many", "other"} for code in ("es", "pt")}
FORMS |= {code: {"other"} for code in ("zh", "in", "th", "vi")}
# Android looks for these under their old codes, so a folder with the new code is never loaded.
OLD_CODES = {"id": "in", "he": "iw", "yi": "ji"}
ASSET_CODE = {old: new for new, old in OLD_CODES.items()}
FORMS["ru"] = {"one", "few", "many", "other"}

english_tree = {e.get("name"): "".join(e.itertext()) for e in ET.parse(root / "res/values/strings.xml").getroot() if e.tag == "string"}
for path in sorted(root.glob("res/values-*/strings.xml")):
    name = path.parent.name
    if name.startswith("values-en"):
        continue
    lang, problems = name.split("-")[1], []
    if lang in OLD_CODES:
        problems.append(f"Android does not load this folder; rename it values-{OLD_CODES[lang]}")
    if lang not in FORMS:
        problems.append(f"add the plural forms of '{lang}' to FORMS in this script")
    for e in ET.parse(path).getroot():
        key = e.get("name")
        if e.tag == "plurals":
            gone = FORMS.get(lang, {"other"}) - {i.get("quantity") for i in e}
            if gone:
                problems.append(f"plural {key} lacks: {', '.join(sorted(gone))}")
        elif key not in SAME_AS_ENGLISH | SAME_IN.get(lang, set()) and "".join(e.itertext()) == english_tree.get(key) and re.search("[A-Za-z]{2}", english_tree[key]):
            problems.append(f"still English: {key}")
    if problems:
        failed = True
        print(f"{name}:", *problems, sep="\n  ")

# Errors from the core module reach the screen through CoreWords, so each needs a line there.
core_words = (root / "kotlin/app/avefiles/CoreWords.kt").read_text(encoding="utf-8")
for f in (root.parents[2] / "core/src/main").glob("**/*.kt"):
    for message in re.findall(r'(?:IOException|\bfail)\("([^"$]+)"', f.read_text(encoding="utf-8")):
        if message != "Expected :" and f'"{message}"' not in core_words:
            failed = True
            print(f"{f.name}: add to CoreWords.kt: {message}")

# English added to a file name, such as "photo (edited).jpg".
for f in root.glob("kotlin/**/*.kt"):
    for bad in re.findall(r'\} \([a-z]+\)[."]', f.read_text(encoding="utf-8")):
        failed = True
        print(f"{f.name}: English in a file name: {bad}")

# English used as a stand-in name, or passed along as a file name label.
for f in root.glob("kotlin/**/*.kt"):
    for bad in re.findall(r'if(?:Blank|Empty) \{ "[A-Za-z]{3,}"|\bcopy\([^)\n]*, "[a-z]+"\)', f.read_text(encoding="utf-8")):
        failed = True
        print(f"{f.name}: English fallback or file label: {bad}")

def values(path):
    return {e.get("name"): "".join(e.itertext()) for e in ET.parse(path).getroot() if e.tag == "string"}

def plain(v):
    v = v[1:-1] if len(v) > 1 and v[0] == v[-1] == '"' else v.strip()
    return v.replace("\\'", "'").replace('\\"', '"')

# A percent sign, a space and a letter reads as a format code, and Android lint stops the build.
for path in sorted(root.glob("res/values*/strings.xml")):
    for e in ET.parse(path).getroot().iter():
        if e.get("formatted") != "false" and re.search(r"(?<!%)% [-#+ 0,(<]*[\d.]*[bhscdoxefgaBHSCXEGAtT](?![^\W\d_]{9})", "".join(e.text or "")):
            failed = True
            print(f"{path.parent.name}: percent sign read as a format code, add formatted=\"false\": {e.text}")

# Leftovers from another template style, and edge spaces that the English keeps on purpose.
english_raw = values(root / "res/values/strings.xml")
for path in sorted(root.glob("res/values-*/strings.xml")):
    name = path.parent.name
    if name.startswith("values-en"):
        continue
    for key, v in values(path).items():
        source = english_raw.get(key, "")
        if re.search(r"\{\d*\}|\$\{", v) and not re.search(r"\{\d*\}|\$\{", source):
            failed = True
            print(f"{name}: template leftover in {key}: {v}")
        if source[:1] == source[-1:] == '"' and source[-2:-1] == " " and not plain(v).endswith((" ", "：", "，", "。")):
            failed = True
            print(f"{name}: {key} lost its trailing space")

def rules(file, name):
    """The (words looked for, icon) lines of an icon chooser in Kotlin."""
    text = (root / "kotlin/app/avefiles" / file).read_text(encoding="utf-8")
    body = text[text.index(f"fun {name}("):]
    lines = [l.strip().split("->", 1) for l in body[:body.index("\n}\n")].split("\n") if "->" in l and "fun " not in l]
    if len(lines) < 10:
        sys.exit(f"cannot read {name}; update tools/check_translations.py")
    return lines

def icon(chooser, label):
    word = label.lower()
    for test, result in chooser:
        py = re.sub(r"has\(([^)]*)\)", r"any(p in l for p in [\1])", test.strip())
        py = re.sub(r"'(.)' in word", r"'\1' in l", py).replace('word.endsWith("×")', 'l.endswith("×")')
        py = py.replace("word ==", "l ==").replace("l.length", "len(l)").replace("||", " or ").replace("&&", " and ")
        if py == "else" or eval(py, {"l": word}):
            return result + str("resize" in word) if "resize" in result else result

chrome = (root / "kotlin/app/avefiles/ui/ViewerChrome.kt").read_text(encoding="utf-8")
SHORTENED = re.findall(r'english == "([^"]+)"', chrome)
choosers = [rules("ui/Parts.kt", "iconFor"), rules("ui/screens/ImageEditor.kt", "pillIcon")]
english = {k: plain(v) for k, v in values(root / "res/values/strings.xml").items()}
for path in sorted(root.glob("res/values*/strings.xml")):
    name, problems = path.parent.name, []
    for key, v in re.findall(r'name="([^"]+)"[^>]*>(.*?)</(?:string|item)>', path.read_text(encoding="utf-8")):
        if not (v.startswith('"') and v.endswith('"')) and (v != v.strip() or "  " in v):
            problems.append(f"spaces would be lost, add double quotes: {key}")
    if name != "values" and not name.startswith("values-en") and path.name == "strings.xml":
        other = {k: plain(v) for k, v in values(path).items()}
        # The same reverse lookup as Words.english.
        same = {}
        for key, source in english.items():
            text = other.get(key, source)
            if "%" not in text:
                same.setdefault(text, []).append(source)
        back = {text: max(all_, key=all_.count) for text, all_ in same.items()}
        for key, source in english.items():
            text = other.get(key, source)
            if "%" not in text and any(icon(c, back[text]) != icon(c, source) for c in choosers):
                problems.append(f'wrong icon for {key}: "{text}" reads back as "{back[text]}", not "{source}"')
        # Buttons that show a shorter word find their label by its English, so it must read back the same.
        for source in SHORTENED:
            for key in (k for k, v in english.items() if v == source):
                text = other.get(key, source)
                if back.get(text, source) != source:
                    problems.append(f'short word lost for {key}: "{text}" reads back as "{back[text]}"')
        # Labels with a number or name in them are matched by pattern, and must keep their icon too.
        lang = name.split("-")[1]
        lang = ASSET_CODE.get(lang, lang)
        policy, own = root / "assets/privacy.txt", root / f"assets/privacy-{lang}.txt"
        heads = lambda f: sum(l.startswith("## ") for l in f.read_text(encoding="utf-8").splitlines())
        if not own.exists() or heads(own) != heads(policy):
            problems.append(f"assets/privacy-{lang}.txt is missing or has different headings")
    if problems:
        failed = True
        print(f"{name}:", *problems, sep="\n  ")

for f in glob.glob(str(root / "kotlin/**/*.kt"), recursive=True):
    for bad in re.findall(r'"[^"\n]*%[,.0-9]*[df][^"\n]*"\.format\((?![^)\n]*(?:Locale|locale))', open(f, encoding="utf-8").read()):
        failed = True
        print(f"{pathlib.Path(f).name}: number formatted without Words.locale(): {bad}")

# English that starts with a digit, such as "1 file, encrypted", slips past the count below.
for f in root.glob("kotlin/**/*.kt"):
    for bad in re.findall(r'"\d[A-Z]? [a-z]{3,}[^"$\n]*"', re.sub(r"(?m)^\s*(//|/\*|\*).*$", "", f.read_text(encoding="utf-8"))):
        failed = True
        print(f"{f.name}: English typed into Kotlin: {bad}")

# Single words typed into a list, such as "muted".takeIf, and numbers that skip the language's decimal mark.
for f in root.glob("kotlin/**/*.kt"):
    text = f.read_text(encoding="utf-8")
    for bad in re.findall(r'"[a-z]{3,}"\.takeIf \{[^}]*\}(?=, |,\n)', text):
        if f.name not in ("AudioEditor.kt", "ImageTools.kt"):  # a file type, and a key translated where shown
            failed = True
            print(f"{f.name}: word typed into Kotlin: {bad}")
    for bad in re.findall(r'"\$\{[\w.]*[sS]peed\}[x×]"|Text\("[-+]\d+\.\d+"\)', text):
        failed = True
        print(f"{f.name}: decimal number without the language's mark, use Words.number: {bad}")

# A unit typed after a value, such as "$hz Hz", stays Latin in every language.
for f in root.glob("kotlin/**/*.kt"):
    for bad in re.findall(r'(?:\$\{[^}]*\}|\$\w+|%\.\d+f) ?(?:s|Hz|kHz|dB|kbps|B)(?=["\)])', f.read_text(encoding="utf-8")):
        failed = True
        print(f"{f.name}: unit typed into Kotlin, use a z_unit_ string: {bad}")

# A plural form that drops the number is wrong where "one" also means 21, as in Russian.
number = lambda t: sorted(re.findall(r"%(?:\d\$)?[.\d]*[sdf]", t or ""))
source = {e.get("name"): number(e[-1].text) for e in ET.parse(root / "res/values/strings.xml").getroot() if e.tag == "plurals"}
for path in sorted(root.glob("res/values*/strings.xml")):
    for e in ET.parse(path).getroot():
        if e.tag == "plurals":
            for item in e:
                if number(item.text) != source[e.get("name")]:
                    failed = True
                    print(f"{path.parent.name}: plural {e.get('name')} ({item.get('quantity')}) lost its number")

# A rough count: quoted text that starts with a capital and has a space in it.
left = {}
for f in glob.glob(str(root / "kotlin/**/*.kt"), recursive=True):
    if pathlib.Path(f).name in ("CoreWords.kt", "Licenses.kt"):  # lookup keys and legal notices
        continue
    n = len(re.findall(r'"[A-Z][a-z’]* [^"\n]+"', open(f, encoding="utf-8").read()))
    if n:
        left[pathlib.Path(f).name] = n
print(f"Possible hardcoded English: {sum(left.values())} in {len(left)} files")
for f, n in sorted(left.items(), key=lambda x: -x[1]):
    print(f"  {n:4} {f}")
sys.exit(failed)
