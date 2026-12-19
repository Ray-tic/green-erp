package com.greenerp.analytics.config;

import com.greenerp.analytics.source.RestSourceClient;
import com.greenerp.analytics.source.SourceClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class AnalyticsConfig {

    @Bean
    SourceClient coreClient(@Value("${analytics.sources.core-url}") String url) {
        return new RestSourceClient("core-management", url);
    }

    @Bean
    SourceClient procurementClient(@Value("${analytics.sources.procurement-url}") String url) {
        return new RestSourceClient("procurement-management", url);
    }

    @Bean
    SourceClient sustainabilityClient(@Value("${analytics.sources.sustainability-url}") String url) {
        return new RestSourceClient("sustainability-management", url);
    }
}
