package io.github.fjgtalampas.dasurvia.web;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * An answer that says what went wrong (RFC 9457). The code never changes, so the page can rely on it. Never put a value
 * from the request in the detail.
 */
public class ApiProblem extends ErrorResponseException {

    private static final long serialVersionUID = 1L;

    /** A part of the request to correct. */
    public record FieldError(String field, String reason) {}

    public ApiProblem(HttpStatus status, String code, String detail, FieldError... errors) {
        super(status, body(status, code, detail, List.of(errors)), null);
    }

    public static ApiProblem notFound(FieldError... errors) {
        return new ApiProblem(HttpStatus.NOT_FOUND, "not_found", "This doesn't exist, or you can't use it.", errors);
    }

    public static ApiProblem invalid(FieldError... errors) {
        return new ApiProblem(
                HttpStatus.BAD_REQUEST, "validation_failed", "Some details are missing or not allowed.", errors);
    }

    static ProblemDetail body(HttpStatus status, String code, String detail, List<FieldError> errors) {
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("code", code);
        if (!errors.isEmpty()) {
            body.setProperty("errors", errors);
        }
        return body;
    }
}
