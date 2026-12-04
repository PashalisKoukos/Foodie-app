package gr.dit.hua.Foodie.config;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Validation configuration.
 */
@Configuration
public class ValidationConfig {

    /**
     * Builds the Jakarta Bean Validation validator used by request validation.
     *
     * @return the default validator
     */
    @SuppressWarnings("resource")
    @Bean
    public Validator validator() {
        return Validation.buildDefaultValidatorFactory().getValidator();
    }
}
