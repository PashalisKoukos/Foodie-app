package gr.dit.hua.Foodie.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Defines the application-wide JSON serialization configuration.
 */
@Configuration
public class JsonConfig {

    /**
     * Creates the Jackson object mapper used by the application.
     *
     * @return the configured object mapper
     */
    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}
