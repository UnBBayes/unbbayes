package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * The public instance has /api/v1 off while it has no sign-in (ADR #1315 §7, #1463): its Cloud Run service file, which has
 * sign-in off, sets {@code UNBBAYES_WEB_API_V1_ENABLED} to {@code "false"}. deploy.sh turns both on together (#3696).
 */
class PublicInstanceApiV1OffTest {

	@Test
	void theCloudRunServiceTurnsV1Off() throws Exception {
		String service = Files.readString(Path.of("..", "..", "deploy", "cloudrun", "service.yaml"));
		assertTrue(Pattern.compile("- name: UNBBAYES_WEB_API_V1_ENABLED\\b[^\\n]*\\n\\s+value: \"false\"").matcher(service).find(),
				"deploy/cloudrun/service.yaml must set UNBBAYES_WEB_API_V1_ENABLED to \"false\"");
	}

	/** So nobody can turn sign-in on and forget deleting, which a guest at the limit is told to do, or the other way round (#3434). */
	@Test
	void theCloudRunServiceTurnsDeletingOnTogetherWithSignIn() throws Exception {
		String service = Files.readString(Path.of("..", "..", "deploy", "cloudrun", "service.yaml"));
		assertTrue(Pattern.compile("- name: UNBBAYES_WEB_ALLOW_DELETE\\b[^\\n]*\\n\\s+value: with-sign-in\\n").matcher(service).find(),
				"deploy/cloudrun/service.yaml must set UNBBAYES_WEB_ALLOW_DELETE to with-sign-in");
	}
}
