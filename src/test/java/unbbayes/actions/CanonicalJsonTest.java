package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Tests of {@link CanonicalJson} (issue #613). */
public class CanonicalJsonTest {

	private static void refused(Object value) {
		try {
			CanonicalJson.of(value);
			throw new AssertionError("accepted: " + value);
		} catch (IllegalArgumentException expected) {
			// expected
		}
	}

	/** The format version is part of the contract. */
	@Test
	public void version() {
		assertEquals(1, CanonicalJson.VERSION);
	}

	/** Key order and white space in the input do not matter; array order does. */
	@Test
	public void sortsKeysAndKeepsArrayOrder() {
		JSONObject a = new JSONObject("{'b': 1, 'a': {'z': [3, 1, 2], 'y': true}}");
		JSONObject b = new JSONObject("{'a': {'y': true, 'z': [3, 1, 2]}, 'b': 1}");
		assertEquals("{\"a\":{\"y\":true,\"z\":[3,1,2]},\"b\":1}", CanonicalJson.of(a));
		assertEquals(CanonicalJson.of(a), CanonicalJson.of(b));
		assertNotEquals(CanonicalJson.of(new JSONArray("[1,2]")), CanonicalJson.of(new JSONArray("[2,1]")));
	}

	/** Keys sort by UTF-16 code units, as RFC 8785 requires: a non-BMP key (a surrogate pair) sorts before U+FF5E. */
	@Test
	public void nonBmpKeyOrder() {
		JSONObject o = new JSONObject().put("～", 1).put("😀", 2);
		assertEquals("{\"😀\":2,\"～\":1}", CanonicalJson.of(o));
	}

	/** Numbers follow ECMAScript Number.toString, the same text a browser writes. */
	@Test
	public void numbers() {
		assertEquals("2", CanonicalJson.of(2));
		assertEquals("2", CanonicalJson.of(2.0));
		assertEquals("0", CanonicalJson.of(-0.0));
		assertEquals("0.5", CanonicalJson.of(0.50));
		assertEquals("-250.5", CanonicalJson.of(-250.5));
		assertEquals("0.1", CanonicalJson.of(0.1));
		assertEquals("0.30000000000000004", CanonicalJson.of(0.1 + 0.2));
		assertEquals("0.000001", CanonicalJson.of(1e-6));
		assertEquals("1e-7", CanonicalJson.of(1e-7));
		assertEquals("5e-324", CanonicalJson.of(Double.MIN_VALUE));
		assertEquals("2251799813685248.5", CanonicalJson.of(2251799813685248.5));
		assertEquals("9007199254740992", CanonicalJson.of(9007199254740992.0));
		assertEquals("9007199254740992", CanonicalJson.of(9007199254740992L));
		assertEquals("0.5", CanonicalJson.of(new BigDecimal("0.50")));
	}

	/** Strings are escaped as JSON.stringify does: only quotes, backslash and control characters. */
	@Test
	public void strings() {
		assertEquals("\"a\\\"b\\\\c\\n\\u0001\"", CanonicalJson.of("a\"b\\c\n\u0001"));
		assertEquals("\"it’s </x> € \u0085 😀\"", CanonicalJson.of("it’s </x> € \u0085 😀"));
		assertEquals("{\"n\":null}", CanonicalJson.of(new JSONObject().put("n", JSONObject.NULL)));
	}

	/** Values JSON cannot hold, or that would not read back as the same value, are refused. */
	@Test
	public void refusals() {
		refused(Double.NaN);
		refused(Double.POSITIVE_INFINITY);
		refused(0.1f);
		refused(new Object());
		refused(9007199254740993L);
		refused(1e19);
		refused(1e21);
		refused(Double.MAX_VALUE);
		refused(new BigDecimal("1e30"));
		refused(new BigInteger("18446744073709551616"));
		refused("lone \ud83d surrogate");
		refused(new JSONObject().put("\ude00", 1));
	}

	/** A huge exponent is refused at once and never expanded. */
	@Test(timeout = 5000)
	public void hugeBigDecimalIsRefusedFast() {
		refused(new BigDecimal("1e10000000"));
		refused(new BigDecimal("1e-10000000"));
		refused(new BigDecimal("1e100000000"));
	}

	/** The text reads back, with the parser the core uses, to a value with the same text. */
	@Test
	public void roundTrip() {
		double[] edge = { 0, 1, -1, 0.1, 1.0 / 3, 1e-7, 1e15, 2251799813685248.5, Double.MIN_VALUE, 4.35,
				5e-324, 2.5e-5, 9007199254740992.0, -9007199254740992.0, 1.5e-300 };
		for (double d : edge) {
			String text = CanonicalJson.of(new JSONObject().put("x", d));
			assertEquals(text, CanonicalJson.of(new JSONObject(text)));
			assertEquals(d, new JSONObject(text).getDouble("x"), 0);
		}
		JSONObject mixed = new JSONObject("{'s': 'it’s </x>', 'a': [1, 2.5, 1e-30, true, null, {'k': -0.0}]}");
		String text = CanonicalJson.of(mixed);
		assertEquals(text, CanonicalJson.of(new JSONObject(text)));
		assertTrue(text.contains("1e-30"));
	}

	/** An action call has one text whatever the order its arguments were built in. */
	@Test
	public void call() {
		assertEquals("{\"action\":\"move_node\",\"args\":{\"name\":\"A\",\"x\":1,\"y\":2}}",
				CanonicalJson.call("move_node", new JSONObject("{'y': 2.0, 'x': 1, 'name': 'A'}")));
		assertEquals("{\"action\":\"undo\",\"args\":{}}", CanonicalJson.call("undo", null));
	}
}
