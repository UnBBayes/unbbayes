package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/** The web server ships one org.json, at the version its build file names or a later one. */
class OrgJsonVersionTest {

	@Test
	void oneCopyAtACurrentVersion() throws IOException {
		List<URL> copies = Collections.list(getClass().getClassLoader().getResources("org/json/JSONObject.class"))
				.stream()
				// spring-boot-starter-test brings its own small org.json, which is not in the package
				.filter(url -> !url.getPath().contains("/android-json/"))
				.toList();
		assertEquals(1, copies.size(), copies.toString());
		Matcher jar = Pattern.compile("/json-(\\d{8})\\.jar!").matcher(copies.get(0).getPath());
		assertTrue(jar.find(), copies.get(0).getPath());
		assertTrue(Integer.parseInt(jar.group(1)) >= 20261213, jar.group(1));
	}
}
