package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;

/**
 * The web's version is written in two places, web/server/pom.xml and web/client/package.json, and
 * they must agree (docs/developer/web-release.md, #973): {@code X-SNAPSHOT} on main goes with the
 * client's {@code X-dev}; a release or release candidate has the same number in both.
 */
class WebVersionTest {

	/** The service's own version, from its pom (the first version after its artifactId). */
	static String pomVersion() throws Exception {
		String pom = Files.readString(new File("pom.xml").toPath(), StandardCharsets.UTF_8);
		Matcher m = Pattern.compile("<artifactId>unbbayes-web-server</artifactId>\\s*(?:<!--.*?-->\\s*)?<version>([^<]+)</version>",
				Pattern.DOTALL).matcher(pom);
		assertTrue(m.find(), "no version after the artifactId in pom.xml");
		return m.group(1);
	}

	@Test
	void serverAndClientVersionsAgree() throws Exception {
		String server = pomVersion();
		String client = new JSONObject(Files.readString(new File("../client/package.json").toPath(), StandardCharsets.UTF_8))
				.getString("version");
		assertTrue(server.matches("\\d+\\.\\d+\\.\\d+(-rc\\d+|-SNAPSHOT)?"), "pom version " + server);
		String expected = server.endsWith("-SNAPSHOT") ? server.replace("-SNAPSHOT", "-dev") : server;
		assertEquals(expected, client, "web/client/package.json must follow web/server/pom.xml");
	}
}
