package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

/** RFC 8785 canonical JSON (#1466): ordering, numbers as ECMAScript writes them, escapes and refusals. */
class CanonicalJsonTest {

	@Test
	void sortsMembersAndDropsWhitespace() {
		assertEquals("{\"a\":[1,true,null],\"b\":{\"c\":\"x\",\"d\":0}}",
				CanonicalJson.canonical(" { \"b\" : { \"d\" : 0 , \"c\" : \"x\" } , \"a\" : [ 1 , true , null ] } "));
		// UTF-16 code unit order: "\u00e9" (0xE9) sorts after "z" (0x7A)
		assertEquals("{\"z\":1,\"\u00e9\":2}", CanonicalJson.canonical("{\"\u00e9\":2,\"z\":1}"));
	}

	@Test
	void writesNumbersAsEcmaScriptDoes() {
		String[][] cases = { { "100", "100" }, { "1.50", "1.5" }, { "-0", "0" }, { "1E3", "1000" },
				{ "1e15", "1000000000000000" }, { "0.000001", "0.000001" }, { "1e-7", "1e-7" }, { "2e-3", "0.002" },
				{ "333333333.33333329", "333333333.3333333" }, { "4.50", "4.5" }, { "-1.25e-10", "-1.25e-10" },
				{ "9007199254740992", "9007199254740992" }, { "0.1", "0.1" } };
		for (String[] c : cases) {
			assertEquals(c[1], CanonicalJson.number(new BigDecimal(c[0])), c[0]);
		}
	}

	@Test
	void escapesOnlyWhatItMust() {
		assertEquals("\"a/b\\\"c\\\\d\\n\\u000f\u20ac\"", CanonicalJson.canonical("\"a\\/b\\\"c\\\\d\\n\\u000F\\u20ac\""));
	}

	@Test
	void refusesWhatHasNoExactCanonicalForm() {
		assertThrows(CanonicalJson.NonCanonicalException.class, () -> CanonicalJson.canonical("9007199254740993"));
		assertThrows(CanonicalJson.NonCanonicalException.class, () -> CanonicalJson.canonical("1e400"));
		// the ADR refuses every number beyond ±2^53 (doubles there are only integers, and not all of them)
		assertThrows(CanonicalJson.NonCanonicalException.class, () -> CanonicalJson.canonical("1e21"));
		assertThrows(CanonicalJson.NonCanonicalException.class, () -> CanonicalJson.canonical("\"\\ud800\""));
		assertThrows(CanonicalJson.NonCanonicalException.class, () -> CanonicalJson.canonical("{\"a\":1,\"a\":2}"));
	}

	@Test
	void refusesWhatIsNotJson() {
		for (String bad : new String[] { "{'a':1}", "{\"a\":1,}", "NaN", "{\"a\":01}", "[1] x", "" }) {
			assertThrows(IllegalArgumentException.class, () -> CanonicalJson.canonical(bad), bad);
		}
	}
}
