package edu.cpp.cafelocate.discovery.web;

import edu.cpp.cafelocate.discovery.domain.exception.*;
import edu.cpp.cafelocate.discovery.web.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Central translation of discovery failures into stable JSON responses. */
@RestControllerAdvice
public class DiscoveryExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(DiscoveryExceptionHandler.class);

    @ExceptionHandler(SearchNotFoundException.class)
    public ResponseEntity<ErrorResponse> searchMissing(SearchNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "SEARCH_NOT_FOUND", "Search results are not available.");
    }

    @ExceptionHandler(CafeNotFoundException.class)
    public ResponseEntity<ErrorResponse> cafeMissing(CafeNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "CAFE_NOT_FOUND", "Cafe not found in cached search results.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> unexpected(Exception ex) {
        LOG.error("Unexpected discovery REST failure", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected server error occurred.");
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                              HttpStatusCode status, WebRequest request) {
        boolean badRequest = status.value() == 400;
        return super.handleExceptionInternal(ex, new ErrorResponse(
                badRequest ? "INVALID_SEARCH_CRITERIA" : "HTTP_ERROR",
                badRequest ? "Invalid search identifier or sorting option." : "HTTP request could not be processed."),
                headers, status, request);
    }

    private ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new ErrorResponse(code, message));
    }
}
