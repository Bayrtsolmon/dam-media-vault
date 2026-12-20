package com.architecture.capstone.infrastructure.presentation.rest;

import com.architecture.capstone.application.AssetNotFoundException;
import com.architecture.capstone.domain.model.DomainRuleViolation;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Every error becomes an RFC 9457 ProblemDetail with a stable type URI. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String TYPE = "https://dam.example/problems/";

    @ExceptionHandler(AssetNotFoundException.class)
    public ProblemDetail notFound(AssetNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "asset-not-found", "Asset not found", e.getMessage());
    }

    @ExceptionHandler(DomainRuleViolation.class)
    public ProblemDetail conflict(DomainRuleViolation e) {
        return problem(HttpStatus.CONFLICT, "business-rule", "Business rule violated", e.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class,
            MissingRequestHeaderException.class})
    public ProblemDetail badRequest(Exception e) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", "Invalid request", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException e) {
        ProblemDetail pd = problem(HttpStatus.BAD_REQUEST, "validation", "Validation failed",
                "One or more fields are invalid");
        pd.setProperty("errors", e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage()).toList());
        return pd;
    }

    @ExceptionHandler(RequestNotPermitted.class)
    public ProblemDetail rateLimited(RequestNotPermitted e) {
        return problem(HttpStatus.TOO_MANY_REQUESTS, "rate-limited", "Too many uploads",
                "Upload rate limit exceeded, retry shortly");
    }

    private static ProblemDetail problem(HttpStatus status, String slug, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setType(URI.create(TYPE + slug));
        pd.setTitle(title);
        return pd;
    }
}
