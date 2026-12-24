package safemama.communication.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

/**
 * Configuration Spring du module Communication :
 * - Horloge (Clock) sur le fuseau horaire du Burkina Faso (Africa/Ouagadougou), remplaçable en test.
 * - RestClient.Builder pour les appels HTTP vers Orange SMS, BBG SMS et Plivo.
 * - Activation conditionnelle de @EnableScheduling (désactivable en profil test pour éviter toute course).
 */
@Configuration
@EnableConfigurationProperties(CommunicationProperties.class)
public class CommunicationConfig {

    @Bean
    public Clock communicationClock(CommunicationProperties properties) {
        return Clock.system(ZoneId.of(properties.effectiveTimezone()));
    }

    @Bean
    public RestClient communicationRestClient() {
        return RestClient.builder().build();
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
