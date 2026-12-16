package com.cashflow.consolidation.balance;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
class EntriesClient {
    private static final ParameterizedTypeReference<List<Movement>> MOVEMENTS = new ParameterizedTypeReference<>() {};
    private final RestClient client;
    private final String servicePassword;

    EntriesClient(RestClient.Builder builder, FinancialCalendar calendar,
                  @Value("${consolidation.entries-url}") String baseUrl,
                  @Value("${consolidation.service-password}") String servicePassword,
                  @Value("${consolidation.connect-timeout}") Duration connectTimeout,
                  @Value("${consolidation.request-timeout}") Duration requestTimeout) {
        if (!StringUtils.hasText(servicePassword) || requestTimeout.isNegative() || requestTimeout.isZero()) {
            throw new IllegalArgumentException("A service password and positive request timeout are required");
        }
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(connectTimeout).build());
        factory.setReadTimeout(requestTimeout);
        client = builder.baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader("X-Financial-Calendar", calendar.reference()).build();
        this.servicePassword = servicePassword;
    }

    List<Movement> closeAndRead(LocalDate date, String correlationId) {
        try {
            Token token = client.post().uri("/internal/v1/auth/token")
                    .header("X-Correlation-ID", correlationId)
                    .headers(headers -> headers.setBasicAuth("consolidation", servicePassword))
                    .retrieve().body(Token.class);
            if (token == null || !StringUtils.hasText(token.accessToken()) || !"Bearer".equalsIgnoreCase(token.tokenType())) {
                throw new Failure("Entries returned an invalid service token", false);
            }

            Closure closure = client.put().uri("/internal/v1/financial-days/{date}/closure", date)
                    .header("X-Correlation-ID", correlationId)
                    .headers(headers -> headers.setBearerAuth(token.accessToken()))
                    .retrieve().body(Closure.class);
            if (closure == null || !date.equals(closure.date()) || !"CLOSED".equals(closure.status())
                    || closure.closedAt() == null) {
                throw new Failure("Entries did not confirm closure of the requested financial day", false);
            }

            List<Movement> movements = client.get().uri("/api/v1/financial-entries/{date}", date)
                    .header("X-Correlation-ID", correlationId)
                    .headers(headers -> headers.setBearerAuth(token.accessToken()))
                    .retrieve().body(MOVEMENTS);
            if (movements == null) {
                throw new Failure("Entries returned no movement list for the closed financial day", false);
            }
            return movements;
        } catch (RestClientResponseException error) {
            int status = error.getStatusCode().value();
            boolean transientFailure = status == 408 || status == 409 || status == 429 || error.getStatusCode().is5xxServerError();
            throw new Failure("Entries returned HTTP " + status, transientFailure);
        } catch (ResourceAccessException error) {
            throw new Failure("Entries request could not complete", true);
        } catch (RestClientException error) {
            throw new Failure("Entries returned an invalid response", false);
        }
    }

    private record Token(String accessToken, String tokenType) {}
    private record Closure(LocalDate date, String status, @JsonProperty("closed_at") Instant closedAt) {}

    static final class Failure extends RuntimeException {
        private final boolean transientFailure;

        Failure(String message, boolean transientFailure) {
            super(message);
            this.transientFailure = transientFailure;
        }

        boolean isTransient() {
            return transientFailure;
        }
    }
}
