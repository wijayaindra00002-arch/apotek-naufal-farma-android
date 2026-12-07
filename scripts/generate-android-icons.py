from pathlib import Path
import re
import shutil
import xml.etree.ElementTree as ET
import cairosvg

root = Path(__file__).resolve().parents[1]
res = root / "android" / "app" / "src" / "main" / "res"
# Remove Capacitor template launcher artwork before writing the branded set.
for old_mipmap in res.glob("mipmap-*"):
    if old_mipmap.is_dir():
        shutil.rmtree(old_mipmap)
for old_icon in list(res.glob("drawable*/ic_launcher*")):
    if old_icon.is_file():
        old_icon.unlink()
assets = root / "android-assets"
branding = root / "branding"
www = root / "www"
for folder in ("mipmap-anydpi-v26", "mipmap-nodpi", "values", "drawable", "drawable-nodpi"):
    (res / folder).mkdir(parents=True, exist_ok=True)

adaptive = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
 <background android:drawable="@color/ic_launcher_background"/>
 <foreground android:drawable="@mipmap/ic_launcher_foreground"/>
 <monochrome android:drawable="@mipmap/ic_launcher_monochrome"/>
</adaptive-icon>'''
(res / "mipmap-anydpi-v26/ic_launcher.xml").write_text(adaptive)
(res / "mipmap-anydpi-v26/ic_launcher_round.xml").write_text(adaptive)
(res / "values/ic_launcher_background.xml").write_text('''<?xml version="1.0" encoding="utf-8"?>
<resources>
 <color name="ic_launcher_background">#087F60</color>
 <color name="naufal_splash_background">#F2F7F4</color>
</resources>''')

logo = (www / "naufal-farma-logo.svg").read_bytes()
# Legacy launchers use a square icon; the round variant gets a true circular emerald field.
logo_text = logo.decode("utf-8")
round_logo_text, replacements = re.subn(
    r'<rect\s+x="1"\s+y="1"\s+width="62"\s+height="62"\s+rx="19"\s+fill="url\(#bg\)"\s*/>',
    '<circle cx="32" cy="32" r="31" fill="url(#bg)"/>',
    logo_text,
    count=1
)
if replacements != 1:
    raise SystemExit("Expected emerald logo background shape was not found; refusing to generate a stale round icon.")
round_logo = round_logo_text.encode("utf-8")
for density, size in {"mdpi":48, "hdpi":72, "xhdpi":96, "xxhdpi":144, "xxxhdpi":192}.items():
    folder = res / f"mipmap-{density}"
    folder.mkdir(parents=True, exist_ok=True)
    cairosvg.svg2png(bytestring=logo, write_to=str(folder / "ic_launcher.png"), output_width=size, output_height=size)
    cairosvg.svg2png(bytestring=round_logo, write_to=str(folder / "ic_launcher_round.png"), output_width=size, output_height=size)

for src, dst in (("ic_launcher_foreground.svg","ic_launcher_foreground.png"),("ic_launcher_monochrome.svg","ic_launcher_monochrome.png")):
    cairosvg.svg2png(url=str(assets / src), write_to=str(res / "mipmap-nodpi" / dst), output_width=432, output_height=432)

# 9:20 artwork matches tall modern Android screens; the mark itself remains perfectly square.
cairosvg.svg2png(url=str(branding / "splash-screen.svg"),
                 write_to=str(res / "drawable-nodpi" / "naufal_splash_art.png"),
                 output_width=1080, output_height=2400)
(res / "drawable" / "naufal_splash.xml").write_text('''<?xml version="1.0" encoding="utf-8"?>
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
 <item android:drawable="@color/naufal_splash_background"/>
 <item><bitmap android:src="@drawable/naufal_splash_art" android:gravity="fill"/></item>
</layer-list>''')

manifest = root / "android" / "app" / "src" / "main" / "AndroidManifest.xml"
if manifest.exists():
    tree = ET.parse(manifest)
    ET.register_namespace("android", "http://schemas.android.com/apk/res/android")
    root_element = tree.getroot()
    android_ns = "{http://schemas.android.com/apk/res/android}"
    application = root_element.find("application")
    if application is None:
        raise SystemExit("AndroidManifest.xml has no application element")
    application.set(android_ns + "icon", "@mipmap/ic_launcher")
    application.set(android_ns + "roundIcon", "@mipmap/ic_launcher_round")
    launcher_components = 0
    for component in list(application):
        if component.tag not in ("activity", "activity-alias"):
            continue
        is_launcher = False
        for filt in component.findall("intent-filter"):
            actions = [node.get(android_ns + "name") for node in filt.findall("action")]
            categories = [node.get(android_ns + "name") for node in filt.findall("category")]
            if "android.intent.action.MAIN" in actions and "android.intent.category.LAUNCHER" in categories:
                is_launcher = True
                break
        if is_launcher:
            component.set(android_ns + "icon", "@mipmap/ic_launcher")
            component.set(android_ns + "roundIcon", "@mipmap/ic_launcher_round")
            launcher_components += 1
    if launcher_components == 0:
        raise SystemExit("No MAIN/LAUNCHER activity or activity-alias found")
    tree.write(manifest, encoding="utf-8", xml_declaration=True)

activity_theme = None
if manifest.exists():
    activity = re.search(r'<activity\b[^>]*>', manifest.read_text())
    if activity:
        theme_match = re.search(r'android:theme="@style/([^"]+)"', activity.group(0))
        if theme_match:
            activity_theme = theme_match.group(1)

for style_file in list((res / "values").glob("styles.xml")) + list((res / "values").glob("themes.xml")):
    content = style_file.read_text()
    if "naufal_splash" in content:
        continue
    names = re.findall(r'<style\s+name="([^"]+)"', content)
    launch_name = activity_theme or next((name for name in names if "Launch" in name), None)
    if launch_name and launch_name in names:
        pattern = rf'(<style\s+name="{re.escape(launch_name)}"[^>]*>)'
        content = re.sub(pattern, r'\1\n        <item name="android:windowBackground">@drawable/naufal_splash</item>', content, count=1)
        style_file.write_text(content)

print("Brand kit applied: square/round legacy icons, adaptive icons and aspect-correct pearl splash.")
