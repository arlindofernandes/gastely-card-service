package com.gastely.cardservice.api.exception;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.gastely.cardservice.card.domain.InvalidCardStatusTransitionException;
import com.gastely.cardservice.card.service.CardNotFoundException;
import com.gastely.cardservice.card.service.DuplicateCardException;
import com.gastely.cardservice.security.InvalidJwtClaimsException;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CardNotFoundException.class)
    ResponseEntity<ProblemDetail> handleCardNotFound(HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "card-not-found", "Card not found", "The requested card was not found", request);
    }

    @ExceptionHandler(DuplicateCardException.class)
    ResponseEntity<ProblemDetail> handleDuplicateCard(HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "duplicate-card", "Duplicate card", "A matching active card already exists", request);
    }

    @ExceptionHandler(InvalidCardStatusTransitionException.class)
    ResponseEntity<ProblemDetail> handleInvalidStatusTransition(HttpServletRequest request) {
        return problem(
                HttpStatus.CONFLICT,
                "invalid-card-status-transition",
                "Invalid card status transition",
                "The requested status transition is not allowed",
                request
        );
    }

    @ExceptionHandler(InvalidJwtClaimsException.class)
    ResponseEntity<ProblemDetail> handleInvalidJwtClaims(HttpServletRequest request) {
        return problem(HttpStatus.UNAUTHORIZED, "invalid-jwt-claims", "Unauthorized", "Invalid authentication claims", request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> fieldErrors.putIfAbsent(
                error.getField(),
                error.getDefaultMessage()
        ));

        ProblemDetail problemDetail = createProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation failed",
                "One or more fields are invalid",
                request
        );
        problemDetail.setProperty("fieldErrors", fieldErrors);

        return problemResponse(problemDetail);
    }

    @ExceptionHandler({ HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class })
    ResponseEntity<ProblemDetail> handleInvalidRequest(HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", "Invalid request", "The request format is invalid", request);
    }

    private ResponseEntity<ProblemDetail> problem(
            HttpStatus status,
            String code,
            String title,
            String detail,
            HttpServletRequest request
    ) {
        return problemResponse(createProblem(status, code, title, detail, request));
    }

    private ProblemDetail createProblem(
            HttpStatus status,
            String code,
            String title,
            String detail,
            HttpServletRequest request
    ) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
        problemDetail.setTitle(title);
        problemDetail.setType(URI.create("/problems/" + code));
        problemDetail.setInstance(URI.create(request.getRequestURI()));
        problemDetail.setProperty("code", code);
        return problemDetail;
    }

    private ResponseEntity<ProblemDetail> problemResponse(ProblemDetail problemDetail) {
        return ResponseEntity.status(problemDetail.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problemDetail);
    }
}
