package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import unbbayes.actions.ActionException;
import unbbayes.web.network.NetworkService;

/**
 * The ADR's error status table (docs/design/rest-v1.md, section 3) is the v1 contract, and
 * {@link ErrorCodes#status(String)} is what the server answers: this test fails when they differ for any
 * registered code, so the doc cannot drift (ADR #1315, #1464).
 * <ul>
 * <li>Every code named in a row answers that row's status.</li>
 * <li>Every registered code whose status is not 400 is named in its row (400 is "every code not listed
 * below").</li>
 * <li>A code the table names must be registered, except the login ADR's, which come with Web 1.2.0.</li>
 * </ul>
 */
class ErrorCodesDocTest {

	/** Codes the table already lists for the login ADR (section 7); registered when login ships (#1352). */
	static final Set<String> LOGIN_CODES = Set.of("unauthenticated", "login_required", "forbidden_role");

	private static final Pattern ROW = Pattern.compile("^\\| (\\d{3}) \\|(.*)\\|\\s*$");
	private static final Pattern CODE = Pattern.compile("`([a-z][a-z_]*)`");

	/** The table: each code it names, with the status of its row. */
	static Map<String, Integer> table() throws Exception {
		String doc = Files.readString(Path.of("..", "..", "docs", "design", "rest-v1.md"));
		String section = doc.substring(doc.indexOf("### 3. Error model"), doc.indexOf("### 4."));
		Map<String, Integer> codes = new TreeMap<>();
		for (String line : section.split("\n")) {
			Matcher row = ROW.matcher(line);
			if (row.matches()) {
				Matcher code = CODE.matcher(row.group(2));
				while (code.find()) {
					Integer before = codes.put(code.group(1), Integer.valueOf(row.group(1)));
					assertTrue(before == null, code.group(1) + " is in two rows of the table");
				}
			}
		}
		return codes;
	}

	@Test
	void everyCodeInTheTableAnswersItsRowsStatus() throws Exception {
		Map<String, Integer> table = table();
		assertTrue(table.size() > 30, "the table was not found or has changed shape: " + table);
		for (Map.Entry<String, Integer> entry : table.entrySet()) {
			String code = entry.getKey();
			if (LOGIN_CODES.contains(code)) {
				assertFalse(ErrorCodes.CODES.contains(code), code + " is registered now: take it out of LOGIN_CODES");
				continue;
			}
			assertTrue(ErrorCodes.CODES.contains(code), "the table names " + code + ", which ErrorCodes.CODES does not register");
			assertEquals(entry.getValue().intValue(), ErrorCodes.status(code).value(), code);
		}
	}

	@Test
	void everyRegisteredCodeThatIsNotA400IsInTheTable() throws Exception {
		Map<String, Integer> table = table();
		for (String code : ErrorCodes.CODES) {
			int status = ErrorCodes.status(code).value();
			if (status != 400) {
				assertEquals(Integer.valueOf(status), table.get(code), code + " answers " + status + " but the table says otherwise");
			}
		}
	}

	/**
	 * Every error code constant of the action layer, the network service and ErrorCodes is registered, so
	 * a code added to one of them cannot be missing from the table check and the OpenAPI enum (review of
	 * #1636). NetworkService's string constants that are not codes are named here.
	 */
	@Test
	void everyCodeConstantIsRegistered() throws Exception {
		Map<Class<?>, Set<String>> notCodes = Map.of(ActionException.class, Set.of(), ErrorCodes.class, Set.of(),
				NetworkService.class, Set.of("ANONYMOUS", "IMPORT"));
		for (Map.Entry<Class<?>, Set<String>> owner : notCodes.entrySet()) {
			for (Field field : owner.getKey().getFields()) {
				int modifiers = field.getModifiers();
				if (field.getType() == String.class && Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers)
						&& !owner.getValue().contains(field.getName())) {
					String code = (String) field.get(null);
					assertTrue(ErrorCodes.CODES.contains(code), owner.getKey().getSimpleName() + "." + field.getName()
							+ " (" + code + ") is not in ErrorCodes.CODES");
				}
			}
		}
	}

	@Test
	void theNewV1CodesHaveTheirStatuses() {
		assertEquals(412, ErrorCodes.status(ErrorCodes.STALE_VERSION).value());
		assertEquals(414, ErrorCodes.status(ErrorCodes.URI_TOO_LONG).value());
		assertEquals(400, ErrorCodes.status(ErrorCodes.BATCH_TOO_LONG).value());
		assertEquals(400, ErrorCodes.status(ErrorCodes.NON_CANONICAL_ARGS).value());
	}

	/** The bounds action's refusals answer 422, like impossible_evidence: a valid question these findings or ranges cannot answer (#2838). */
	@Test
	void theBoundsRefusalsAre422() {
		for (String code : new String[] { ActionException.BOUNDS_REFUSED, ActionException.BOUNDS_FINDING_NOT_HARD,
				ActionException.BOUNDS_FINDING_STALE }) {
			assertEquals(422, ErrorCodes.status(code).value(), code);
		}
	}
}
