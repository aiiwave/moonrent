package kz.narxoz.carrental.client;

import java.util.UUID;
import kz.narxoz.carrental.domain.DownstreamRejected;
import kz.narxoz.carrental.domain.DownstreamUnavailable;
import kz.narxoz.carrental.domain.NotificationPort;
import kz.narxoz.carrental.domain.RentalStatus;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public class HttpNotificationClient implements NotificationPort {

    public static final String NOTIFICATIONS_PATH = "/notifications";
    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    public static final String CORRELATION_KEY = "correlationId";

    private final RestClient rest;

    public HttpNotificationClient(RestClient rest) {
        this.rest = rest;
    }

    public static RestClient restClient(RestClient.Builder builder, DownstreamProperties props) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.timeout());
        factory.setReadTimeout(props.timeout());
        return builder
                .baseUrl(props.baseUrl())
                .requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    String id = MDC.get(CORRELATION_KEY);
                    if (id != null) {
                        request.getHeaders().set(CORRELATION_HEADER, id);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }

    @Override
    public void statusChanged(UUID rentalId, RentalStatus newStatus) {
        try {
            rest.post()
                    .uri(NOTIFICATIONS_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new NotificationRequest(rentalId, newStatus.name()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw map(ex.getStatusCode().value());
        } catch (RestClientException ex) {
            throw new DownstreamUnavailable("downstream not reachable");
        }
    }

    public static RuntimeException map(int status) {
        if (status == 429 || status >= 500) {
            return new DownstreamUnavailable("downstream " + status);
        }
        return new DownstreamRejected("downstream " + status);
    }
}
