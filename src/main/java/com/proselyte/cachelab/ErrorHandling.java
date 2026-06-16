package com.proselyte.cachelab;

import java.time.Instant;
import java.util.Map;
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

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> validation() {
        return error(HttpStatus.BAD_REQUEST, "validation_failed");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, Object>> illegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("timestamp", Instant.now(), "error", ex.getMessage()));
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String code) {
        return ResponseEntity.status(status).body(Map.of("timestamp", Instant.now(), "error", code));
    }
}
