# Apotek Naufal Farma — Brand System

## Identitas
- Nama resmi: Apotek Naufal Farma
- Descriptor: POINT OF SALE · INVENTARIS
- Android application ID: com.naufalfarma.pos
- Simbol: monogram N dengan kapsul.

## Palet resmi
| Nama | HEX | Penggunaan |
|---|---|---|
| Emerald | #087F60 | Warna merek utama |
| Emerald Light | #35C99A | Gradasi dan aksen |
| Mint | #B7F3DC | Aksen lembut |
| Pearl White | #FFFFFF | Permukaan terang |
| Pearl Mist | #F2F7F4 | Latar splash |
| Dark Charcoal | #17191B | Permukaan gelap |
| Deep Green | #17382E | Teks di latar terang |

## Master assets
- ../www/naufal-farma-logo.svg — simbol persegi dengan latar emerald; gunakan di header dan favicon.
- logo-horizontal.svg — logo horizontal untuk latar terang.
- logo-horizontal-light.svg — logo horizontal untuk latar gelap.
- splash-screen.svg — komposisi layar pembuka.
- ../android-assets/ic_launcher_foreground.svg — foreground adaptive icon transparan.
- ../android-assets/ic_launcher_monochrome.svg — foreground monochrome Android.

## Aturan pemakaian
- Jangan mengubah proporsi atau memisahkan monogram N dari simbol kapsul.
- Jangan menaruh teks kecil di ikon launcher.
- Ikon legacy wajib memakai master logo persegi yang sudah memiliki latar emerald.
- Adaptive foreground harus transparan; warna latar diatur terpisah melalui resource Android.
- Monochrome harus berupa bentuk putih solid tanpa warna latar.
- Logo horizontal gelap hanya untuk permukaan terang; versi light hanya untuk permukaan gelap.
- Sisakan ruang kosong minimum setara 10% tinggi simbol di sekeliling logo.
- Hindari bevel, outline tambahan, bayangan berat, dan gradasi di luar palet resmi.

## Ukuran dan format
- Master logo: SVG.
- Launcher raster Android: 48, 72, 96, 144, dan 192 px untuk mdpi sampai xxxhdpi.
- Adaptive foreground/monochrome: PNG 432 × 432 dengan transparansi.
- Splash artwork raster: PNG 1080 × 1920 yang dirender dari SVG master.
- Favicon web: SVG master.

## Validasi rilis
- Manifest menunjuk @mipmap/ic_launcher dan @mipmap/ic_launcher_round.
- Adaptive XML menunjuk foreground, background, dan monochrome.
- Splash XML merujuk naufal_splash_art, bukan drawable dirinya sendiri.
- Build release harus sukses dan artefak APK terunggah.
- Uji tampilan launcher dan splash pada perangkat nyata; build sukses saja tidak membuktikan tampilan perangkat.
