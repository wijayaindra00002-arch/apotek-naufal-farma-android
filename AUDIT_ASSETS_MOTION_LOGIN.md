# Audit Assets, Motion, dan Login — Apotek Naufal Farma

Tanggal audit: 2026-12-23
Branch: audit/login-once-persistent-session

## Ringkasan temuan

### Aset visual
- Master brand sudah memiliki panduan warna Emerald, Pearl White, dan Dark Charcoal, serta logo horizontal, splash, adaptive foreground, dan monochrome.
- Ilustrasi aplikasi dominan SVG ringan. Aset mencakup dashboard, obat, inventaris, barcode, laporan, dan printer.
- CSS dekoratif menambahkan ilustrasi pada beberapa komponen. Pastikan aset tetap dekoratif (pointer-events none) agar tidak menutup area klik/touch.
- Belum ditemukan pipeline 3D khusus atau runtime 3D seperti Three.js. Ilustrasi yang diberi label realistic tetap SVG 2D; tidak tepat disebut objek 3D interaktif.

### Animasi dan performa
- Sudah ada animasi chart, reveal, float, pulse, scan-line, dan transisi kartu.
- Dukungan prefers-reduced-motion sudah ada di beberapa stylesheet.
- Ada aturan motion yang berulang di stylesheet utama, naufal-v2.css, dan v2-1-visual-motion.css. Risiko: animasi yang sama didefinisikan lebih dari sekali, sulit dirawat, dan override bisa saling bertentangan.
- Rekomendasi: satukan token/durasi/easing pada satu motion layer; gunakan animasi pendek dan hemat GPU (opacity/transform), hindari animasi terus-menerus pada banyak kartu; pertahankan reduced-motion.
- Untuk efek 3D, gunakan tilt sangat ringan hanya pada perangkat pointer/hover; jangan wajibkan efek 3D pada layar sentuh atau perangkat Android kelas bawah. Hindari canvas/WebGL sebagai ketergantungan untuk POS.

### Login sekali
- Sebelum perbaikan, status login memakai sessionStorage. Sesi dapat hilang ketika WebView/app process dimulai ulang sehingga pengguna diminta login lagi.
- Perbaikan pada branch ini mengganti penyimpanan status menjadi localStorage. Setelah login berhasil, status bertahan melewati tutup-buka aplikasi dan restart perangkat sampai pengguna menekan Keluar atau data aplikasi dibersihkan.
- Login tetap bersifat lokal di perangkat. Kredensial admin/admin yang tertanam dalam aplikasi bukan autentikasi server dan dapat diekstrak dari APK; jangan gunakan ini sebagai proteksi data sensitif atau sebagai pengganti akun server.
- Tidak ada perubahan pada key database, transaksi, produk, backup/restore, atau sinkronisasi.

## Validasi yang masih diperlukan
- Jalankan GitHub Actions Release APK dari branch ini dan pastikan build serta signing sukses.
- Uji perangkat Android nyata: login pertama, tutup paksa/buka ulang, restart perangkat, logout, dan login kembali.
- Uji seluruh menu, scan barcode, simpan transaksi, printer Bluetooth, backup DB, serta sinkronisasi sebelum merge.
- Bandingkan launcher icon dan splash pada perangkat nyata; build sukses saja tidak membuktikan tampilan akhir.

## Perubahan dalam branch
- www/index.html: status login sekarang disimpan persisten di localStorage; logout tetap menghapus sesi.
