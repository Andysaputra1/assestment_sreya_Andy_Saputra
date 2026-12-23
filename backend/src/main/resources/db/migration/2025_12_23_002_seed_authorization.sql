-- Akun demo lokal. Pertahankan ID akun agar riwayat peminjaman tetap terhubung.
INSERT INTO ms_users (username, password_hash, full_name, role)
VALUES
    ('admin', '$2a$10$Yc1giTE/MzkGTEB1yJfuBuyw3uqKEYBTIkGyfW9GfkVukUjq0YneC', 'Admin Demo', 'admin'),
    ('user', '$2a$10$RSWrsGrROfTZz4iteNzBdu0YEtXwEE.SFF2EDwv9ixPucemzes6sG', 'User Demo', 'user'),
    ('user2', '$2b$10$SIKUcQI7MLxJ6K8iKESXJOZx6.NAYINnfdDbb9JKuV9xlYPTv0GdC', 'User Demo 2', 'user')
AS seed
ON DUPLICATE KEY UPDATE password_hash = seed.password_hash;
