-- Data awal untuk tabel kosong. ID kategori dipakai langsung oleh aset di bawah.
START TRANSACTION;

INSERT INTO ms_categories (id, category_code, name)
VALUES
    (1, 'BK', 'Buku'),
    (2, 'HP', 'Handphone'),
    (3, 'KM', 'Kamera'),
    (4, 'KB', 'Keyboard'),
    (5, 'LT', 'Laptop'),
    (6, 'MN', 'Monitor'),
    (7, 'MS', 'Mouse'),
    (8, 'PR', 'Printer'),
    (9, 'PJ', 'Proyektor'),
    (10, 'SC', 'Scanner'),
    (11, 'TB', 'Tablet');

INSERT INTO ms_assets (asset_code, name, category_id, status)
VALUES
    ('BK-001', 'Clean Code', 1, 1),
    ('BK-002', 'The Pragmatic Programmer', 1, 1),
    ('BK-003', 'Effective Java', 1, 1),
    ('BK-004', 'Refactoring', 1, 0),
    ('BK-005', 'Design Patterns', 1, 1),

    ('HP-001', 'Samsung Galaxy A55', 2, 1),
    ('HP-002', 'Apple iPhone 15', 2, 1),
    ('HP-003', 'Xiaomi Redmi Note 13', 2, 1),
    ('HP-004', 'OPPO Reno12', 2, 1),
    ('HP-005', 'Vivo V30', 2, 1),
    ('HP-006', 'Samsung Galaxy S23', 2, 0),
    ('HP-007', 'Apple iPhone 13', 2, 1),
    ('HP-008', 'Google Pixel 8', 2, 1),
    ('HP-009', 'Realme 12 Pro', 2, 0),
    ('HP-010', 'Samsung Galaxy A35', 2, 1),

    ('KM-001', 'Canon EOS R50', 3, 1),
    ('KM-002', 'Sony Alpha A6400', 3, 1),
    ('KM-003', 'Fujifilm X-S20', 3, 1),
    ('KM-004', 'Nikon Z50', 3, 1),
    ('KM-005', 'Canon EOS R10', 3, 0),

    ('KB-001', 'Logitech K380', 4, 1),
    ('KB-002', 'Keychron K2', 4, 0),
    ('KB-003', 'Logitech MX Keys', 4, 1),
    ('KB-004', 'Dell KB216', 4, 1),
    ('KB-005', 'Microsoft Designer Compact', 4, 1),

    ('LT-001', 'Lenovo ThinkPad E14', 5, 1),
    ('LT-002', 'ASUS ExpertBook B1', 5, 1),
    ('LT-003', 'HP ProBook 440', 5, 1),

    ('MN-001', 'Dell P2422H', 6, 1),
    ('MN-002', 'LG 24MP400', 6, 1),
    ('MN-003', 'Samsung Odyssey G5', 6, 0),
    ('MN-004', 'ASUS ProArt PA278QV', 6, 1),
    ('MN-005', 'BenQ GW2480', 6, 1),

    ('TB-001', 'Samsung Galaxy Tab A9', 11, 1),
    ('TB-002', 'Apple iPad Air', 11, 1),
    ('TB-003', 'Xiaomi Pad 6', 11, 1);

COMMIT;
