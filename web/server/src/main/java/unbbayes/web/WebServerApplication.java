package unbbayes.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * The web platform's service (docs/design/web-platform.md, phase 1, issue #715). This first
 * slice only starts, reports health and tells which core it runs; networks and ops come next.
 */
@SpringBootApplication
public class WebServerApplication {

	static {
		// the web server has no plug-in folder by design (#2103): the core reports that as information, not as a warning
		System.setProperty(UnBBayesPluginContextHolder.PLUGINS_OPTIONAL_PROPERTY, "true");
	}

	public static void main(String[] args) {
		SpringApplication.run(WebServerApplication.class, args);
	}
}
