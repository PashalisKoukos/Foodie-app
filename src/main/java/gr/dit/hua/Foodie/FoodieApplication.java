package gr.dit.hua.Foodie;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Bootstraps the Foodie Spring Boot application.
 */
@SpringBootApplication
public class FoodieApplication {

	/**
	 * Starts the Foodie application.
	 *
	 * @param args command-line arguments passed to Spring Boot
	 */
	public static void main(String[] args) {
		SpringApplication.run(FoodieApplication.class, args);
	}

}
