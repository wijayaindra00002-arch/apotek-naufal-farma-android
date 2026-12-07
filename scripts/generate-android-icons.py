from pathlib import Path
import shutil
import cairosvg
root = Path(__file__).resolve().parents[1]
res = root / "android" / "app" / "src" / "main" / "res"
assets = root / "android-assets"
for folder in ("mipmap-anydpi-v26", "values"):
    (res / folder).mkdir(parents=True, exist_ok=True)
(res / "mipmap-anydpi-v26/ic_launcher.xml").write_text('''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
 <background android:drawable="@color/ic_launcher_background"/>
 <foreground android:drawable="@mipmap/ic_launcher_foreground"/>
 <monochrome android:drawable="@mipmap/ic_launcher_monochrome"/>
</adaptive-icon>''')
shutil.copy2(res / "mipmap-anydpi-v26/ic_launcher.xml", res / "mipmap-anydpi-v26/ic_launcher_round.xml")
(res / "values/ic_launcher_background.xml").write_text('''<?xml version="1.0" encoding="utf-8"?>
<resources><color name="ic_launcher_background">#0B8F69</color></resources>''')
logo = (root / "www/naufal-farma-logo.svg").read_bytes()
for density, size in {"mdpi":48, "hdpi":72, "xhdpi":96, "xxhdpi":144, "xxxhdpi":192}.items():
    folder = res / f"mipmap-{density}"
    folder.mkdir(parents=True, exist_ok=True)
    target = folder / "ic_launcher.png"
    cairosvg.svg2png(bytestring=logo, write_to=str(target), output_width=size, output_height=size)
    shutil.copy2(target, folder / "ic_launcher_round.png")
folder = res / "mipmap-nodpi"
folder.mkdir(parents=True, exist_ok=True)
for src, dst in (("ic_launcher_foreground.svg","ic_launcher_foreground.png"),("ic_launcher_monochrome.svg","ic_launcher_monochrome.png")):
    cairosvg.svg2png(url=str(assets / src), write_to=str(folder / dst), output_width=432, output_height=432)
print("Launcher assets generated for all Android densities and adaptive icons.")

# Explicitly bind the branded launcher assets in the app manifest.
manifest = root / "android" / "app" / "src" / "main" / "AndroidManifest.xml"
if manifest.exists():
    content = manifest.read_text()
    import re
    app_match = re.search(r'<application\\b[^>]*>', content)
    if app_match:
        tag = app_match.group(0)
        tag = re.sub(r'\\s+android:icon="[^"]+"', '', tag)
        tag = re.sub(r'\\s+android:roundIcon="[^"]+"', '', tag)
        tag = tag[:-1] + ' android:icon="@mipmap/ic_launcher" android:roundIcon="@mipmap/ic_launcher_round">'
        content = content[:app_match.start()] + tag + content[app_match.end():]
    manifest.write_text(content)
