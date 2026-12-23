package com.greenerp.analytics.source;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public class RestSourceClient implements SourceClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final String name;
    private final RestClient client;

    public RestSourceClient(String name, String baseUrl, ClientHttpRequestInterceptor authentication) {
        this.name = name;
        JdkClientHttpRequestFactory factory =
                new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        factory.setReadTimeout(READ_TIMEOUT);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor(authentication).build();
    }

    @Override
    public List<Map<String, Object>> list(String path) {
        try {
            List<Map<String, Object>> body = client.get().uri(path).retrieve()
                    .body(new ParameterizedTypeReference<List<Map<String, Object>>>() { });
            return body == null ? List.of() : body;
        } catch (RestClientException | OAuth2AuthorizationException exception) {
            throw new SourceUnavailableException(name, exception);
        }
    }

    @Override
    public Map<String, Object> object(String path) {
        try {
            Map<String, Object> body = client.get().uri(path).retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() { });
            return body == null ? Map.of() : body;
        } catch (RestClientException | OAuth2AuthorizationException exception) {
            throw new SourceUnavailableException(name, exception);
        }
    }
}
