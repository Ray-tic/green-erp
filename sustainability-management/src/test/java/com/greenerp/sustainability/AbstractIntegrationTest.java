package com.greenerp.sustainability;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

// Un seul PostgreSQL par exécution de tests, de la même version que le cluster : Flyway rejoue toutes les migrations
// sur une base vide et Hibernate valide le schéma obtenu contre les entités.
@SpringBootTest(properties = {
    "spring.rabbitmq.listener.simple.auto-startup=false",
    "spring.rabbitmq.listener.direct.auto-startup=false"
})
public abstract class AbstractIntegrationTest {

    private static final String DATABASE = "green_sustainability";
    private static final String USER = "greenerp";
    private static final String PASSWORD = "integration-test";
    private static final int POSTGRES_PORT = 5432;
    private static final GenericContainer<?> POSTGRES = startPostgres();

    private static GenericContainer<?> startPostgres() {
        if (!DockerClientFactory.instance().isDockerAvailable()) {
            throw new IllegalStateException(
                    "Docker est requis pour les tests d'intégration : démarrez Docker Desktop, "
                            + "ou excluez-les avec -Dtest=\"!*IntegrationTest,!*ApplicationTests\"");
        }
        GenericContainer<?> container = new GenericContainer<>(DockerImageName.parse("postgres:16-alpine"))
                .withEnv("POSTGRES_DB", DATABASE)
                .withEnv("POSTGRES_USER", USER)
                .withEnv("POSTGRES_PASSWORD", PASSWORD)
                .withExposedPorts(POSTGRES_PORT)
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*\\s", 2));
        container.start();
        return container;
    }

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
                () -> "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(POSTGRES_PORT) + "/" + DATABASE);
        registry.add("spring.datasource.username", () -> USER);
        registry.add("spring.datasource.password", () -> PASSWORD);
        registry.add("spring.rabbitmq.password", () -> "unused-in-tests");
    }
}
