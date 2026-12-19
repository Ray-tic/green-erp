package com.greenerp.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

class GatewayErrorHandlerTest {

    private final GatewayErrorHandler handler = new GatewayErrorHandler();

    @Test
    void stoppedServiceGivesServiceUnavailable() {
        MockServerWebExchange exchange = exchange();

        handler.handle(exchange, new RuntimeException("échec", new ConnectException("Connection refused"))).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        String body = body(exchange);
        assertThat(body).contains("\"status\":503").contains("indisponible").contains("\"violations\":[]");
        assertThat(body).doesNotContain("Connection refused");
    }

    @Test
    void timeoutGivesGatewayTimeout() {
        MockServerWebExchange exchange = exchange();

        handler.handle(exchange, new TimeoutException("trop long")).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
        assertThat(body(exchange)).contains("\"status\":504").contains("délai imparti");
    }

    @Test
    void unknownRouteGivesNotFound() {
        MockServerWebExchange exchange = exchange();

        handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND)).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(body(exchange)).contains("\"status\":404").contains("Ressource introuvable");
    }

    @Test
    void unexpectedErrorDoesNotLeakItsDetails() {
        MockServerWebExchange exchange = exchange();

        handler.handle(exchange, new IllegalStateException("mot de passe=secret")).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(body(exchange)).contains("\"status\":500").doesNotContain("secret");
    }

    @Test
    void responseCarriesARequestId() {
        MockServerWebExchange exchange = exchange();

        handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND)).block();

        assertThat(exchange.getResponse().getHeaders().getFirst(RequestIdFilter.HEADER)).isNotBlank();
        assertThat(body(exchange)).contains("\"requestId\":\"");
    }

    private static MockServerWebExchange exchange() {
        return MockServerWebExchange.from(MockServerHttpRequest.get("/api/core/products").build());
    }

    private static String body(MockServerWebExchange exchange) {
        return exchange.getResponse().getBodyAsString().block();
    }
}
