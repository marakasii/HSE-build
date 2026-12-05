package studying.build.contracts.http;

import java.util.UUID;
import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final ApiError error;

    public ApiException(HttpStatus status, String code, String message, String service) {
        this(status, new ApiError(code, message, service, null), null);
    }

    private ApiException(HttpStatus status, ApiError error, Throwable cause) {
        super(error.message(), cause);
        this.status = status;
        this.error = error;
    }

    public ApiException forSubmission(UUID submissionId) {
        return new ApiException(status, new ApiError(error.code(), error.message(), error.service(), submissionId), this);
    }

    public HttpStatus status() {
        return status;
    }

    public ApiError error() {
        return error;
    }
}
