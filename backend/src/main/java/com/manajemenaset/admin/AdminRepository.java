package com.manajemenaset.admin;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class AdminRepository {

    public record Page<T>(List<T> data, long total, int limit, int offset) {}

    public record Category(long id, String categoryCode, String name, long assetCount,
                           LocalDateTime createdAt, Long updatedBy, LocalDateTime updatedAt) {}

    public record Asset(String assetCode, String name, long categoryId, String categoryName,
                        int status, boolean borrowed, boolean requested, boolean scheduled, boolean awaitingReceipt,
                        LocalDateTime createdAt, Long updatedBy, LocalDateTime updatedAt) {}

    public record Loan(long id, String assetCode, String assetName, String categoryName,
                       String borrowerName, String borrowerUsername, LocalDate startDate, LocalDate endDate,
                       String borrowerPurpose, String status, LocalDateTime requestedAt,
                       String reviewerName, LocalDateTime reviewedAt, String adminNote, LocalDateTime receivedAt,
                       LocalDateTime returnedAt, LocalDateTime cancelledAt) {}

    private final JdbcClient jdbc;

    public AdminRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void addCategory(String code, String name, long adminId) {
        jdbc.sql("INSERT INTO ms_categories (category_code, name, updated_by) VALUES (?, ?, ?)")
                .param(code).param(name).param(adminId).update();
    }

    @Transactional
    public boolean updateCategory(long id, String code, String name, long adminId) {
        return jdbc.sql("""
                UPDATE ms_categories SET category_code = ?, name = ?, updated_by = ?
                WHERE id = ? AND deleted_at IS NULL
                """).param(code).param(name).param(adminId).param(id).update() == 1;
    }

    @Transactional
    public boolean deleteCategory(long id, long adminId) {
        return jdbc.sql("""
                UPDATE ms_categories SET deleted_at = CURRENT_TIMESTAMP, updated_by = ?
                WHERE id = ? AND deleted_at IS NULL
                  AND NOT EXISTS (SELECT 1 FROM ms_assets WHERE category_id = ? AND deleted_at IS NULL)
                """).param(adminId).param(id).param(id).update() == 1;
    }

    public Optional<String> generateAssetCode(long categoryId) {
        // Kode aset unik di seluruh tabel, termasuk aset yang sudah dihapus atau pindah kategori.
        return jdbc.sql("""
                SELECT c.category_code,
                       TRIM(LEADING '0' FROM SUBSTRING_INDEX(a.asset_code, '-', -1)) AS digits
                FROM ms_categories c
                LEFT JOIN ms_assets a
                  ON LEFT(a.asset_code, CHAR_LENGTH(c.category_code) + 1) = CONCAT(c.category_code, '-')
                 AND SUBSTRING(a.asset_code, CHAR_LENGTH(c.category_code) + 2) REGEXP '^[0-9]+$'
                WHERE c.id = :categoryId AND c.deleted_at IS NULL
                ORDER BY CHAR_LENGTH(digits) DESC, digits DESC
                LIMIT 1
                """).param("categoryId", categoryId)
                .query((rs, row) -> nextAssetCode(rs.getString("category_code"), rs.getString("digits")))
                .optional();
    }

    static class AssetCodeTooLong extends RuntimeException {}

    static String nextAssetCode(String categoryCode, String digits) {
        BigInteger last = digits == null || digits.isEmpty() ? BigInteger.ZERO : new BigInteger(digits);
        String code = String.format(Locale.ROOT, "%s-%03d", categoryCode, last.add(BigInteger.ONE));
        if (code.codePointCount(0, code.length()) > 255) throw new AssetCodeTooLong();
        return code;
    }

    @Transactional
    public Optional<String> addAsset(long categoryId, String name, int status, long adminId) {
        // Kunci kategori sebelum menentukan nomor agar dua admin tidak mengambil nomor yang sama.
        var category = jdbc.sql("""
                SELECT id FROM ms_categories
                WHERE id = ? AND deleted_at IS NULL
                FOR UPDATE
                """).param(categoryId).query(Long.class).optional();
        if (category.isEmpty()) return Optional.empty();

        String code = generateAssetCode(categoryId).orElseThrow();
        jdbc.sql("""
                INSERT INTO ms_assets (category_id, asset_code, name, status, updated_by)
                VALUES (?, ?, ?, ?, ?)
                """).param(categoryId).param(code).param(name).param(status).param(adminId).update();
        return Optional.of(code);
    }

    @Transactional
    public boolean updateAsset(String currentCode, long categoryId, String name, int status, long adminId) {
        return jdbc.sql("""
                UPDATE ms_assets a
                JOIN ms_categories c ON c.id = :categoryId AND c.deleted_at IS NULL
                SET a.category_id = c.id, a.name = :name,
                    a.status = :status, a.updated_by = :adminId
                WHERE a.asset_code = :currentCode AND a.deleted_at IS NULL
                  AND (:status = 1 OR a.status = 0 OR NOT EXISTS (
                      SELECT 1 FROM tr_asset_loans l
                      WHERE l.asset_code = a.asset_code
                        AND l.status IN ('PENDING', 'APPROVED')
                  ))
                """).param("categoryId", categoryId).param("name", name)
                .param("status", status).param("adminId", adminId).param("currentCode", currentCode)
                .update() == 1;
    }

    @Transactional
    public boolean deleteAsset(String code, long adminId) {
        return jdbc.sql("""
                UPDATE ms_assets SET deleted_at = CURRENT_TIMESTAMP, updated_by = ?
                WHERE asset_code = ? AND deleted_at IS NULL
                  AND NOT EXISTS (SELECT 1 FROM tr_asset_loans
                                  WHERE asset_code = ? AND status IN ('PENDING', 'APPROVED'))
                """).param(adminId).param(code).param(code).update() == 1;
    }

    @Transactional
    public boolean changeStatus(String code, int status, long adminId) {
        return jdbc.sql("""
                UPDATE ms_assets a
                SET a.status = :status, a.updated_by = :adminId
                WHERE a.asset_code = :code AND a.deleted_at IS NULL
                  AND (:status = 1 OR a.status = 0 OR NOT EXISTS (
                      SELECT 1 FROM tr_asset_loans l
                      WHERE l.asset_code = a.asset_code
                        AND l.status IN ('PENDING', 'APPROVED')
                  ))
                """).param("status", status).param("adminId", adminId).param("code", code).update() == 1;
    }

    public Optional<Category> detailCategory(long id) {
        return jdbc.sql("""
                SELECT c.id, c.category_code, c.name, c.created_at, c.updated_by, c.updated_at,
                       (
                           SELECT COUNT(*)
                           FROM ms_assets a
                           WHERE a.category_id = c.id AND a.deleted_at IS NULL
                       ) AS asset_count
                FROM ms_categories c
                WHERE c.deleted_at IS NULL
                  AND c.id = ?
                """).param(id).query(Category.class).optional();
    }

    public Page<Category> categories(PageRequest page, String sort, String direction) {
        String column = switch (sort) {
            case "code" -> "c.category_code";
            case "assetCount" -> "asset_count";
            default -> "c.name";
        };
        String order = "desc".equals(direction) ? "DESC" : "ASC";

        String sql = """
                SELECT c.id, c.category_code, c.name, c.created_at, c.updated_by, c.updated_at,
                       (
                           SELECT COUNT(*)
                           FROM ms_assets a
                           WHERE a.category_id = c.id AND a.deleted_at IS NULL
                       ) AS asset_count
                FROM ms_categories c
                WHERE c.deleted_at IS NULL
                  AND (:search = ''
                       OR LOCATE(:search, c.name) > 0
                       OR LOCATE(:search, c.category_code) > 0)
                ORDER BY %s %s, c.name, c.id
                """.formatted(column, order);

        return fetchPage(page, Category.class, sql, Map.of("search", page.search()));
    }

    public Optional<Asset> detailAsset(String code) {
        return jdbc.sql("""
                SELECT a.asset_code, a.name, a.category_id, c.name AS category_name, a.status,
                       a.created_at, a.updated_by, a.updated_at,
                       EXISTS (
                           SELECT 1 FROM tr_asset_loans l
                           WHERE l.asset_code = a.asset_code
                             AND l.status = 'APPROVED'
                             AND l.start_date <= CURRENT_DATE
                             AND l.received_at IS NOT NULL AND l.returned_at IS NULL
                       ) AS borrowed,
                       EXISTS (
                           SELECT 1 FROM tr_asset_loans l
                           WHERE l.asset_code = a.asset_code AND l.status = 'APPROVED'
                             AND l.start_date <= CURRENT_DATE AND l.received_at IS NULL
                       ) AS awaiting_receipt,
                       EXISTS (
                           SELECT 1 FROM tr_asset_loans l
                           WHERE l.asset_code = a.asset_code AND l.status = 'PENDING'
                       ) AS requested,
                       EXISTS (
                           SELECT 1 FROM tr_asset_loans l
                           WHERE l.asset_code = a.asset_code AND l.status = 'APPROVED'
                             AND l.start_date > CURRENT_DATE
                       ) AS scheduled
                FROM ms_assets a
                JOIN ms_categories c ON c.id = a.category_id
                WHERE a.deleted_at IS NULL
                  AND a.asset_code = ?
                """).param(code).query(Asset.class).optional();
    }

    public Page<Asset> assets(PageRequest page, Long categoryId, Integer status, String availability,
                              String sort, String direction) {
        String column = "code".equals(sort) ? "asset_code" : "name";
        String order = "desc".equals(direction) ? "DESC" : "ASC";

        String sql = """
                WITH inventory AS (
                    SELECT a.asset_code, a.name, a.category_id, c.name AS category_name, a.status,
                           a.created_at, a.updated_by, a.updated_at,
                           EXISTS (
                               SELECT 1 FROM tr_asset_loans l
                               WHERE l.asset_code = a.asset_code
                                 AND l.status = 'APPROVED'
                                 AND l.start_date <= CURRENT_DATE
                                 AND l.received_at IS NOT NULL AND l.returned_at IS NULL
                           ) AS borrowed,
                           EXISTS (
                               SELECT 1 FROM tr_asset_loans l
                               WHERE l.asset_code = a.asset_code AND l.status = 'APPROVED'
                                 AND l.start_date <= CURRENT_DATE AND l.received_at IS NULL
                           ) AS awaiting_receipt,
                           EXISTS (
                               SELECT 1 FROM tr_asset_loans l
                               WHERE l.asset_code = a.asset_code AND l.status = 'PENDING'
                           ) AS requested,
                           EXISTS (
                               SELECT 1 FROM tr_asset_loans l
                               WHERE l.asset_code = a.asset_code AND l.status = 'APPROVED'
                                 AND l.start_date > CURRENT_DATE
                           ) AS scheduled
                    FROM ms_assets a
                    JOIN ms_categories c ON c.id = a.category_id
                    WHERE a.deleted_at IS NULL
                      AND (:categoryId IS NULL OR a.category_id = :categoryId)
                      AND (:status IS NULL OR a.status = :status)
                      AND (:search = ''
                           OR LOCATE(:search, a.name) > 0
                           OR LOCATE(:search, a.asset_code) > 0
                           OR LOCATE(:search, c.name) > 0
                           OR LOCATE(:search, c.category_code) > 0)
                )
                SELECT *
                FROM inventory
                WHERE :availability IS NULL
                   OR :availability = CASE
                       WHEN borrowed THEN 'BORROWED'
                       WHEN awaiting_receipt THEN 'AWAITING_RECEIPT'
                       WHEN requested THEN 'REQUESTED'
                       ELSE 'AVAILABLE'
                   END
                ORDER BY %s %s, asset_code
                """.formatted(column, order);

        var params = new HashMap<String, Object>();
        params.put("categoryId", categoryId);
        params.put("status", status);
        params.put("availability", availability);
        params.put("search", page.search());
        return fetchPage(page, Asset.class, sql, params);
    }

    record ReviewTarget(String status, String assetCode, String assetName, String categoryName,
                        boolean enabled, LocalDate startDate, LocalDate endDate) {}

    // Lock the asset as well as the request so concurrent approvals cannot double-book it.
    Optional<ReviewTarget> lockForReview(long loanId) {
        return jdbc.sql("""
                SELECT l.status, a.asset_code, a.name AS asset_name, c.name AS category_name,
                       a.status AS enabled, l.start_date, l.end_date
                FROM tr_asset_loans l
                JOIN ms_assets a ON a.asset_code = l.asset_code
                JOIN ms_categories c ON c.id = a.category_id
                WHERE l.id = ? AND a.deleted_at IS NULL AND c.deleted_at IS NULL
                FOR UPDATE
                """).param(loanId).query(ReviewTarget.class).optional();
    }

    boolean hasScheduleConflict(ReviewTarget loan) {
        return jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM tr_asset_loans
                    WHERE asset_code = ? AND status = 'APPROVED' AND returned_at IS NULL
                      AND start_date <= ? AND (end_date >= ? OR end_date < CURRENT_DATE)
                )
                """).param(loan.assetCode()).param(loan.endDate()).param(loan.startDate())
                .query(Boolean.class).single();
    }

    @Transactional
    long saveLoanHistory(ReviewTarget loan) {
        var key = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO tr_asset_loan_histories (asset_name, category_name) VALUES (?, ?)")
                .param(loan.assetName()).param(loan.categoryName()).update(key);
        return key.getKey().longValue();
    }

    @Transactional
    void saveReview(long id, LoanReviewService.Decision decision, long reviewerId, String note, Long historyId) {
        int changed = jdbc.sql("""
                UPDATE tr_asset_loans
                SET status = ?, reviewer_id = ?, reviewed_at = CURRENT_TIMESTAMP, admin_note = ?, history_id = ?
                WHERE id = ? AND status = 'PENDING'
                """).param(decision.name()).param(reviewerId).param(note).param(historyId).param(id).update();
        if (changed != 1) throw new IllegalStateException("Loan review was not saved");
    }

    public record LoanCategory(long id, String categoryCode, String name) {}

    @Transactional
    public boolean returnLoan(long loanId) {
        return jdbc.sql("""
                UPDATE tr_asset_loans
                SET status = 'RETURNED', returned_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status = 'APPROVED' AND start_date <= CURRENT_DATE
                  AND received_at IS NOT NULL AND returned_at IS NULL
                """).param(loanId).update() == 1;
    }

    public boolean loanExists(long loanId) {
        return jdbc.sql("SELECT EXISTS(SELECT 1 FROM tr_asset_loans WHERE id = ?)")
                .param(loanId).query(Boolean.class).single();
    }

    public List<LoanCategory> loanCategories() {
        return jdbc.sql("""
                SELECT DISTINCT c.id, c.category_code, COALESCE(h.category_name, c.name) AS name
                FROM tr_asset_loans l
                JOIN ms_assets a ON a.asset_code = l.asset_code
                JOIN ms_categories c ON c.id = a.category_id
                LEFT JOIN tr_asset_loan_histories h ON h.id = l.history_id
                ORDER BY name, c.category_code, c.id
                """).query(LoanCategory.class).list();
    }

    public record Borrower(long id, String fullName, String username) {}

    public List<Borrower> loanBorrowers() {
        return jdbc.sql("""
                SELECT b.id, b.full_name, b.username FROM ms_users b
                WHERE EXISTS (SELECT 1 FROM tr_asset_loans l WHERE l.borrower_id = b.id)
                ORDER BY b.full_name, b.username
                """).query(Borrower.class).list();
    }

    public Page<Loan> loans(PageRequest page, LoanFilter filter) {
        String column = switch (filter.sort()) {
            case "assetName" -> "asset_name";
            case "startDate" -> "l.start_date";
            case "endDate" -> "l.end_date";
            case null, default -> "l.requested_at";
        };
        String order = filter.sort() == null || "desc".equals(filter.direction()) ? "DESC" : "ASC";

        String sql = """
                SELECT l.id, l.asset_code,
                       COALESCE(h.asset_name, a.name) AS asset_name,
                       COALESCE(h.category_name, c.name) AS category_name,
                       b.full_name AS borrower_name, b.username AS borrower_username,
                       l.start_date, l.end_date, l.borrower_purpose, l.status, l.requested_at,
                       r.full_name AS reviewer_name, l.reviewed_at, l.admin_note, l.received_at, l.returned_at, l.cancelled_at
                FROM tr_asset_loans l
                JOIN ms_assets a ON a.asset_code = l.asset_code
                JOIN ms_categories c ON c.id = a.category_id
                LEFT JOIN tr_asset_loan_histories h ON h.id = l.history_id
                JOIN ms_users b ON b.id = l.borrower_id
                LEFT JOIN ms_users r ON r.id = l.reviewer_id
                WHERE (:assetCode IS NULL OR l.asset_code = :assetCode)
                  AND (:borrowerId IS NULL OR l.borrower_id = :borrowerId)
                  AND (:status IS NULL OR l.status = :status
                       OR (l.status = 'APPROVED' AND :status = CASE
                           WHEN l.received_at IS NOT NULL THEN 'BORROWED'
                           WHEN l.start_date > CURRENT_DATE THEN 'SCHEDULED'
                           ELSE 'AWAITING_RECEIPT'
                       END))
                  AND (:categoryId IS NULL OR a.category_id = :categoryId)
                  AND (:category IS NULL OR COALESCE(h.category_name, c.name) = :category)
                  AND (:search = ''
                       OR LOCATE(:search, b.full_name) > 0
                       OR LOCATE(:search, b.username) > 0
                       OR LOCATE(:search, COALESCE(h.asset_name, a.name)) > 0
                       OR LOCATE(:search, COALESCE(h.category_name, c.name)) > 0
                       OR LOCATE(:search, r.full_name) > 0
                       OR LOCATE(:search, r.username) > 0
                       OR LOCATE(:search, a.asset_code) > 0)
                ORDER BY %s %s, l.id DESC
                """.formatted(column, order);

        var params = new HashMap<String, Object>();
        params.put("assetCode", filter.assetCode() == null ? null : filter.assetCode().strip());
        params.put("borrowerId", filter.borrowerId());
        params.put("status", filter.status());
        params.put("categoryId", filter.categoryId());
        params.put("category", filter.category() == null || filter.category().isBlank() ? null : filter.category());
        params.put("search", page.search());
        return fetchPage(page, Loan.class, sql, params);
    }

    public Page<Loan> assetHistory(PageRequest page, String assetCode) {
        String sql = """
                SELECT l.id, l.asset_code,
                       COALESCE(h.asset_name, a.name) AS asset_name,
                       COALESCE(h.category_name, c.name) AS category_name,
                       b.full_name AS borrower_name, b.username AS borrower_username,
                       l.start_date, l.end_date, l.borrower_purpose, l.status, l.requested_at,
                       r.full_name AS reviewer_name, l.reviewed_at, l.admin_note, l.received_at, l.returned_at, l.cancelled_at
                FROM tr_asset_loans l
                JOIN ms_assets a ON a.asset_code = l.asset_code
                JOIN ms_categories c ON c.id = a.category_id
                LEFT JOIN tr_asset_loan_histories h ON h.id = l.history_id
                JOIN ms_users b ON b.id = l.borrower_id
                LEFT JOIN ms_users r ON r.id = l.reviewer_id
                WHERE l.asset_code = :assetCode
                  AND (l.status = 'RETURNED'
                       OR (l.status = 'APPROVED' AND l.start_date <= CURRENT_DATE AND l.returned_at IS NULL))
                  AND (:search = ''
                       OR LOCATE(:search, b.full_name) > 0
                       OR LOCATE(:search, b.username) > 0
                       OR LOCATE(:search, COALESCE(h.asset_name, a.name)) > 0
                       OR LOCATE(:search, COALESCE(h.category_name, c.name)) > 0
                       OR LOCATE(:search, r.full_name) > 0
                       OR LOCATE(:search, r.username) > 0
                       OR LOCATE(:search, a.asset_code) > 0)
                ORDER BY l.start_date DESC, l.id DESC
                """;

        return fetchPage(page, Loan.class, sql, Map.of("assetCode", assetCode.strip(), "search", page.search()));
    }

    private <T> Page<T> fetchPage(PageRequest page, Class<T> type, String sql, Map<String, Object> params) {
        long total = jdbc.sql("SELECT COUNT(*) FROM (" + sql + ") AS results")
                .params(params).query(Long.class).single();
        if (page.offset() >= total) {
            return new Page<>(List.of(), total, page.limit(), page.offset());
        }

        List<T> data = jdbc.sql(sql + " LIMIT :limit OFFSET :offset")
                .params(params)
                .param("limit", page.limit())
                .param("offset", page.offset())
                .query(type).list();
        return new Page<>(data, total, page.limit(), page.offset());
    }
}
