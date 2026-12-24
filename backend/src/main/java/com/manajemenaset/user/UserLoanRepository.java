package com.manajemenaset.user;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;

import com.manajemenaset.admin.AdminRepository.Page;
import com.manajemenaset.admin.PageRequest;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class UserLoanRepository {
    public enum Result { SAVED, NOT_FOUND, UNAVAILABLE }

    private final JdbcClient jdbc;

    public UserLoanRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record AvailableCategory(long id, String categoryCode, String name, long assetCount) {}
    public record AvailableAsset(String assetCode, String name, String categoryName, boolean requested,
                                 Long loanId, LocalDate startDate, LocalDateTime receivedAt) {}

    @Transactional(readOnly = true)
    public Page<AvailableCategory> availableCategories(long borrowerId, PageRequest page, LocalDate start, LocalDate end,
                                                       Long categoryId, String sort, String direction) {
        String column = switch (sort) {
            case "code" -> "category_code";
            case "assetCount" -> "asset_count";
            default -> "category_name";
        };
        String sql = """
                SELECT category_id AS id, category_code, category_name AS name, COUNT(*) AS asset_count
                FROM available
                WHERE :search = '' OR LOCATE(:search, category_name) > 0 OR LOCATE(:search, category_code) > 0
                GROUP BY category_id, category_code, category_name
                ORDER BY %s %s, category_name, category_id
                """.formatted(column, "desc".equals(direction) ? "DESC" : "ASC");
        return availablePage(borrowerId, page, start, end, categoryId, sql, AvailableCategory.class);
    }

    @Transactional(readOnly = true)
    public Page<AvailableAsset> availableAssets(long borrowerId, PageRequest page, LocalDate start, LocalDate end,
                                                 Long categoryId, String sort, String direction) {
        String sql = """
                SELECT asset_code, name, category_name, requested, loan_id, start_date, received_at
                FROM available
                WHERE :search = '' OR LOCATE(:search, name) > 0 OR LOCATE(:search, asset_code) > 0
                      OR LOCATE(:search, category_name) > 0 OR LOCATE(:search, category_code) > 0
                ORDER BY %s %s, asset_code
                """.formatted("code".equals(sort) ? "asset_code" : "name",
                        "desc".equals(direction) ? "DESC" : "ASC");
        return availablePage(borrowerId, page, start, end, categoryId, sql, AvailableAsset.class);
    }

    // Both panels count the same units, including when a period is selected.
    private <T> Page<T> availablePage(long borrowerId, PageRequest page, LocalDate start, LocalDate end,
                                       Long categoryId, String selection, Class<T> type) {
        String sql = """
                WITH my_loans AS (
                    SELECT id, asset_code, status, start_date, received_at,
                           ROW_NUMBER() OVER (
                               PARTITION BY asset_code
                               ORDER BY CASE
                                   WHEN status = 'APPROVED' AND start_date <= CURRENT_DATE THEN 1
                                   WHEN status = 'PENDING' THEN 2
                                   ELSE 3
                               END, start_date, id
                           ) AS priority_no
                    FROM tr_asset_loans
                    WHERE borrower_id = :borrowerId AND status IN ('PENDING', 'APPROVED')
                      AND (:start IS NULL OR (start_date <= :end AND end_date >= :start)
                           OR (status = 'APPROVED' AND end_date < CURRENT_DATE))
                ), available AS (
                    SELECT a.asset_code, a.name, c.id AS category_id, c.category_code, c.name AS category_name,
                           COALESCE(m.status = 'PENDING', FALSE) AS requested,
                           CASE WHEN m.status = 'APPROVED' THEN m.id END AS loan_id,
                           m.start_date, m.received_at
                    FROM ms_assets a
                    JOIN ms_categories c ON c.id = a.category_id
                    LEFT JOIN my_loans m ON m.asset_code = a.asset_code AND m.priority_no = 1
                    WHERE a.status = 1 AND a.deleted_at IS NULL AND c.deleted_at IS NULL
                      AND (:categoryId IS NULL OR a.category_id = :categoryId)
                      AND (:start IS NULL OR NOT EXISTS (
                          SELECT 1 FROM tr_asset_loans l
                          WHERE l.asset_code = a.asset_code AND l.borrower_id <> :borrowerId
                            AND l.status IN ('PENDING', 'APPROVED') AND l.start_date <= :end
                            AND (l.end_date >= :start OR (l.status = 'APPROVED' AND l.end_date < CURRENT_DATE))
                      ))
                )
                """ + selection;
        var params = new HashMap<String, Object>();
        params.put("borrowerId", borrowerId);
        params.put("search", page.search());
        params.put("categoryId", categoryId);
        params.put("start", start);
        params.put("end", end);
        long total = jdbc.sql("SELECT COUNT(*) FROM (" + sql + ") AS results")
                .params(params).query(Long.class).single();
        var data = jdbc.sql(sql + " LIMIT :limit OFFSET :offset")
                .params(params).param("limit", page.limit()).param("offset", page.offset())
                .query(type).list();
        return new Page<>(data, total, page.limit(), page.offset());
    }

    public record BlockedPeriod(LocalDate startDate, LocalDate endDate, boolean overdue) {}

    public List<BlockedPeriod> assetSchedule(String code) {
        return jdbc.sql("""
                SELECT l.start_date, l.end_date, l.end_date < CURRENT_DATE AS overdue
                FROM tr_asset_loans l
                JOIN ms_assets a ON a.asset_code = l.asset_code
                JOIN ms_categories c ON c.id = a.category_id
                WHERE a.asset_code = ? AND a.status = 1 AND a.deleted_at IS NULL AND c.deleted_at IS NULL
                  AND (l.status = 'APPROVED' OR (l.status = 'PENDING' AND l.end_date >= CURRENT_DATE))
                ORDER BY l.start_date, l.end_date
                """).param(code).query(BlockedPeriod.class).list();
    }

    @Transactional
    public Result requestLoan(long borrowerId, String code, LocalDate start, LocalDate end, String purpose) {
        // Serialize requests with status changes and approvals for the same asset.
        var active = jdbc.sql("""
                SELECT a.status FROM ms_assets a
                JOIN ms_categories c ON c.id = a.category_id
                WHERE a.asset_code = ? AND a.deleted_at IS NULL AND c.deleted_at IS NULL
                FOR UPDATE
                """).param(code).query(Boolean.class).optional();
        if (active.isEmpty()) return Result.NOT_FOUND;
        if (!active.get()) return Result.UNAVAILABLE;

        boolean conflict = jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM tr_asset_loans
                    WHERE asset_code = ? AND status IN ('PENDING', 'APPROVED')
                      AND start_date <= ?
                      AND (end_date >= ? OR (status = 'APPROVED' AND end_date < CURRENT_DATE))
                )
                """).param(code).param(end).param(start).query(Boolean.class).single();
        if (conflict) return Result.UNAVAILABLE;

        jdbc.sql("""
                INSERT INTO tr_asset_loans (asset_code, start_date, end_date, borrower_purpose, borrower_id)
                SELECT asset_code, ?, ?, ?, ? FROM ms_assets WHERE asset_code = ?
                """).param(start).param(end).param(purpose).param(borrowerId).param(code).update();
        return Result.SAVED;
    }

    @Transactional
    public Result cancelLoan(long borrowerId, long loanId) {
        int changed = jdbc.sql("""
                UPDATE tr_asset_loans
                SET status = 'CANCELLED', cancelled_at = CURRENT_TIMESTAMP
                WHERE id = ? AND borrower_id = ? AND status = 'PENDING'
                """).param(loanId).param(borrowerId).update();
        return updateResult(changed, borrowerId, loanId);
    }

    @Transactional
    public Result receiveLoan(long borrowerId, long loanId) {
        int changed = jdbc.sql("""
                UPDATE tr_asset_loans
                SET received_at = CURRENT_TIMESTAMP
                WHERE id = ? AND borrower_id = ? AND status = 'APPROVED'
                  AND start_date <= CURRENT_DATE AND received_at IS NULL AND returned_at IS NULL
                """).param(loanId).param(borrowerId).update();
        return updateResult(changed, borrowerId, loanId);
    }

    private Result updateResult(int changed, long borrowerId, long loanId) {
        if (changed == 1) return Result.SAVED;

        boolean ownLoan = jdbc.sql("""
                SELECT EXISTS(SELECT 1 FROM tr_asset_loans WHERE id = ? AND borrower_id = ?)
                """).param(loanId).param(borrowerId).query(Boolean.class).single();
        return ownLoan ? Result.UNAVAILABLE : Result.NOT_FOUND;
    }
}
