package com.safemama.chatbot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "chatbot")
public class ChatbotProperties {

    private Mistral mistral = new Mistral();
    private Rag rag = new Rag();
    private Validation validation = new Validation();
    private Urgence urgence = new Urgence();
    private Module4 module4 = new Module4();

    public Mistral getMistral() { return mistral; }
    public void setMistral(Mistral mistral) { this.mistral = mistral; }

    public Rag getRag() { return rag; }
    public void setRag(Rag rag) { this.rag = rag; }

    public Validation getValidation() { return validation; }
    public void setValidation(Validation validation) { this.validation = validation; }

    public Urgence getUrgence() { return urgence; }
    public void setUrgence(Urgence urgence) { this.urgence = urgence; }

    public Module4 getModule4() { return module4; }
    public void setModule4(Module4 module4) { this.module4 = module4; }

    public static class Mistral {
        private String apiUrl = "https://api.mistral.ai/v1/chat/completions";
        private String apiKey = "";
        private String model = "mistral-small-latest";
        private int timeoutMs = 5000;
        private double temperaturePatiente = 0.2;
        private double temperatureMedecin = 0.5;

        public String getApiUrl() { return apiUrl; }
        public void setApiUrl(String apiUrl) { this.apiUrl = apiUrl; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public int getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }
        public double getTemperaturePatiente() { return temperaturePatiente; }
        public void setTemperaturePatiente(double temperaturePatiente) { this.temperaturePatiente = temperaturePatiente; }
        public double getTemperatureMedecin() { return temperatureMedecin; }
        public void setTemperatureMedecin(double temperatureMedecin) { this.temperatureMedecin = temperatureMedecin; }
    }

    public static class Rag {
        private int maxSources = 3;

        public int getMaxSources() { return maxSources; }
        public void setMaxSources(int maxSources) { this.maxSources = maxSources; }
    }

    public static class Validation {
        private RoleBounds patiente = new RoleBounds(3, 800);
        private RoleBounds medecin = new RoleBounds(10, 2000);

        public RoleBounds getPatiente() { return patiente; }
        public void setPatiente(RoleBounds patiente) { this.patiente = patiente; }
        public RoleBounds getMedecin() { return medecin; }
        public void setMedecin(RoleBounds medecin) { this.medecin = medecin; }
    }

    public static class RoleBounds {
        private int minLength;
        private int maxLength;

        public RoleBounds() {}

        public RoleBounds(int minLength, int maxLength) {
            this.minLength = minLength;
            this.maxLength = maxLength;
        }

        public int getMinLength() { return minLength; }
        public void setMinLength(int minLength) { this.minLength = minLength; }
        public int getMaxLength() { return maxLength; }
        public void setMaxLength(int maxLength) { this.maxLength = maxLength; }
    }

    public static class Urgence {
        private String numero = "112";

        public String getNumero() { return numero; }
        public void setNumero(String numero) { this.numero = numero; }
    }

    public static class Module4 {
        private boolean enabled = false;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }
}
