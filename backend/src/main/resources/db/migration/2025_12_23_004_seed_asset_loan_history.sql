-- Jalankan setelah seed akun dan aset pada database baru.
START TRANSACTION;

SET @borrower = (SELECT id FROM ms_users WHERE username = 'user');
SET @reviewer = (SELECT id FROM ms_users WHERE username = 'admin');
SET @today = CURRENT_DATE;

-- Setiap peminjaman yang disetujui punya satu salinan nama aset dan kategori.
INSERT INTO tr_asset_loan_histories (id, asset_name, category_name)
VALUES
    (1, 'Lenovo ThinkPad E14', 'Laptop'),
    (2, 'Lenovo ThinkPad E14', 'Laptop'),
    (3, 'Samsung Galaxy A55', 'Handphone'),
    (4, 'Lenovo ThinkPad E14', 'Laptop'),
    (5, 'Lenovo ThinkPad E14', 'Laptop'),
    (6, 'Samsung Galaxy Tab A9', 'Tablet'),
    (7, 'Lenovo ThinkPad E14', 'Laptop'),
    (8, 'Lenovo ThinkPad E14', 'Laptop'),
    (9, 'Apple iPhone 15', 'Handphone'),
    (10, 'Lenovo ThinkPad E14', 'Laptop'),
    (11, 'Lenovo ThinkPad E14', 'Laptop'),
    (12, 'Xiaomi Redmi Note 13', 'Handphone'),
    (13, 'Lenovo ThinkPad E14', 'Laptop'),
    (14, 'ASUS ExpertBook B1', 'Laptop'),
    (15, 'Apple iPad Air', 'Tablet'),
    (16, 'HP ProBook 440', 'Laptop'),
    (17, 'Realme 12 Pro', 'Handphone'),
    (18, 'Lenovo ThinkPad E14', 'Laptop'),
    (19, 'Apple iPhone 13', 'Handphone'),
    (20, 'Xiaomi Pad 6', 'Tablet'),
    (21, 'Canon EOS R50', 'Kamera'),
    (22, 'Clean Code', 'Buku'),
    (23, 'Samsung Galaxy A35', 'Handphone'),
    (24, 'Lenovo ThinkPad E14', 'Laptop'),
    (25, 'ASUS ProArt PA278QV', 'Monitor'),
    (26, 'Apple iPhone 15', 'Handphone');

