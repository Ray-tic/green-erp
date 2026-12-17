package com.greenerp.gateway;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

// Les erreurs produites par la passerelle elle-même (service arrêté, délai dépassé, route inconnue) suivent le
// format des services : timestamp, status, message, violations. Le détail technique n'est jamais renvoyé au
// client, il reste dans les journaux avec l'identifiant de requête.
@Component
@Order(-2)
public class GatewayErrorHandler implements WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorHandler.class);
    private static final String PREMATURE_CLOSE = "PrematureCloseException";

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable error) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.error(error);
        }
        HttpStatusCode status = statusOf(error);
        String requestId = requestId(exchange);
        String route = routeId(exchange);
        if (status.is5xxServerError()) {
            log.error("Erreur {} sur {} (route {}, requête {})", status.value(), exchange.getRequest().getPath(), route, requestId, error);
        }

        response.setStatusCode(status);
        response.getHeaders().setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        response.getHeaders().set(RequestIdFilter.HEADER, requestId);
        byte[] body = json(status, messageFor(status, route), requestId).getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }

    private static HttpStatusCode statusOf(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ResponseStatusException statusException) {
                return statusException.getStatusCode();
            }
            if (cause instanceof ConnectException || cause instanceof UnknownHostException) {
                return HttpStatus.SERVICE_UNAVAILABLE;
            }
            if (cause instanceof TimeoutException) {
                return HttpStatus.GATEWAY_TIMEOUT;
            }
            if (PREMATURE_CLOSE.equals(cause.getClass().getSimpleName())) {
                return HttpStatus.BAD_GATEWAY;
            }
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private static String messageFor(HttpStatusCode status, String route) {
        String service = route == null ? "" : " (" + route + ")";
        return switch (status.value()) {
            case 404 -> "Ressource introuvable";
            case 502 -> "Réponse invalide du service" + service;
            case 503 -> "Le service demandé est indisponible" + service;
            case 504 -> "Le service n'a pas répondu dans le délai imparti" + service;
            default -> status.is4xxClientError() ? "Requête invalide" : "Erreur interne de la passerelle";
        };
    }

    private static String requestId(ServerWebExchange exchange) {
        String id = exchange.getResponse().getHeaders().getFirst(RequestIdFilter.HEADER);
        return id != null ? id : UUID.randomUUID().toString();
    }

    private static String routeId(ServerWebExchange exchange) {
        Object route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        return route instanceof Route found ? found.getId() : null;
    }

    private static String json(HttpStatusCode status, String message, String requestId) {
        return "{\"timestamp\":\"" + Instant.now() + "\",\"status\":" + status.value()
                + ",\"message\":\"" + escape(message) + "\",\"violations\":[],\"requestId\":\"" + escape(requestId) + "\"}";
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }
}
