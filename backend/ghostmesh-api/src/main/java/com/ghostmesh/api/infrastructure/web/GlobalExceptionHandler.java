package com.ghostmesh.api.infrastructure.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;

import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(WebExchangeBindException ex, ServerWebExchange exchange) {
        String details = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return buildError(HttpStatus.BAD_REQUEST, "Validation failed", details, exchange);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleStatus(ResponseStatusException ex, ServerWebExchange exchange) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        return buildError(status != null ? status : HttpStatus.BAD_REQUEST, ex.getReason(), ex.getMessage(), exchange);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArg(IllegalArgumentException ex, ServerWebExchange exchange) {
        return buildError(HttpStatus.BAD_REQUEST, ex.getMessage(), ex.getMessage(), exchange);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex, ServerWebExchange exchange) {
        log.error("Unhandled API exception on {}", exchange.getRequest().getPath(), ex);
        return buildError(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", "An unexpected error occurred", exchange);
    }

    private ResponseEntity<Map<String, Object>> buildError(
            HttpStatus status,
            String error,
            String message,
            ServerWebExchange exchange
    ) {
        Object cid = exchange.getAttribute(CorrelationIdWebFilter.CORRELATION_ATTR);
        return ResponseEntity.status(status).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", status.value(),
                "error", error != null ? error : status.getReasonPhrase(),
                "message", message != null ? message : "",
                "path", exchange.getRequest().getPath().value(),
                "correlationId", cid != null ? cid.toString() : ""
        ));
    }
}
