package io.github.fjgtalampas.dasurvia.web;

import io.github.fjgtalampas.dasurvia.web.ApiProblem.FieldError;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.DatabindException;

/** Gives every error a code, including the ones Spring raises itself. Spring's own texts can repeat what was sent. */
@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception failure, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (failure instanceof ApiProblem) {
            return super.handleExceptionInternal(failure, body, headers, status, request);
        }
        if (status.is5xxServerError()) {
            return unexpected(failure);
        }
        var problem = status.value() == 404 ? ApiProblem.notFound() : ApiProblem.invalid(partsToCorrect(failure));
        problem.getBody().setStatus(status.value());
        return super.handleExceptionInternal(failure, problem.getBody(), headers, status, request);
    }

    @ExceptionHandler
    ResponseEntity<Object> unexpected(Exception failure) {
        LOG.error("Unexpected error while answering a request", failure);
        var status = HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status)
                .body(ApiProblem.body(status, "internal_error", "Something went wrong on the server.", List.of()));
    }

    private static FieldError[] partsToCorrect(Exception failure) {
        var name =
                switch (failure) {
                    case MissingRequestHeaderException missing -> missing.getHeaderName();
                    case MissingServletRequestParameterException missing -> missing.getParameterName();
                    case TypeMismatchException mismatch -> mismatch.getPropertyName();
                    case HttpMessageNotReadableException unreadable -> fieldIn(unreadable);
                    default -> null;
                };
        return name == null ? new FieldError[0] : new FieldError[] {new FieldError(name, "missing_or_malformed")};
    }

    private static String fieldIn(HttpMessageNotReadableException unreadable) {
        if (unreadable.getCause() instanceof DatabindException failure && !failure.getPath().isEmpty()) {
            return failure.getPath().getFirst().getPropertyName();
        }
        return null;
    }
}
