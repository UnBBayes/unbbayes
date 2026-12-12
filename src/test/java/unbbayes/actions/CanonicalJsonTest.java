package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;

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

	/**
	 * At a power of two the nearest short decimal can lie outside the narrow lower half of the
	 * rounding interval; the text must still be the one a browser writes.
	 */
	@Test
	public void powersOfTwo() throws Exception {
		assertEquals("5.960464477539063e-8", CanonicalJson.of(Math.pow(2, -24)));
		assertEquals("5.684341886080802e-14", CanonicalJson.of(Math.pow(2, -44)));
		InputStream in = getClass().getResourceAsStream("powers-of-two.tsv");
		assertTrue("powers-of-two.tsv is missing", in != null);
		BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
		int checked = 0;
		try {
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				if (line.startsWith("#") || line.isEmpty()) {
					continue;
				}
				String[] cells = line.split("\t");
				int exponent = Integer.parseInt(cells[0]);
				double value = Math.scalb(1.0, exponent);
				assertEquals("2^" + exponent, cells[1], CanonicalJson.of(value));
				checked++;
			}
		} finally {
			reader.close();
		}
		assertEquals(1074 + 53 + 1, checked);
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
		refused(-9007199254740993L);
		refused(Long.MIN_VALUE);
		refused(Long.MAX_VALUE);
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
		assertEquals("-9007199254740992", CanonicalJson.of(-9007199254740992L));
	}

	/** An action call without a name is refused, not written as {"args":{}}. */
	@Test
	public void callNeedsAName() {
		for (String name : new String[] { null, "" }) {
			try {
				CanonicalJson.call(name, new JSONObject());
				throw new AssertionError("accepted action name: " + name);
			} catch (IllegalArgumentException expected) {
				// expected
			}
		}
	}
}
