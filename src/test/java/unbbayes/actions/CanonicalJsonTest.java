package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Tests of {@link CanonicalJson} (issue #613). */
public class CanonicalJsonTest {

	/** Key order and white space in the input do not matter; array order does. */
	@Test
	public void sortsKeysAndKeepsArrayOrder() {
		JSONObject a = new JSONObject("{'b': 1, 'a': {'z': [3, 1, 2], 'y': true}}");
		JSONObject b = new JSONObject("{'a': {'y': true, 'z': [3, 1, 2]}, 'b': 1}");
		assertEquals("{\"a\":{\"y\":true,\"z\":[3,1,2]},\"b\":1}", CanonicalJson.of(a));
		assertEquals(CanonicalJson.of(a), CanonicalJson.of(b));
		assertNotEquals(CanonicalJson.of(new JSONArray("[1,2]")), CanonicalJson.of(new JSONArray("[2,1]")));
	}

	/** 2, 2.0 and -0 have one form; other numbers are plain decimals, never exponents. */
	@Test
	public void numbers() {
		assertEquals("2", CanonicalJson.of(2));
		assertEquals("2", CanonicalJson.of(2.0));
		assertEquals("0", CanonicalJson.of(-0.0));
		assertEquals("0.5", CanonicalJson.of(0.50));
		assertEquals("-250.5", CanonicalJson.of(-250.5));
		assertEquals("0.0000001", CanonicalJson.of(1e-7));
		assertEquals("10000000000", CanonicalJson.of(1e10));
		assertEquals("12345678901234567890", CanonicalJson.of(new java.math.BigInteger("12345678901234567890")));
	}

	/** Strings are escaped, null is kept, and values JSON cannot hold are refused. */
	@Test
	public void stringsNullsAndRefusals() {
		assertEquals("{\"k\":\"a\\\"b\\n\",\"n\":null}", CanonicalJson.of(new JSONObject().put("n", JSONObject.NULL).put("k", "a\"b\n")));
		try {
			CanonicalJson.of(Double.NaN);
			throw new AssertionError("NaN accepted");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		try {
			CanonicalJson.of(new Object());
			throw new AssertionError("Object accepted");
		} catch (IllegalArgumentException expected) {
			// expected
		}
	}

	/** An action call has one text whatever the order its arguments were built in. */
	@Test
	public void call() {
		assertEquals("{\"action\":\"move_node\",\"args\":{\"name\":\"A\",\"x\":1,\"y\":2}}",
				CanonicalJson.call("move_node", new JSONObject("{'y': 2.0, 'x': 1, 'name': 'A'}")));
		assertEquals("{\"action\":\"undo\",\"args\":{}}", CanonicalJson.call("undo", null));
	}
}
