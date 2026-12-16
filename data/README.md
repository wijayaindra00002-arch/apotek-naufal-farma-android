# Master CSV GitHub

File sumber master untuk sinkronisasi katalog aplikasi.

- Simpan CSV pada path `data/daftar-item.csv`.
- Gunakan pemisah kolom titik koma atau koma yang konsisten.
- Header wajib mencakup `Kode Item` dan `Nama Item`.
- Jangan tambahkan kolom kemasan, konversi, atau harga BOX yang tidak tersedia pada sumber.
- Aplikasi memperbarui master produk dari file ini, tetapi mempertahankan stok lokal produk yang sudah ada, transaksi, dan penjualan.
- Produk lokal yang tidak ada lagi di CSV tetap dipertahankan dan tidak dihapus otomatis.

