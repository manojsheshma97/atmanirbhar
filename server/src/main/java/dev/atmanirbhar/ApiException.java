package dev.atmanirbhar;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** Carries a short code. The website turns the code into a Hindi or English message. */
public class ApiException extends ErrorResponseException {
    public ApiException(HttpStatus status, String code) {
        super(status);
        getBody().setProperty("code", code);
    }

    static ApiException badRequest(String code) {
        return new ApiException(HttpStatus.BAD_REQUEST, code);
    }

    static ApiException conflict(String code) {
        return new ApiException(HttpStatus.CONFLICT, code);
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "not_found");
    }
}
