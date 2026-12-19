package com.greenerp.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void generatesAnIdWhenTheClientSendsNone() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/core/products").build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, next -> {
            forwarded.set(next);
            return Mono.empty();
        }).block();

        String forwardedId = forwarded.get().getRequest().getHeaders().getFirst(RequestIdFilter.HEADER);
        assertThat(forwardedId).isNotBlank();
        assertThat(UUID.fromString(forwardedId)).isNotNull();
        assertThat(exchange.getResponse().getHeaders().getFirst(RequestIdFilter.HEADER)).isEqualTo(forwardedId);
    }

    @Test
    void keepsASafeIdSentByTheClient() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/core/products").header(RequestIdFilter.HEADER, "front-42").build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, next -> {
            forwarded.set(next);
            return Mono.empty();
        }).block();

        assertThat(forwarded.get().getRequest().getHeaders().getFirst(RequestIdFilter.HEADER)).isEqualTo("front-42");
        assertThat(exchange.getResponse().getHeaders().getFirst(RequestIdFilter.HEADER)).isEqualTo("front-42");
    }

    @Test
    void replacesAnUnsafeId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/core/products")
                .header(RequestIdFilter.HEADER, "id avec espaces <script>").build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, next -> {
            forwarded.set(next);
            return Mono.empty();
        }).block();

        String forwardedId = forwarded.get().getRequest().getHeaders().getFirst(RequestIdFilter.HEADER);
        assertThat(forwardedId).doesNotContain(" ").doesNotContain("<");
        assertThat(UUID.fromString(forwardedId)).isNotNull();
    }
}
