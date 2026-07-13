package com.dms.finance.exception;

import com.dms.finance.dto.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;

@RestControllerAdvice
@Slf4j
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

        @Override
        protected ResponseEntity<Object> handleMethodArgumentNotValid(
                        MethodArgumentNotValidException ex, HttpHeaders h, HttpStatusCode status, WebRequest r) {
                List<ApiResponse.FieldError> errors = ex.getBindingResult().getAllErrors().stream()
                                .map(e -> new ApiResponse.FieldError(
                                                e instanceof FieldError fe ? fe.getField() : e.getObjectName(),
                                                e.getDefaultMessage()))
                                .toList();
                return ResponseEntity.badRequest().body(ApiResponse.builder().success(false)
                                .error(new ApiResponse.ErrorDetail("VALIDATION_ERROR", "Validation failed", errors))
                                .build());
        }

        @ExceptionHandler(FinanceNotFoundException.class)
        public ResponseEntity<ApiResponse<Void>> notFound(FinanceNotFoundException ex) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(ApiResponse.error("NOT_FOUND", ex.getMessage()));
        }

        @ExceptionHandler(IllegalStateException.class)
        public ResponseEntity<ApiResponse<Void>> badState(IllegalStateException ex) {
                return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                                .body(ApiResponse.error("INVALID_STATE", ex.getMessage()));
        }

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ApiResponse<Void>> forbidden(AccessDeniedException ex) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                                .body(ApiResponse.error("FORBIDDEN", "Access denied"));
        }

        @ExceptionHandler(Exception.class)
        public ResponseEntity<ApiResponse<Void>> generic(Exception ex) {
                log.error("Unhandled: ", ex);
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                .body(ApiResponse.error("INTERNAL_ERROR", "Unexpected error"));
        }
}
