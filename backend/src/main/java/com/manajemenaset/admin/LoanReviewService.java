package com.manajemenaset.admin;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoanReviewService {
    public enum Decision { APPROVED, REJECTED }
    public enum Result { SAVED, NOT_FOUND, ALREADY_REVIEWED, INACTIVE, UNAVAILABLE }

    private final AdminRepository repository;

    public LoanReviewService(AdminRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Result review(long loanId, Decision decision, String note, long reviewerId) {
        var loan = repository.lockForReview(loanId).orElse(null);
        if (loan == null) return Result.NOT_FOUND;
        if (!loan.status().equals("PENDING")) return Result.ALREADY_REVIEWED;

        Long historyId = null;
        if (decision == Decision.APPROVED) {
            if (!loan.enabled()) return Result.INACTIVE;
            if (repository.hasScheduleConflict(loan)) return Result.UNAVAILABLE;
            historyId = repository.saveLoanHistory(loan);
        }
        String adminNote = note == null || note.isBlank() ? null : note.strip();
        repository.saveReview(loanId, decision, reviewerId, adminNote, historyId);
        return Result.SAVED;
    }
}
