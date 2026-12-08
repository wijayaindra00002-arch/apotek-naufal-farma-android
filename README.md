# Apotek Naufal Farma — Android POS

Package ID: `com.naufalfarma.pos`.

- Android PDF save opens the system file picker using `ACTION_CREATE_DOCUMENT`.
- Thermal receipt printing supports paired Bluetooth Classic ESC/POS printers (58 mm / 80 mm) from the cashier after saving a sale; pair the printer in Android Bluetooth settings first.
- Barcode scan uses Google ML Kit Code Scanner via Google Play services; the scanner UI is provided by Google.
- Unit choices include PCS, BOX, BOTOL, STRIP, DUS, PACK, LUSIN, KARTON, TUBE, SACHET, ROLL, SET, UNIT, LEMBAR, KAPSUL, TABLET.
- Release APK is built by GitHub Actions and uploaded as `Apotek-Naufal-Farma-release`.

## Brand kit

The canonical symbol is the emerald N-and-capsule mark in `www/naufal-farma-logo.svg`. The same logo is used in the app header, browser favicon, and generated report. Horizontal lockup and splash artwork are in `branding/`.

The Android build generates legacy density launcher PNGs, adaptive launcher icons, Android 13+ monochrome icon, and a pearl-white native launch screen from the shared brand artwork. The generation runs after Capacitor sync and before the signed release build.

See `branding/BRAND-GUIDE.md` for brand colors and usage rules. Device installation and visual verification are still required.
