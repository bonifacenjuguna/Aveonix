"""Fails if the built APK asks for INTERNET, or for a permission the app's own manifest does not declare."""
import re, sys

manifest = open("app/src/main/AndroidManifest.xml", encoding="utf-8").read()
declared = {m.group(1) for tag in re.findall(r"<uses-permission[^>]*>", manifest) if 'tools:node="remove"' not in tag
            for m in [re.search(r'android:name="([^"]+)"', tag)] if m}
found = set(re.findall(r"uses-permission[^:]*: name='([^']+)'", sys.stdin.read()))
if not found:
    sys.exit("No permissions read from the APK, so nothing was checked")
# AndroidX adds this private one to every app.
added = {p for p in found - declared if not p.endswith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")}
print("\n".join(sorted(found)))
if "android.permission.INTERNET" in found:
    sys.exit("The APK asks for INTERNET")
if added:
    sys.exit("Added by a library, not in the manifest: " + ", ".join(sorted(added)))
