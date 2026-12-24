package safemama;

import com.safemama.chatbot.config.ChatbotProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {"safemama", "com.safemama.chatbot"})
@EntityScan(basePackages = {"safemama", "com.safemama.chatbot"})
@EnableJpaRepositories(basePackages = {"safemama", "com.safemama.chatbot"})
@EnableConfigurationProperties(ChatbotProperties.class)
public class SafemamaApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(SafemamaApiApplication.class, args);
	}

}
