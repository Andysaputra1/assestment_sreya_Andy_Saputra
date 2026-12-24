# Management Aset

Aplikasi peminjaman aset dengan **Spring Boot (Java 21)**, **React (TypeScript)**, dan **MySQL 8.4**. Admin mengelola inventaris, meninjau pengajuan, dan mencatat pengembalian. Peminjam bisa melihat jadwal, mengajukan peminjaman, dan mengonfirmasi penerimaan aset.

[Dokumentasi API (Word)](docs/Management-Aset-API.docx) · [ERD](#diagram-database) · [Data demo](backend/src/main/resources/db/migration/)

## Jalankan dengan Docker

Gunakan Docker Desktop atau Docker Engine dengan Docker Compose v2. Jalankan perintah berikut dari folder yang berisi [compose.yaml](compose.yaml).

```sh
docker compose up -d --build --wait
```

Buka **[halaman login](http://127.0.0.1:5173/login)**. File [`.env`](.env) sudah berisi konfigurasi demo lokal. Semua nilainya bersifat publik. MySQL otomatis membuat tabel dan mengisi data demo saat database masih kosong.

| Akun | Password | Peran |
| --- | --- | --- |
| `admin` | `Admin132` | Admin |
| `user` | `User132` | Peminjam dengan riwayat contoh |
| `user2` | `User132` | Peminjam kedua untuk uji bentrok jadwal |

## Coba peminjaman

1. Masuk sebagai `user2`. Di **Aset Tersedia**, buka **Periode pinjam**. Pilih hari ini dua kali untuk meminjam satu hari, lalu klik **Terapkan**. Cari `HP-005`, klik **Ajukan**, isi keperluan, lalu kirim. Tanggal sudah terisi sesuai filter.
2. Masuk sebagai `admin`. Buka **Pengajuan Peminjaman**, cari `HP-005`, lalu klik **Setujui**. Periksa keperluan peminjam dan konfirmasi. Admin bisa menulis alasan persetujuan atau penolakan yang dapat dibaca peminjam di detail pengajuan.
3. Kembali sebagai `user2`. Buka **Pengajuan Saya** dan klik **Aset diterima** setelah menerima barang.
4. Setelah barang kembali, masuk sebagai `admin` dan klik **Dikembalikan** pada pengajuan tersebut.

**Pinjam lagi dan batalkan.** Saat masih meminjam aset, pilih **Pinjam di hari lain** di tab **Aset Tersedia**. Pilih tanggal kosong untuk membuat transaksi baru. Di **Pengajuan Saya**, klik **Batalkan** pada pengajuan yang masih berstatus **Diajukan**. Setelah dikonfirmasi, tanggal itu tersedia lagi dan pinjaman lama tetap berjalan.

**Uji bentrok jadwal** dengan membuka `HP-002` sebagai `user2` pada database baru. Tanggal yang sudah dipesan oleh `user` tampak pudar dan tidak bisa dipilih. Jika tanggal 7–8 sudah dipesan, rentang 3–9 juga ditolak. Rentang 3–6 atau 9–10 bisa dipilih jika masih kosong.

## API dan pengoperasian

API berjalan di `http://127.0.0.1:8081`. Kirim `POST /api/auth/login` dengan JSON `{"username":"user2","password":"User132"}`. Gunakan `Authorization: Bearer <token>` untuk mengakses rute sesuai peran. JWT berlaku 24 jam.

- Jika aplikasi belum terbuka, cek [status API](http://127.0.0.1:8081/actuator/health), `docker compose ps`, dan `docker compose logs --tail=50`.
- Jalankan `docker compose down` untuk berhenti. Data tetap tersimpan di volume `mysql_data`.
- Jika memakai database dari versi sebelum fitur pembatalan, jalankan [migrasi pembatalan](backend/src/main/resources/db/migration/2026_12_24_005_loan_cancellation.sql) satu kali di MySQL. Database baru sudah menyertakannya.

## Diagram database

[![ERD kategori, aset, pengguna, peminjaman, dan riwayat peminjaman](docs/Management-Aset-ERD.png)](docs/Management-Aset-ERD.png)

[Buka ukuran penuh](docs/Management-Aset-ERD.png) · [File draw.io](docs/Interview_sreeya.drawio.svg) · [Skema awal](backend/src/main/resources/db/migration/2025_12_23_001_initial_database.sql) · [Migrasi pembatalan](backend/src/main/resources/db/migration/2026_12_24_005_loan_cancellation.sql)

Saat admin menyetujui pengajuan, aplikasi menyimpan nama aset dan kategori di `tr_asset_loan_histories`. Riwayat tetap menampilkan nama saat persetujuan meskipun data aset atau kategori berubah.
