package com.multiservice.shared.web;

import java.util.List;

import com.multiservice.shared.error.BusinessRuleViolation;
import com.multiservice.shared.error.ConflictException;
import com.multiservice.shared.error.NotFoundException;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ConflictException.class)
    ProblemDetail handleConflict(ConflictException ex){
        return problem(HttpStatus.CONFLICT, "Conflict", ex.code(), ex.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail handleNotFound(NotFoundException ex){
        return problem(HttpStatus.NOT_FOUND, "Not Found", ex.code(), ex.getMessage());
    }

    @ExceptionHandler(BusinessRuleViolation.class)
    ProblemDetail handleBusinessRule(BusinessRuleViolation ex){
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Business Rule Violation", ex.code(), ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex){
        logger.error("Unexpected error", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", "INTERNAL_ERROR", "Unexpected error occurred");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ){
        List<FieldViolation> errors = ex.getBindingResult().getFieldErrors().stream()
            .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
            .toList(); 
        
        ProblemDetail body = problem(
            status,
            "Invalid request",
            "VALIDATION_FAILED",
            "One or more fields are invalid."
        );
        body.setProperty("errors", errors);

        return handleExceptionInternal(ex, body, headers, status, request);
    }


    private static ProblemDetail problem(HttpStatusCode status, String title, String code, String detail){
        var pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        pd.setProperty("code", code);
        return pd;
    }

    record FieldViolation(String field, String message) {}
}
