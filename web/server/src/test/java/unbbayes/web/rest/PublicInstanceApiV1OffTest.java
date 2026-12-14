package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * The public instance keeps /api/v1 off until Web 1.2.0 brings login (ADR #1315 §7, #1463): its Cloud Run
 * service file sets {@code UNBBAYES_WEB_API_V1_ENABLED} to {@code "false"}.
 */
class PublicInstanceApiV1OffTest {

	@Test
	void theCloudRunServiceTurnsV1Off() throws Exception {
		String service = Files.readString(Path.of("..", "..", "deploy", "cloudrun", "service.yaml"));
		assertTrue(Pattern.compile("- name: UNBBAYES_WEB_API_V1_ENABLED\\b[^\\n]*\\n\\s+value: \"false\"").matcher(service).find(),
				"deploy/cloudrun/service.yaml must set UNBBAYES_WEB_API_V1_ENABLED to \"false\"");
	}
}
