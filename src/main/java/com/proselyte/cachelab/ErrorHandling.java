package com.proselyte.cachelab;

import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ErrorHandling {

    @ExceptionHandler(ProductNotFoundException.class)
    ResponseEntity<Map<String, Object>> productNotFound() {
        return error(HttpStatus.NOT_FOUND, "product_not_found");
    }

    @ExceptionHandler(AccountNotFoundException.class)
    ResponseEntity<Map<String, Object>> accountNotFound() {
        return error(HttpStatus.NOT_FOUND, "account_not_found");
    }

    @ExceptionHandler(AccessDeniedForDemoException.class)
    ResponseEntity<Map<String, Object>> accessDenied() {
        return error(HttpStatus.FORBIDDEN, "access_denied");
    }

    @ExceptionHandler(RedisUnavailableException.class)
    ResponseEntity<Map<String, Object>> redisUnavailable() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "redis_unavailable_fail_closed");
    }

    @ExceptionHandler(CacheEvictionFailedException.class)
    ResponseEntity<Map<String, Object>> cacheEvictionFailed() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "cache_eviction_failed");
    }

    @ExceptionHandler(CacheLoadRejectedException.class)
    ResponseEntity<Map<String, Object>> cacheLoadRejected() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", "1")
                .body(Map.of("timestamp", Instant.now(), "error", "cache_db_fallback_budget_exhausted"));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class})
    ResponseEntity<Map<String, Object>> validation() {
        return error(HttpStatus.BAD_REQUEST, "validation_failed");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, Object>> dataConflict() {
        return error(HttpStatus.CONFLICT, "data_conflict");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, Object>> illegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("timestamp", Instant.now(), "error", ex.getMessage()));
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String code) {
        return ResponseEntity.status(status).body(Map.of("timestamp", Instant.now(), "error", code));
    }
}
