package com.manajemenaset.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    record ApiError(String message) {}

    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        String message = switch (status.value()) {
            case 400 -> "Data permintaan tidak valid";
            case 404 -> "Data tidak ditemukan";
            case 405 -> "Metode HTTP tidak diizinkan";
            case 409 -> "Data bertentangan dengan data yang sudah ada";
            case 415 -> "Format data tidak didukung";
            default -> status.is5xxServerError() ? "Terjadi kesalahan server" : "Permintaan tidak dapat diproses";
        };
        return new ResponseEntity<>(new ApiError(message), headers, status);
    }

    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    ApiError invalidCredentials() {
        return new ApiError("Username atau password salah");
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiError> unauthorized(AuthenticationException error) {
        String challenge = error instanceof InvalidBearerTokenException
                ? "Bearer error=\"invalid_token\"" : "Bearer";
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, challenge)
                .body(new ApiError("Token diperlukan atau tidak valid"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    ApiError forbidden() {
        return new ApiError("Anda tidak memiliki hak akses");
    }

    @ExceptionHandler(DuplicateKeyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    ApiError duplicateKey() {
        return new ApiError("Data sudah ada");
    }

    @ExceptionHandler(CannotGetJdbcConnectionException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    ApiError databaseUnavailable(CannotGetJdbcConnectionException error) {
        log.error("Gagal mendapatkan koneksi database", error);
        return new ApiError("Database sedang tidak tersedia");
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    ApiError unexpected(Exception error) {
        log.error("Terjadi kesalahan saat memproses permintaan", error);
        return new ApiError("Terjadi kesalahan server");
    }
}
