package unbbayes.prm.view.dialogs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

/**
 * The "New data source" dialog starts with a URL that holds no credential (issue #322).
 * <p>
 * It used to start with {@code jdbc:mysql://localhost:3306/MDA?user=root&password=...}, a real user and password
 * that shipped in every plug-in ZIP. The test reads the constant, so it opens no window.
 */
public class DialogNewDBSchemaDefaultUrlTest {

	/** The default is a MySQL URL whose user and password are empty, for the user to fill in. */
	@Test
	public void defaultUrlHasNoCredential() {
		String url = DialogNewDBSchema.DEFAULT_DB_URL;
		assertTrue(url, url.startsWith("jdbc:mysql://"));
		Map<String, String> parameters = queryParameters(url);
		assertEquals(url, "", parameters.get("user"));
		assertEquals(url, "", parameters.get("password"));
	}

	/** The parser reads each name=value pair after the '?', in order, an empty value as "". */
	@Test
	public void readsQueryParameters() {
		Map<String, String> parameters = queryParameters("jdbc:mysql://h:1/D?user=u&password=");
		assertEquals("u", parameters.get("user"));
		assertEquals("", parameters.get("password"));
		assertEquals(2, parameters.size());
	}

	/**
	 * @param url a JDBC URL
	 * @return its query parameters (after the first '?'), name to value; a name without '=' maps to ""
	 */
	static Map<String, String> queryParameters(String url) {
		Map<String, String> parameters = new LinkedHashMap<>();
		int question = url.indexOf('?');
		if (question < 0) {
			return parameters;
		}
		for (String pair : url.substring(question + 1).split("&")) {
			int equals = pair.indexOf('=');
			if (equals < 0) {
				parameters.put(pair, "");
			} else {
				parameters.put(pair.substring(0, equals), pair.substring(equals + 1));
			}
		}
		return parameters;
	}
}
