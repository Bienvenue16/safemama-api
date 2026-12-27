package com.safemama.chatbot.config;

import com.safemama.chatbot.adapter.DefaultCentreSanteAdapter;
import com.safemama.chatbot.adapter.DefaultCurrentUserAdapter;
import com.safemama.chatbot.adapter.LocalBaseConnaissanceAdapter;
import com.safemama.chatbot.port.BaseConnaissancePort;
import com.safemama.chatbot.port.CentreSantePort;
import com.safemama.chatbot.port.CurrentUserPort;
import com.safemama.chatbot.repository.MessageEducatifRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile({"dev", "test"})
public class DefaultAdaptersConfig {

    @Bean
    @ConditionalOnMissingBean(CurrentUserPort.class)
    public CurrentUserPort currentUserPort() {
        return new DefaultCurrentUserAdapter();
    }

    @Bean
    @ConditionalOnMissingBean(BaseConnaissancePort.class)
    public BaseConnaissancePort baseConnaissancePort(MessageEducatifRepository repository,
                                                     ChatbotProperties properties) {
        return new LocalBaseConnaissanceAdapter(repository, properties);
    }

    @Bean
    @ConditionalOnMissingBean(CentreSantePort.class)
    public CentreSantePort centreSantePort() {
        return new DefaultCentreSanteAdapter();
    }
}
