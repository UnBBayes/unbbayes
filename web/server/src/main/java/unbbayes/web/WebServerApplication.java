package unbbayes.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The web platform's service (docs/design/web-platform.md, phase 1, issue #715). This first
 * slice only starts, reports health and tells which core it runs; networks and ops come next.
 */
@SpringBootApplication
public class WebServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(WebServerApplication.class, args);
	}
}
