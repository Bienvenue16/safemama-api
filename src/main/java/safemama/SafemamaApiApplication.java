package safemama;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import java.util.List;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import safemama.chatbot.config.ChatbotProperties;
import safemama.common.config.ProdEnvValidatorInitializer;

@SpringBootApplication
@EnableConfigurationProperties(ChatbotProperties.class)
public class SafemamaApiApplication {

	public static void main(String[] args) {
		SpringApplication app = new SpringApplication(SafemamaApiApplication.class);
		// Garde fail-fast prod : rejet au démarrage si des variables critiques manquent
		app.setInitializers(List.<ApplicationContextInitializer<?>>of(new ProdEnvValidatorInitializer()));
		app.run(args);
	}
}
