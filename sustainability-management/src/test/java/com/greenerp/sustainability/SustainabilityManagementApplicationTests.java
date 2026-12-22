package com.greenerp.sustainability;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SustainabilityManagementApplicationTests extends AbstractIntegrationTest {

    @Autowired
    private Flyway flyway;

    @Test
    void contextLoadsAgainstTheSchemaBuiltByTheMigrations() {
    }

    @Test
    void everyMigrationIsApplied() {
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().applied()).isNotEmpty();
    }
}
