package safemama.communication.config;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

/**
 * Configuration Spring du module Communication :
 * - Horloge (Clock) sur le fuseau horaire du Burkina Faso (Africa/Ouagadougou), remplaçable en test.
 * - RestClient configuré avec des timeouts stricts (connexion 5 s, lecture 10 s) afin qu'une panne
 *   réseau d'Orange SMS déclenche rapidement le basculement vers BBG SMS sans bloquer le planificateur.
 * - Activation conditionnelle de @EnableScheduling (désactivable en profil test pour éviter toute course).
 */
@Configuration
@EnableConfigurationProperties(CommunicationProperties.class)
public class CommunicationConfig {

    private static final Duration HTTP_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration HTTP_READ_TIMEOUT = Duration.ofSeconds(10);

    @Bean
    public Clock communicationClock(CommunicationProperties properties) {
        return Clock.system(ZoneId.of(properties.effectiveTimezone()));
    }

    @Bean
    public RestClient communicationRestClient() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(HTTP_CONNECT_TIMEOUT)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(HTTP_READ_TIMEOUT);
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(
            name = "safemama.communication.scheduler.enabled",
            havingValue = "true",
            matchIfMissing = true
    )
    static class SchedulingActivationConfig {
    }
}
