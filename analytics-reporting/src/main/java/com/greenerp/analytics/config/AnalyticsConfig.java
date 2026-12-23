package com.greenerp.analytics.config;

import com.greenerp.analytics.source.RestSourceClient;
import com.greenerp.analytics.source.SourceClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;

@Configuration
@EnableScheduling
public class AnalyticsConfig {

    @Bean
    OAuth2ClientHttpRequestInterceptor serviceToken(
            ClientRegistrationRepository registrations, OAuth2AuthorizedClientService clients) {
        OAuth2ClientHttpRequestInterceptor interceptor = new OAuth2ClientHttpRequestInterceptor(
                new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients));
        interceptor.setClientRegistrationIdResolver(request -> "analytics");
        return interceptor;
    }

    @Bean
    SourceClient coreClient(
            @Value("${analytics.sources.core-url}") String url, OAuth2ClientHttpRequestInterceptor serviceToken) {
        return new RestSourceClient("core-management", url, serviceToken);
    }

    @Bean
    SourceClient procurementClient(
            @Value("${analytics.sources.procurement-url}") String url, OAuth2ClientHttpRequestInterceptor serviceToken) {
        return new RestSourceClient("procurement-management", url, serviceToken);
    }

    @Bean
    SourceClient sustainabilityClient(
            @Value("${analytics.sources.sustainability-url}") String url, OAuth2ClientHttpRequestInterceptor serviceToken) {
        return new RestSourceClient("sustainability-management", url, serviceToken);
    }
}