INSERT INTO tr_asset_loans (
    history_id, asset_code, start_date, end_date, borrower_purpose, status,
    borrower_id, reviewer_id, requested_at, reviewed_at, returned_at
)
VALUES
    (1, 'LT-001', @today - INTERVAL 84 DAY, start_date + INTERVAL 3 DAY, 'Pelatihan laporan penjualan', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 3 DAY, '16:00:00')),
    (2, 'LT-001', @today - INTERVAL 77 DAY, start_date + INTERVAL 2 DAY, 'Presentasi anggaran divisi', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 1 DAY, '16:00:00')),
    (3, 'HP-001', @today - INTERVAL 73 DAY, start_date + INTERVAL 1 DAY, 'Dokumentasi kegiatan cabang', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 1 DAY, '16:00:00')),
    (4, 'LT-001', @today - INTERVAL 69 DAY, start_date + INTERVAL 1 DAY, 'Rapat koordinasi cabang', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 1 DAY, '16:00:00')),
    (5, 'LT-001', @today - INTERVAL 62 DAY, start_date + INTERVAL 2 DAY, 'Rekap hasil survei lapangan', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (6, 'TB-001', @today - INTERVAL 58 DAY, start_date + INTERVAL 2 DAY, 'Survei kepuasan pelanggan', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (7, 'LT-001', @today - INTERVAL 55 DAY, start_date + INTERVAL 3 DAY, 'Pelatihan karyawan baru', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 3 DAY, '16:00:00')),
    (8, 'LT-001', @today - INTERVAL 48 DAY, start_date + INTERVAL 2 DAY, 'Pembaruan data pemasok', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (9, 'HP-002', @today - INTERVAL 44 DAY, start_date + INTERVAL 2 DAY, 'Pengujian aplikasi absensi', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (10, 'LT-001', @today - INTERVAL 41 DAY, start_date + INTERVAL 1 DAY, 'Uji coba aplikasi gudang', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 1 DAY, '16:00:00')),
    (11, 'LT-001', @today - INTERVAL 34 DAY, start_date + INTERVAL 3 DAY, 'Penyusunan laporan persediaan', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (12, 'HP-003', @today - INTERVAL 30 DAY, start_date + INTERVAL 1 DAY, 'Dokumentasi produk baru', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 1 DAY, '16:00:00')),
    (13, 'LT-001', @today - INTERVAL 27 DAY, start_date + INTERVAL 2 DAY, 'Kunjungan ke kantor cabang', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (14, 'LT-002', @today - INTERVAL 23 DAY, start_date + INTERVAL 3 DAY, 'Simulasi proses pengadaan', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 3 DAY, '16:00:00')),
    (15, 'TB-002', @today - INTERVAL 19 DAY, start_date + INTERVAL 1 DAY, 'Registrasi peserta pelatihan', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 1 DAY, '16:00:00')),
    (16, 'LT-003', @today - INTERVAL 16 DAY, start_date + INTERVAL 2 DAY, 'Lokakarya analisis data', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (17, 'HP-009', @today - INTERVAL 15 DAY, start_date + INTERVAL 4 DAY, 'Pengambilan foto katalog', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 4 DAY, '16:00:00')),
    (18, 'LT-001', @today - INTERVAL 12 DAY, start_date + INTERVAL 2 DAY, 'Presentasi evaluasi proyek', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (19, 'HP-007', @today - INTERVAL 7 DAY, start_date + INTERVAL 3 DAY, 'Pengecekan jaringan cabang', 'APPROVED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     NULL),
    (20, 'TB-003', @today - INTERVAL 6 DAY, start_date + INTERVAL 2 DAY, 'Pemeriksaan stok gudang', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (21, 'KM-001', @today - INTERVAL 6 DAY, start_date + INTERVAL 2 DAY, 'Dokumentasi acara kantor', 'RETURNED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     TIMESTAMP(start_date + INTERVAL 2 DAY, '16:00:00')),
    (22, 'BK-001', @today - INTERVAL 3 DAY, start_date + INTERVAL 7 DAY, 'Belajar pengujian kode', 'APPROVED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     NULL),
    (23, 'HP-010', @today - INTERVAL 2 DAY, start_date + INTERVAL 2 DAY, 'Uji coba aplikasi kasir', 'APPROVED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     NULL),
    (24, 'LT-001', @today - INTERVAL 1 DAY, start_date + INTERVAL 4 DAY, 'Pendampingan audit inventaris', 'APPROVED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     NULL),
    (25, 'MN-004', @today - INTERVAL 1 DAY, start_date + INTERVAL 5 DAY, 'Persiapan ruang pelatihan', 'APPROVED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     NULL),
    (26, 'HP-002', @today, start_date + INTERVAL 3 DAY, 'Verifikasi aplikasi pemesanan', 'APPROVED',
     @borrower, @reviewer, TIMESTAMP(start_date - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(start_date - INTERVAL 1 DAY, '13:30:00'),
     NULL);

-- HP-002 (riwayat 26) sudah disetujui dan masih menunggu konfirmasi penerimaan.
UPDATE tr_asset_loans
SET received_at = TIMESTAMP(start_date, '09:00:00')
WHERE status IN ('APPROVED', 'RETURNED') AND history_id BETWEEN 1 AND 25;

-- Pengajuan menunggu dan ditolak belum memiliki riwayat peminjaman.
INSERT INTO tr_asset_loans (
    asset_code, start_date, end_date, borrower_purpose, status, borrower_id, requested_at
)
VALUES
    ('HP-003', @today + INTERVAL 1 DAY, @today + INTERVAL 3 DAY, 'Uji fitur pemindai barcode', 'PENDING', @borrower, NOW() - INTERVAL 2 HOUR),
    ('HP-008', @today + INTERVAL 2 DAY, @today + INTERVAL 4 DAY, 'Pengujian notifikasi Android', 'PENDING', @borrower, NOW() - INTERVAL 1 DAY),
    ('KB-003', @today + INTERVAL 1 DAY, @today + INTERVAL 5 DAY, 'Pelatihan staf baru', 'PENDING', @borrower, NOW() - INTERVAL 3 HOUR);

INSERT INTO tr_asset_loans (
    asset_code, start_date, end_date, borrower_purpose, status, borrower_id,
    requested_at, reviewer_id, reviewed_at, admin_note
)
VALUES
    ('HP-004', @today - INTERVAL 4 DAY, @today - INTERVAL 2 DAY, 'Demo aplikasi pelanggan', 'REJECTED', @borrower,
     @today - INTERVAL 6 DAY, @reviewer, @today - INTERVAL 5 DAY, 'Perangkat sedang dalam perawatan.');

COMMIT;
