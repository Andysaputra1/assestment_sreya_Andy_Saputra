package com.manajemenaset.admin;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
class AdminController {

    private final AdminRepository queries;
    private final LoanReviewService reviews;

    AdminController(AdminRepository queries, LoanReviewService reviews) {
        this.queries = queries;
        this.reviews = reviews;
    }

    record CategoryInput(@NotBlank @Size(max = 255) String categoryCode,
                         @NotBlank @Size(max = 255) String name) {}

    record AssetInput(@NotNull @Positive Long categoryId,
                      @NotBlank @Size(max = 255) String name,
                      @NotNull @Min(0) @Max(1) Integer status) {}

    record AssetStatus(@NotBlank @Size(max = 255) String assetCode,
                       @NotNull @Min(0) @Max(1) Integer status) {}

    record Message(String message) {}

    record LoanReturn(@Positive long loanId) {}

    @PatchMapping("/return-loan")
    ResponseEntity<Message> returnLoan(@Valid @RequestBody LoanReturn input) {
        if (queries.returnLoan(input.loanId())) return ResponseEntity.noContent().build();
        if (!queries.loanExists(input.loanId())) return notFound("Pengajuan");
        return conflict("Pengembalian hanya bisa dicatat setelah peminjam mengonfirmasi penerimaan aset.");
    }

    record LoanReview(@Positive long loanId, @NotNull LoanReviewService.Decision decision,
                      @Size(max = 5000) String adminNote) {}

    @PatchMapping("/review-loan")
    ResponseEntity<Message> reviewLoan(@Valid @RequestBody LoanReview input, @AuthenticationPrincipal Jwt token) {
        return switch (reviews.review(input.loanId(), input.decision(), input.adminNote(),
                Long.parseLong(token.getSubject()))) {
            case SAVED -> ResponseEntity.noContent().build();
            case NOT_FOUND -> notFound("Pengajuan");
            case ALREADY_REVIEWED -> conflict("Pengajuan ini sudah diproses. Muat ulang daftar pengajuan.");
            case INACTIVE -> conflict("Aset sedang nonaktif. Aktifkan aset sebelum menyetujui pengajuan.");
            case UNAVAILABLE -> conflict("Aset sudah dipinjam atau dijadwalkan pada periode tersebut.");
        };
    }

