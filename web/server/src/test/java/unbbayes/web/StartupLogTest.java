package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * A user who starts the jar alone sees no WARN or ERROR line at start-up that they did not cause (#2103): the
 * missing plug-in folder is information, and SpringDoc's two settings are explicit.
 *
 * <p>
 * The test starts the application itself, inside the output capture, instead of using {@code @SpringBootTest}
 * (#2383): Spring's test context cache reuses a context that another test class started first, so a cached
 * context never logs its start-up again and the check would pass or fail by test order. Here every run starts a
 * fresh application, so the result does not depend on which test classes ran before.
 */
@ExtendWith(OutputCaptureExtension.class)
class StartupLogTest {

	@Test
	void startsWithoutWarnings(CapturedOutput output) {
		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(WebServerApplication.class)
				.run("--server.port=0")) {
			assertTrue(context.isRunning(), "the application should be running");
		}
		String log = output.getAll();
		// Spring names the started class after the main class it detects, which under the test runner is not ours
		assertTrue(log.matches("(?s).*Started \\S+ in [0-9.]+ seconds.*"), "the log should show the start: " + log);
		for (String line : log.split("\\R")) {
			// Spring's test harness (not the service) warns when two org.json jars are on the test class path; a user's jar has one
			if (line.contains("DuplicateJsonObjectContextCustomizer")) {
				continue;
			}
			assertFalse(line.contains(" WARN ") || line.contains(" ERROR ") || line.contains("[WARNING]"),
					"start-up logged: " + line);
		}
	}
}
