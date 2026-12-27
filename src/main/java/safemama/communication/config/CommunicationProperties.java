package safemama.communication.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriétés de configuration du module Communication et rappels (Module 4).
 * Toutes les valeurs sensibles (clés Orange, BBG, Plivo) proviennent des variables d'environnement en production.
 */
@ConfigurationProperties(prefix = "safemama.communication")
public record CommunicationProperties(
        String mode,
        String timezone,
        String senderName,
        int smsWindowStartHour,
        int smsWindowEndHour,
        int voiceWindowStartHour,
        int voiceWindowEndHour,
        boolean criticalAlertBypassWindow,
        int maxAttempts,
        int retryDelayMinutes,
        int callAfterSmsDelayMinutes,
        String webhookSecret,
        SchedulerProperties scheduler,
        OrangeSmsProperties orange,
        BbgSmsProperties bbg,
        PlivoProperties plivo
) {

    public boolean isLiveMode() {
        return "live".equalsIgnoreCase(mode);
    }

    public String effectiveTimezone() {
        return (timezone == null || timezone.isBlank()) ? "Africa/Ouagadougou" : timezone;
    }

    public String effectiveSenderName() {
        return (senderName == null || senderName.isBlank()) ? "SafeMama" : senderName;
    }

    public int effectiveMaxAttempts() {
        return maxAttempts > 0 ? maxAttempts : 3;
    }

    public int effectiveRetryDelayMinutes() {
        return retryDelayMinutes > 0 ? retryDelayMinutes : 30;
    }

    public int effectiveCallAfterSmsDelayMinutes() {
        return callAfterSmsDelayMinutes >= 0 ? callAfterSmsDelayMinutes : 30;
    }

    public record SchedulerProperties(
            boolean enabled,
            long fixedDelayMs,
            int batchSize
    ) {
        public int effectiveBatchSize() {
            return batchSize > 0 ? batchSize : 50;
        }
    }

    public record OrangeSmsProperties(
            boolean enabled,
            String oauthTokenUrl,
            String baseUrl,
            String clientId,
            String clientSecret,
            String senderAddress
    ) {
    }

    public record BbgSmsProperties(
            boolean enabled,
            String baseUrl,
            String apiKey
    ) {
    }

    public record PlivoProperties(
            boolean enabled,
            String baseUrl,
            String authId,
            String authToken,
            String fromNumber,
            String answerUrl
    ) {
    }
}