    @PostMapping("/add-category")
    ResponseEntity<Message> addCategory(@Valid @RequestBody CategoryInput category, @AuthenticationPrincipal Jwt token) {
        String code = category.categoryCode().strip();
        try {
            queries.addCategory(code, category.name().strip(), Long.parseLong(token.getSubject()));
        } catch (DuplicateKeyException conflict) {
            return conflict("Kode kategori sudah terpakai.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/detail-category")
    ResponseEntity<AdminRepository.Category> detailCategory(@RequestParam @Positive long categoryId) {
        return ResponseEntity.of(queries.detailCategory(categoryId));
    }

    @PutMapping("/update-category")
    ResponseEntity<Message> updateCategory(@RequestParam @Positive long categoryId,
            @Valid @RequestBody CategoryInput category, @AuthenticationPrincipal Jwt token) {
        String code = category.categoryCode().strip();
        try {
            if (!queries.updateCategory(categoryId, code, category.name().strip(), Long.parseLong(token.getSubject()))) {
                return notFound("Kategori");
            }
        } catch (DuplicateKeyException conflict) {
            return conflict("Kode kategori sudah terpakai.");
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/delete-category")
    ResponseEntity<Message> deleteCategory(@RequestParam @Positive long categoryId, @AuthenticationPrincipal Jwt token) {
        if (!queries.deleteCategory(categoryId, Long.parseLong(token.getSubject()))) {
            return queries.detailCategory(categoryId).isEmpty() ? notFound("Kategori")
                    : conflict("Pindahkan atau hapus semua aset dalam kategori ini terlebih dahulu.");
        }
        return ResponseEntity.noContent().build();
    }

    record GeneratedCode(String assetCode) {}

    @GetMapping("/generate-asset-code")
    ResponseEntity<GeneratedCode> generateAssetCode(@RequestParam @Positive long categoryId) {
        return ResponseEntity.of(queries.generateAssetCode(categoryId).map(GeneratedCode::new));
    }

    @ExceptionHandler(AdminRepository.AssetCodeTooLong.class)
    ResponseEntity<Message> assetCodeTooLong() {
        return conflict("Kode aset melebihi 255 karakter. Persingkat kode kategori terlebih dahulu.");
    }

    @PostMapping("/add-asset")
    ResponseEntity<?> addAsset(@Valid @RequestBody AssetInput asset, @AuthenticationPrincipal Jwt token) {
        try {
            var code = queries.addAsset(asset.categoryId(), asset.name().strip(), asset.status(),
                    Long.parseLong(token.getSubject()));
            if (code.isEmpty()) {
                return ResponseEntity.badRequest().body(new Message("Kategori tidak ditemukan."));
            }
            return ResponseEntity.status(HttpStatus.CREATED).body(new GeneratedCode(code.get()));
        } catch (DuplicateKeyException conflict) {
            return conflict("Kode aset baru saja terpakai. Silakan simpan kembali.");
        }
    }

    @GetMapping("/detail-asset")
    ResponseEntity<AdminRepository.Asset> detailAsset(@RequestParam @NotBlank @Size(max = 255) String assetCode) {
        return ResponseEntity.of(queries.detailAsset(assetCode.strip()));
    }

    @PutMapping("/update-asset")
    ResponseEntity<Message> updateAsset(@RequestParam @NotBlank @Size(max = 255) String assetCode,
            @Valid @RequestBody AssetInput asset, @AuthenticationPrincipal Jwt token) {
        String currentCode = assetCode.strip();
        if (!queries.updateAsset(currentCode, asset.categoryId(), asset.name().strip(),
                asset.status(), Long.parseLong(token.getSubject()))) {
            return assetUpdateFailure(currentCode, asset.categoryId());
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/delete-asset")
    ResponseEntity<Message> deleteAsset(@RequestParam @NotBlank @Size(max = 255) String assetCode,
            @AuthenticationPrincipal Jwt token) {
        String code = assetCode.strip();
        if (!queries.deleteAsset(code, Long.parseLong(token.getSubject()))) {
            return queries.detailAsset(code).isEmpty() ? notFound("Aset")
                    : conflict("Aset masih memiliki pengajuan menunggu atau peminjaman yang belum selesai.");
        }
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<Message> notFound(String item) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new Message(item + " tidak ditemukan."));
    }

    private ResponseEntity<Message> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new Message(message));
    }

    private ResponseEntity<Message> assetUpdateFailure(String code, Long categoryId) {
        if (queries.detailAsset(code).isEmpty()) return notFound("Aset");
        if (categoryId != null && queries.detailCategory(categoryId).isEmpty()) return notFound("Kategori");
        return conflict("Aset yang sedang dipinjam, dijadwalkan, atau diajukan tidak bisa dinonaktifkan.");
    }

    @PatchMapping("/update-asset-status")
    ResponseEntity<Message> updateAssetStatus(@Valid @RequestBody AssetStatus change, @AuthenticationPrincipal Jwt token) {
        String code = change.assetCode().strip();
        if (!queries.changeStatus(code, change.status(), Long.parseLong(token.getSubject()))) {
            return assetUpdateFailure(code, null);
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/list-category")
    AdminRepository.Page<AdminRepository.Category> listCategories(
            @Valid @ModelAttribute PageRequest page,
            @RequestParam(defaultValue = "name") @Pattern(regexp = "code|name|assetCount") String sort,
            @RequestParam(defaultValue = "asc") @Pattern(regexp = "asc|desc") String direction) {
        return queries.categories(page, sort, direction);
    }

    @GetMapping("/list-asset")
    AdminRepository.Page<AdminRepository.Asset> listAssets(
            @Valid @ModelAttribute PageRequest page,
            @RequestParam(required = false) @Positive Long categoryId,
            @RequestParam(required = false) @Min(0) @Max(1) Integer status,
            @RequestParam(required = false) @Pattern(regexp = "AVAILABLE|REQUESTED|AWAITING_RECEIPT|BORROWED") String availability,
            @RequestParam(defaultValue = "name") @Pattern(regexp = "code|name") String sort,
            @RequestParam(defaultValue = "asc") @Pattern(regexp = "asc|desc") String direction) {
        return queries.assets(page, categoryId, status, availability, sort, direction);
    }

    @GetMapping("/list-asset-history")
    AdminRepository.Page<AdminRepository.Loan> listAssetHistory(
            @Valid @ModelAttribute PageRequest page,
            @RequestParam @NotBlank @Size(max = 255) String assetCode) {
        return queries.assetHistory(page, assetCode.strip());
    }

    @GetMapping("/list-loan")
    AdminRepository.Page<AdminRepository.Loan> listLoans(
            @Valid @ModelAttribute PageRequest page, @Valid @ModelAttribute LoanFilter filter) {
        return queries.loans(page, filter);
    }

    @GetMapping("/list-loan-borrower")
    List<AdminRepository.Borrower> listLoanBorrowers() {
        return queries.loanBorrowers();
    }

    @GetMapping("/list-loan-category")
    List<AdminRepository.LoanCategory> listLoanCategories() {
        return queries.loanCategories();
    }
}
