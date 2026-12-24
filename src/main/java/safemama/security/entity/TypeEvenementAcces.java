package safemama.security.entity;

/**
 * Types d'événements tracés dans le journal des accès et d'administration (ENF-14 / BNF-10).
 */
public enum TypeEvenementAcces {
    LOGIN_SUCCESS,
    LOGIN_FAILURE,
    LOGIN_BLOCKED,
    LOGOUT,
    PASSWORD_CHANGED,
    ACCOUNT_CREATED,
    ACCOUNT_UPDATED,
    ACCOUNT_DISABLED,
    ACCOUNT_REACTIVATED,
    CSPS_CREATED,
    CSPS_UPDATED,
    CSPS_DISABLED,
    CSPS_REACTIVATED,
    CALENDAR_RULES_UPDATED,
    COMMUNICATION_PROGRAMMED,
    PROVIDER_FALLBACK_TRIGGERED,
    CRITICAL_ALERT_CALL_TRIGGERED
}