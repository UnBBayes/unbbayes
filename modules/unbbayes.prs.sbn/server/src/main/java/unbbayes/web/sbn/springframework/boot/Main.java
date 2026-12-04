package unbbayes.web.sbn.springframework.boot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 
 * Main entry point for the spring boot web application
 * 
 * @author Shou Matsumoto
 * 
 * @see unbbayes.web.sbn.springframework.boot.SBNRestController
 *
 */
@SpringBootApplication
public class Main {

	public static void main(String[] args) {
		SpringApplication.run(Main.class, args);
	}

}
