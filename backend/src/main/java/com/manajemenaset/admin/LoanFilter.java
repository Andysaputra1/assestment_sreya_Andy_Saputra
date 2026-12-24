package com.manajemenaset.admin;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record LoanFilter(
        @Pattern(regexp = LoanFilter.STATUSES) String status,
        @Size(max = 255) String category,
        @Positive Long categoryId,
        @Size(max = 255) String assetCode,
        @Positive Long borrowerId,
        @Pattern(regexp = "assetName|startDate|endDate") String sort,
        @Pattern(regexp = "asc|desc") String direction) {
    public static final String STATUSES =
            "PENDING|APPROVED|SCHEDULED|AWAITING_RECEIPT|BORROWED|REJECTED|RETURNED|CANCELLED";
}
