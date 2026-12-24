package com.manajemenaset.user;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import com.manajemenaset.admin.AdminRepository;
import com.manajemenaset.admin.LoanFilter;
import com.manajemenaset.admin.PageRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
class UserLoanController {
    private final UserLoanRepository loans;
    private final AdminRepository queries;

    UserLoanController(UserLoanRepository loans, AdminRepository queries) {
        this.loans = loans;
        this.queries = queries;
    }

    record RequestLoan(@NotBlank @Size(max = 255) String assetCode,
                       @NotNull LocalDate startDate, @NotNull LocalDate endDate,
                       @NotBlank @Size(max = 5000) String borrowerPurpose) {}
    record LoanAction(@Positive long loanId) {}
    record Message(String message) {}

    private static boolean validPeriod(LocalDate start, LocalDate end) {
        return start != null && end != null && !start.isBefore(LocalDate.now(ZoneId.of("Asia/Jakarta")))
                && !end.isBefore(start) && end.getYear() <= 9999;
    }

    private static ResponseEntity<Message> invalidPeriod() {
        return ResponseEntity.badRequest().body(new Message(
                "Isi kedua tanggal. Tanggal pinjam paling awal hari ini dan tanggal kembali minimal tanggal pinjam."));
    }

    record Period(@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        boolean valid() {
            return (startDate == null && endDate == null) || validPeriod(startDate, endDate);
        }
    }

    @GetMapping("/list-category")
    ResponseEntity<?> listCategories(@Valid @ModelAttribute PageRequest page, @ModelAttribute Period period,
            @AuthenticationPrincipal Jwt token,
            @RequestParam(defaultValue = "name") @Pattern(regexp = "name|code|assetCount") String sort,
            @RequestParam(defaultValue = "asc") @Pattern(regexp = "asc|desc") String direction) {
        if (!period.valid()) return invalidPeriod();
        return ResponseEntity.ok(loans.availableCategories(Long.parseLong(token.getSubject()),
                page, period.startDate(), period.endDate(), null, sort, direction));
    }

    @GetMapping("/detail-category")
    ResponseEntity<?> detailCategory(@RequestParam @Positive long categoryId, @ModelAttribute Period period,
            @AuthenticationPrincipal Jwt token) {
        if (!period.valid()) return invalidPeriod();
        var categories = loans.availableCategories(Long.parseLong(token.getSubject()), new PageRequest(1, 0, ""),
                period.startDate(), period.endDate(), categoryId, "name", "asc");
        return ResponseEntity.of(categories.data().stream().findFirst());
    }

    @GetMapping("/list-asset")
    ResponseEntity<?> listAssets(@Valid @ModelAttribute PageRequest page, @ModelAttribute Period period,
            @AuthenticationPrincipal Jwt token,
            @RequestParam(required = false) @Positive Long categoryId,
            @RequestParam(defaultValue = "name") @Pattern(regexp = "name|code") String sort,
            @RequestParam(defaultValue = "asc") @Pattern(regexp = "asc|desc") String direction) {
        if (!period.valid()) return invalidPeriod();
        return ResponseEntity.ok(loans.availableAssets(Long.parseLong(token.getSubject()),
                page, period.startDate(), period.endDate(), categoryId, sort, direction));
    }

    @GetMapping("/asset-schedule")
    List<UserLoanRepository.BlockedPeriod> assetSchedule(
            @RequestParam @NotBlank @Size(max = 255) String assetCode) {
        return loans.assetSchedule(assetCode.strip());
    }

    @GetMapping("/list-loan")
    AdminRepository.Page<AdminRepository.Loan> listLoans(@Valid @ModelAttribute PageRequest page,
            @RequestParam(required = false) @Pattern(regexp = LoanFilter.STATUSES) String status,
            @AuthenticationPrincipal Jwt token) {
        long borrowerId = Long.parseLong(token.getSubject());
        return queries.loans(page, new LoanFilter(status, null, null, null, borrowerId, null, null));
    }

    @PostMapping("/add-loan")
    ResponseEntity<Message> addLoan(@Valid @RequestBody RequestLoan input, @AuthenticationPrincipal Jwt token) {
        if (!validPeriod(input.startDate(), input.endDate())) return invalidPeriod();
        return switch (loans.requestLoan(Long.parseLong(token.getSubject()), input.assetCode().strip(),
                input.startDate(), input.endDate(), input.borrowerPurpose().strip())) {
            case SAVED -> ResponseEntity.status(HttpStatus.CREATED).build();
            case NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(new Message("Aset tidak ditemukan."));
            case UNAVAILABLE -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new Message("Aset tidak tersedia pada periode tersebut."));
        };
    }

    @PatchMapping("/cancel-loan")
    ResponseEntity<Message> cancelLoan(@Valid @RequestBody LoanAction input, @AuthenticationPrincipal Jwt token) {
        return switch (loans.cancelLoan(Long.parseLong(token.getSubject()), input.loanId())) {
            case SAVED -> ResponseEntity.noContent().build();
            case NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new Message("Pengajuan tidak ditemukan."));
            case UNAVAILABLE -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new Message("Pengajuan sudah diproses atau dibatalkan."));
        };
    }

    @PatchMapping("/receive-loan")
    ResponseEntity<Message> receiveLoan(@Valid @RequestBody LoanAction input, @AuthenticationPrincipal Jwt token) {
        return switch (loans.receiveLoan(Long.parseLong(token.getSubject()), input.loanId())) {
            case SAVED -> ResponseEntity.noContent().build();
            case NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new Message("Peminjaman tidak ditemukan."));
            case UNAVAILABLE -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new Message("Penerimaan sudah dicatat atau peminjaman belum dimulai."));
        };
    }
}
