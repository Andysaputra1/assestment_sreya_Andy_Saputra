CREATE TABLE ms_users (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    role ENUM('user', 'admin') NOT NULL DEFAULT 'user',

    PRIMARY KEY (id),
    UNIQUE KEY uk_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ms_categories (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    category_code VARCHAR(255) NOT NULL,
    name VARCHAR(255) NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_by BIGINT UNSIGNED,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME,

    PRIMARY KEY (id),
    -- Hanya kode kategori yang belum dihapus yang harus unik.
    UNIQUE KEY uk_categories_code (category_code, (IF(deleted_at IS NULL, 1, NULL))),
    CONSTRAINT fk_categories_updated_by FOREIGN KEY (updated_by) REFERENCES ms_users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ms_assets (
    asset_code VARCHAR(255) NOT NULL,
    name VARCHAR(255) NOT NULL,
    category_id BIGINT UNSIGNED NOT NULL,
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1 = enabled for loans, 0 = disabled',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_by BIGINT UNSIGNED,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME,

    PRIMARY KEY (asset_code),
    CONSTRAINT fk_assets_category FOREIGN KEY (category_id) REFERENCES ms_categories (id),
    CONSTRAINT fk_assets_updated_by FOREIGN KEY (updated_by) REFERENCES ms_users (id),
    CONSTRAINT chk_assets_status CHECK (status IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tr_asset_loan_histories (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    asset_name VARCHAR(255) NOT NULL,
    category_name VARCHAR(255) NOT NULL,

    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tr_asset_loans (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    asset_code VARCHAR(255) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    borrower_purpose TEXT NOT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED', 'RETURNED') NOT NULL DEFAULT 'PENDING',
    requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    borrower_id BIGINT UNSIGNED NOT NULL,
    reviewer_id BIGINT UNSIGNED,
    reviewed_at DATETIME,
    admin_note TEXT,
    received_at DATETIME,
    returned_at DATETIME,
    history_id BIGINT UNSIGNED,

    PRIMARY KEY (id),
    UNIQUE KEY uk_loans_history (history_id),
    KEY idx_loans_asset_schedule (asset_code, status, start_date, end_date),
    KEY idx_loans_borrower_requested (borrower_id, requested_at),
    CONSTRAINT fk_loans_asset_code FOREIGN KEY (asset_code) REFERENCES ms_assets (asset_code) ON UPDATE CASCADE,
    CONSTRAINT fk_loans_borrower FOREIGN KEY (borrower_id) REFERENCES ms_users (id),
    CONSTRAINT fk_loans_reviewer FOREIGN KEY (reviewer_id) REFERENCES ms_users (id),
    CONSTRAINT fk_loans_history FOREIGN KEY (history_id) REFERENCES tr_asset_loan_histories (id),
    CONSTRAINT chk_loans_dates CHECK (end_date >= start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
