package unbbayes.server.springframework.boot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ImportResource;

/**
 * Starts the web application
 * 
 * @author Shou Matsumoto
 *
 * @see unbbayes.server.springframework.boot.rest.UnBBayesRestController
 */
@SpringBootApplication(scanBasePackages = { "unbbayes.server.springframework.boot.rest" })
@ImportResource("classpath:beans.xml")
public class UnBBayesRestApplication {
	public static void main(String[] args) {
		SpringApplication.run(UnBBayesRestApplication.class, args);
	}

}
