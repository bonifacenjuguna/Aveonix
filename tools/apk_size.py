"""Prints an APK's size by part, and fails if it is over the limit (in MB, 1 MB = 1,000,000 bytes)."""
import collections, glob, os, sys, zipfile

apks = glob.glob(sys.argv[1])
if len(apks) != 1:
    sys.exit(f"Expected one APK at {sys.argv[1]}, found {len(apks)}")
limit = float(sys.argv[2])
size = os.path.getsize(apks[0]) / 1e6
parts = collections.Counter()
with zipfile.ZipFile(apks[0]) as apk:
    for item in apk.infolist():
        name = item.filename
        if name.endswith(".dex"):
            part = "Code (dex)"
        elif name == "resources.arsc":
            part = "Compiled text and values (resources.arsc)"
        elif name.startswith(("res/", "assets/", "lib/")):
            part = name.split("/")[0]
        else:
            part = "Other"
        parts[part] += item.compress_size
lines = [f"## Unsigned release APK: {size:.2f} MB (limit {limit:g} MB)", "", "| Part | MB |", "|---|---|"]
lines += [f"| {part} | {count / 1e6:.2f} |" for part, count in parts.most_common()]
previous = "previous/apk-size.txt"
if os.path.isfile(previous):
    before = float(open(previous).read())
    lines += ["", f"Change since the last good build on main: {size - before:+.2f} MB"]
with open("apk-size.txt", "w") as out:
    out.write(f"{size:.4f}")
report = "\n".join(lines)
print(report)
if os.environ.get("GITHUB_STEP_SUMMARY"):
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as summary:
        summary.write(report + "\n")
if size > limit:
    sys.exit(f"APK is {size:.2f} MB, over the {limit:g} MB limit")
