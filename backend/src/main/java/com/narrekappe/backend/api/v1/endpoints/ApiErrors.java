package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.schemas.PlatformSchemas.Problem;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(PlatformException.class)
    ResponseEntity<Problem> platform(PlatformException error) {
        HttpStatus status = switch (error.code()) {
            case INVALID_INPUT -> HttpStatus.BAD_REQUEST;
            case SESSION_REQUIRED, INVALID_CREDENTIALS -> HttpStatus.UNAUTHORIZED;
            case TOO_MANY_REQUESTS -> HttpStatus.TOO_MANY_REQUESTS;
            case MODE_REQUIRED -> HttpStatus.FORBIDDEN;
            case NOT_FOUND, LAB_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case ORCHESTRATOR_NOT_CONFIGURED, ORCHESTRATOR_UNREACHABLE, ORCHESTRATOR_CONNECTION_FAILED -> HttpStatus.SERVICE_UNAVAILABLE;
            case ORCHESTRATOR_TIMEOUT -> HttpStatus.GATEWAY_TIMEOUT;
            case ORCHESTRATOR_REJECTED, ORCHESTRATOR_INVALID_RESPONSE -> HttpStatus.BAD_GATEWAY;
        };
        return ResponseEntity.status(status).body(new Problem(error.code().name(), error.getMessage(), Map.of()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Problem> invalid(MethodArgumentNotValidException error) {
        Map<String, String> fields = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors().forEach(field -> fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return ResponseEntity.badRequest().body(new Problem("INVALID_INPUT", "Check the highlighted request fields.", fields));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    ResponseEntity<Problem> malformed(Exception error) {
        return ResponseEntity.badRequest().body(new Problem("INVALID_REQUEST", "The request contains a missing or invalid value.", Map.of()));
    }
}

