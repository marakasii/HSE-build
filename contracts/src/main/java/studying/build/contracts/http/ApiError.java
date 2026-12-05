package studying.build.contracts.http;

import java.util.UUID;

public record ApiError(String code, String message, String service, UUID submissionId) {}
