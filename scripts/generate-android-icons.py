from pathlib import Path
import re
import shutil
import cairosvg

root = Path(__file__).resolve().parents[1]
res = root / "android" / "app" / "src" / "main" / "res"
assets = root / "android-assets"
branding = root / "branding"
www = root / "www"

for folder in ("mipmap-anydpi-v26", "values", "drawable", "drawable-nodpi"):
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
<resources><color name="ic_launcher_background">#087F60</color></resources>''')

logo = (www / "naufal-farma-logo.svg").read_bytes()
for density, size in {"mdpi":48, "hdpi":72, "xhdpi":96, "xxhdpi":144, "xxxhdpi":192}.items():
    folder = res / f"mipmap-{density}"
    folder.mkdir(parents=True, exist_ok=True)
    target = folder / "ic_launcher.png"
    cairosvg.svg2png(bytestring=logo, write_to=str(target), output_width=size, output_height=size)
    shutil.copy2(target, folder / "ic_launcher_round.png")

for src, dst in (("ic_launcher_foreground.svg","ic_launcher_foreground.png"),("ic_launcher_monochrome.svg","ic_launcher_monochrome.png")):
    cairosvg.svg2png(url=str(assets / src), write_to=str(res / "mipmap-nodpi" / dst), output_width=432, output_height=432)

# Native Android launch-window art, rendered from the same SVG brand system.
cairosvg.svg2png(url=str(branding / "splash-screen.svg"),
                 write_to=str(res / "drawable-nodpi" / "naufal_splash.png"),
                 output_width=1080, output_height=1920)
(res / "drawable" / "naufal_splash.xml").write_text('''<?xml version="1.0" encoding="utf-8"?>
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
 <item android:drawable="#F2F7F4"/>
 <item><bitmap android:src="@drawable/naufal_splash" android:gravity="fill"/></item>
</layer-list>''')

# Bind the branded launcher icons explicitly in AndroidManifest.
manifest = root / "android" / "app" / "src" / "main" / "AndroidManifest.xml"
if manifest.exists():
    content = manifest.read_text()
    app_match = re.search(r'<application\b[^>]*>', content)
    if app_match:
        tag = app_match.group(0)
        tag = re.sub(r'\s+android:icon="[^"]+"', '', tag)
        tag = re.sub(r'\s+android:roundIcon="[^"]+"', '', tag)
        tag = tag[:-1] + ' android:icon="@mipmap/ic_launcher" android:roundIcon="@mipmap/ic_launcher_round">'
        content = content[:app_match.start()] + tag + content[app_match.end():]
    manifest.write_text(content)

# Use branded art as the native launch window background when Capacitor
# provides a dedicated launch theme.
for style_file in list((res / "values").glob("styles.xml")) + list((res / "values").glob("themes.xml")):
    content = style_file.read_text()
    if "naufal_splash" in content:
        continue
    names = re.findall(r'<style\s+name="([^"]+)"', content)
    launch_name = next((name for name in names if "Launch" in name), None)
    if launch_name:
        pattern = rf'(<style\s+name="{re.escape(launch_name)}"[^>]*>)'
        content = re.sub(pattern, r'\1\n        <item name="android:windowBackground">@drawable/naufal_splash</item>', content, count=1)
        style_file.write_text(content)

print("Brand kit applied: launcher icons and native pearl splash screen.")
