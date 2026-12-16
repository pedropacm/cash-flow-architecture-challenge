package com.cashflow.entries.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiProblems {
    private final ObjectMapper json;

    public ApiProblems(ObjectMapper json) {
        this.json = json;
    }

    public AuthenticationEntryPoint challenge(String scheme) {
        return (request, response, failure) -> {
            response.setHeader("WWW-Authenticate", scheme);
            write(response, HttpStatus.UNAUTHORIZED, "Authentication is required");
        };
    }

    public AccessDeniedHandler forbidden() {
        return (request, response, failure) -> write(response, HttpStatus.FORBIDDEN, "Insufficient permissions");
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> lockUnavailable() {
        return ResponseEntity.of(ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, "Financial day lock temporarily unavailable")).build();
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> invalidBody() {
        return ResponseEntity.of(ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Invalid request body")).build();
    }

    private void write(HttpServletResponse response, HttpStatus status, String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(response.getOutputStream(), ProblemDetail.forStatusAndDetail(status, detail));
    }
}
