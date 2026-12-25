package com.portfolio.rag.exception;

import com.portfolio.rag.config.CorrelationIdFilter;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Translates exceptions into RFC 7807 {@link ProblemDetail} responses. Internal details are logged with the
 * correlation id and never returned to the client.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** @param ex exception @return 404 */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Resource not found", ex.getMessage());
    }

    /** @param ex exception @return 404 */
    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNoResource(NoResourceFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Resource not found", "No endpoint " + ex.getResourcePath());
    }

    /** @param ex exception @return 400 */
    @ExceptionHandler(InvalidFileException.class)
    public ProblemDetail handleInvalidFile(InvalidFileException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid file", ex.getMessage());
    }

    /** @param ex exception @return 409 */
    @ExceptionHandler(DuplicateDocumentException.class)
    public ProblemDetail handleDuplicate(DuplicateDocumentException ex) {
        ProblemDetail pd = problem(HttpStatus.CONFLICT, "Duplicate document", ex.getMessage());
        pd.setProperty("existingDocumentId", ex.getExistingDocumentId());
        return pd;
    }

    /** @param ex exception @return 422 */
    @ExceptionHandler(DocumentProcessingException.class)
    public ProblemDetail handleProcessing(DocumentProcessingException ex) {
        log.warn("Document processing failed: {}", ex.getMessage(), ex.getCause());
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Document processing failed", ex.getMessage());
    }

    /** @param ex exception @return 503 */
    @ExceptionHandler(AiServiceException.class)
    public ProblemDetail handleAi(AiServiceException ex) {
        log.error("AI provider error: {}", ex.getMessage(), ex.getCause());
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "AI service unavailable", ex.getMessage());
    }

    /** @param ex exception @return 400 with field errors */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> errors.putIfAbsent(e.getField(), e.getDefaultMessage()));
        ProblemDetail pd = problem(HttpStatus.BAD_REQUEST, "Validation failed", "Request contains invalid fields");
        pd.setProperty("errors", errors);
        return pd;
    }

    /** @param ex exception @return 400 */
    @ExceptionHandler({ConstraintViolationException.class, HandlerMethodValidationException.class,
            HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MultipartException.class})
    public ProblemDetail handleBadRequest(Exception ex) {
        if (ex instanceof MaxUploadSizeExceededException) {
            return problem(HttpStatus.PAYLOAD_TOO_LARGE, "File too large", "The uploaded file exceeds the size limit");
        }
        return problem(HttpStatus.BAD_REQUEST, "Bad request", "Malformed or invalid request");
    }

    /** @param ex exception @return 405 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ProblemDetail handleMethod(HttpRequestMethodNotSupportedException ex) {
        return problem(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed", ex.getMessage());
    }

    /** @param ex exception @return 401 */
    @ExceptionHandler({BadCredentialsException.class, AuthenticationException.class})
    public ProblemDetail handleAuth(AuthenticationException ex) {
        return problem(HttpStatus.UNAUTHORIZED, "Authentication failed", "Invalid username or password");
    }

    /** @param ex exception @return 429 */
    @ExceptionHandler(LoginLockedException.class)
    public ProblemDetail handleLocked(LoginLockedException ex) {
        return problem(HttpStatus.TOO_MANY_REQUESTS, "Account temporarily locked", ex.getMessage());
    }

    /** @param ex exception @return 403 */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleDenied(AccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN, "Access denied", "You do not have permission to perform this action");
    }

    /** @param ex exception @return 500 without internal details */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error",
                "An unexpected error occurred. Reference: " + MDC.get(CorrelationIdFilter.MDC_KEY));
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        pd.setType(URI.create("about:blank"));
        pd.setProperty("timestamp", Instant.now());
        pd.setProperty("correlationId", MDC.get(CorrelationIdFilter.MDC_KEY));
        return pd;
    }
}
