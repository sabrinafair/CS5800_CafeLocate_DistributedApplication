package edu.cpp.cafelocate.application.web;

import edu.cpp.cafelocate.application.domain.exception.*;
import edu.cpp.cafelocate.application.web.dto.ErrorResponse;
import edu.cpp.cafelocate.application.web.dto.AccountValidationError;
import org.springframework.web.context.request.ServletWebRequest;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Central translation of application search and account failures into stable JSON responses. */
@RestControllerAdvice
public class ApplicationExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApplicationExceptionHandler.class);

    @ExceptionHandler(InvalidSearchCriteriaException.class)
    public ResponseEntity<ErrorResponse> invalid(InvalidSearchCriteriaException ex) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_SEARCH_CRITERIA", ex.getMessage());
    }

    @ExceptionHandler(UpstreamUnavailableException.class)
    public ResponseEntity<ErrorResponse> upstream(UpstreamUnavailableException ex) {
        return error(HttpStatus.BAD_GATEWAY, "UPSTREAM_UNAVAILABLE", "Cafe provider is unavailable or timed out.");
    }

    @ExceptionHandler(BrokerUnavailableException.class)
    public ResponseEntity<ErrorResponse> broker(BrokerUnavailableException ex) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "BROKER_UNAVAILABLE", "Kafka publication could not be confirmed.");
    }

    @ExceptionHandler(InvalidAccountInputException.class)
    public ResponseEntity<AccountValidationError> invalidAccount(InvalidAccountInputException ex) {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(
                new AccountValidationError("INVALID_ACCOUNT_INPUT", ex.getMessage(), ex.getFieldErrors()));
    }

    @ExceptionHandler(AccountAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> duplicateEmail(AccountAlreadyExistsException ex) {
        return error(HttpStatus.CONFLICT, "ACCOUNT_ALREADY_EXISTS", ex.getMessage());
    }

    @ExceptionHandler(UsernameAlreadyExistsException.class)
    public ResponseEntity<AccountValidationError> duplicateUsername(UsernameAlreadyExistsException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).cacheControl(CacheControl.noStore()).body(
                new AccountValidationError("USERNAME_ALREADY_EXISTS", ex.getMessage(), Map.of("username", ex.getMessage())));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorResponse> invalidCredentials(InvalidCredentialsException ex) {
        return error(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> unexpected(Exception ex) {
        LOG.error("Unexpected application REST failure", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected server error occurred.");
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                              HttpStatusCode status, WebRequest request) {
        boolean badRequest = status.value() == 400;
        boolean account = request instanceof ServletWebRequest servlet &&
                servlet.getRequest().getRequestURI().startsWith(servlet.getRequest().getContextPath() + "/api/accounts");
        return super.handleExceptionInternal(ex, new ErrorResponse(
                badRequest ? (account ? "INVALID_ACCOUNT_INPUT" : "INVALID_SEARCH_CRITERIA") : "HTTP_ERROR",
                badRequest ? (account ? "Malformed or invalid account request." : "Malformed or invalid search request.") : "HTTP request could not be processed."),
                headers, status, request);
    }

    private ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new ErrorResponse(code, message));
    }
}
