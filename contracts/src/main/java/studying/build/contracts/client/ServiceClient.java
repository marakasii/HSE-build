package studying.build.contracts.client;

import java.io.EOFException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import studying.build.contracts.http.ApiError;
import studying.build.contracts.http.ApiException;

public class ServiceClient {
    private static final Logger log = LoggerFactory.getLogger(ServiceClient.class);
    private final String service;
    private final RestClient client;

    public ServiceClient(RestClient.Builder builder, String service, String url, Duration readTimeout) {
        this.service = service;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(readTimeout);
        this.client = builder.clone().baseUrl(url).requestFactory(factory).build();
    }

    public RestClient rest() {
        return client;
    }

    public <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException exception) {
            throw transportError(exception);
        } catch (RestClientResponseException exception) {
            HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
            if (status == HttpStatus.SERVICE_UNAVAILABLE || status == HttpStatus.GATEWAY_TIMEOUT
                    || status == HttpStatus.BAD_GATEWAY) {
                ApiError detail = readError(exception);
                if (detail != null) {
                    throw new ApiException(status, detail.code(), detail.message(), detail.service());
                }
            }
            if (status == HttpStatus.SERVICE_UNAVAILABLE) {
                throw unavailable();
            }
            if (status == HttpStatus.GATEWAY_TIMEOUT) {
                throw timeout();
            }
            log.warn("Unexpected HTTP status {} from {}", exception.getStatusCode(), service);
            throw badResponse();
        } catch (RestClientException exception) {
            Throwable cause = NestedExceptionUtils.getMostSpecificCause(exception);
            if (cause instanceof SocketException || cause instanceof SocketTimeoutException
                    || cause instanceof UnknownHostException || cause instanceof EOFException) {
                throw transportError(exception);
            }
            log.warn("Could not read the response from {}", service, exception);
            throw badResponse();
        }
    }

    public ApiException badResponse() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "UPSTREAM_ERROR",
                "Сервис " + service + " вернул неожиданный ответ.", service);
    }

    private ApiException transportError(RestClientException exception) {
        return NestedExceptionUtils.getMostSpecificCause(exception) instanceof SocketTimeoutException
                ? timeout() : unavailable();
    }

    private ApiException timeout() {
        return new ApiException(HttpStatus.GATEWAY_TIMEOUT, "UPSTREAM_TIMEOUT",
                "Сервис " + service + " не ответил вовремя.", service);
    }

    private ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "UPSTREAM_UNAVAILABLE",
                "Сервис " + service + " недоступен.", service);
    }

    private ApiError readError(RestClientResponseException exception) {
        try {
            return exception.getResponseBodyAs(ApiError.class);
        } catch (RestClientException | IllegalStateException ignored) {
            return null;
        }
    }
}
