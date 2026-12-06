package unbbayes.actions;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The canonical text of a JSON value (issue #613, phase 0 of the web platform design): the
 * same value always gives the same text, so an action and its arguments can be compared,
 * hashed, logged and replayed byte for byte, and a browser client can produce the same text.
 * <p>
 * <b>Format version {@value #VERSION}.</b> The text follows RFC 8785 (JSON Canonicalization
 * Scheme) and does not depend on org.json or on the JDK version:
 * <ul>
 * <li>no white space; object keys sorted by UTF-16 code units; arrays keep their order;</li>
 * <li>strings escape only the double quote, the backslash, and the characters below U+0020 (as
 * backslash plus b, t, n, f or r; otherwise a backslash, u and four lower-case hex digits); everything else is written as
 * it is. A string that is not well-formed UTF-16 (a lone surrogate) is refused;</li>
 * <li>numbers are IEEE-754 doubles written as in ECMAScript's {@code Number.toString}: the
 * shortest digits that read back as the same double, plain down to 1e-6 and exponent form
 * ({@code 5e-7}) below; {@code -0} is {@code 0}. The range is |x| up to 2^53, so every number
 * is exactly representable and reads back as a number in any parser. NaN, infinity, a
 * {@code Float}, and anything larger in size than 2^53 are refused. A {@code BigDecimal} is
 * converted to the nearest double.</li>
 * </ul>
 * A change to any rule is a new {@link #VERSION}.
 */
public final class CanonicalJson {

	/** The version of the format. Store it with anything keyed by the canonical text. */
	public static final int VERSION = 1;

	private static final long MAX_SAFE_INTEGER = 9007199254740992L; // 2^53

	private CanonicalJson() {
	}

	/**
	 * The canonical text of {@code value}.
	 *
	 * @param value a {@link JSONObject}, {@link JSONArray}, String, Boolean, Number (not a
	 *              Float), {@link JSONObject#NULL} or null
	 * @throws IllegalArgumentException for NaN, infinity, an integer above 2^53, a lone
	 *                                  surrogate, or a type JSON cannot hold
	 */
	public static String of(Object value) {
		StringBuilder out = new StringBuilder();
		write(out, value);
		return out.toString();
	}

	/**
	 * The canonical text of an action call: {@code {"action":name,"args":{...}}}.
	 *
	 * @throws IllegalArgumentException if {@code action} is null or empty
	 */
	public static String call(String action, JSONObject args) {
		if (action == null || action.isEmpty()) {
			throw new IllegalArgumentException("an action call needs an action name");
		}
		return of(new JSONObject().put("action", action).put("args", args == null ? new JSONObject() : args));
	}

	private static void write(StringBuilder out, Object value) {
		if (value == null || value == JSONObject.NULL) {
			out.append("null");
		} else if (value instanceof JSONObject) {
			JSONObject object = (JSONObject) value;
			List<String> keys = new ArrayList<String>(object.keySet());
			Collections.sort(keys); // String.compareTo orders by UTF-16 code units, as RFC 8785 does
			out.append('{');
			for (int i = 0; i < keys.size(); i++) {
				if (i > 0) {
					out.append(',');
				}
				string(out, keys.get(i));
				out.append(':');
				write(out, object.get(keys.get(i)));
			}
			out.append('}');
		} else if (value instanceof JSONArray) {
			JSONArray array = (JSONArray) value;
			out.append('[');
			for (int i = 0; i < array.length(); i++) {
				if (i > 0) {
					out.append(',');
				}
				write(out, array.get(i));
			}
			out.append(']');
		} else if (value instanceof String) {
			string(out, (String) value);
		} else if (value instanceof Boolean) {
			out.append(value.toString());
		} else if (value instanceof Number) {
			out.append(number((Number) value));
		} else {
			throw new IllegalArgumentException("not a JSON value: " + value.getClass().getName());
		}
	}

	private static void string(StringBuilder out, String text) {
		out.append('"');
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
				out.append(c).append(text.charAt(++i));
				continue;
			}
			if (Character.isSurrogate(c)) {
				throw new IllegalArgumentException("not well-formed UTF-16: lone surrogate at " + i);
			}
			switch (c) {
			case '"':
				out.append("\\\"");
				break;
			case '\\':
				out.append("\\\\");
				break;
			case '\b':
				out.append("\\b");
				break;
			case '\t':
				out.append("\\t");
				break;
			case '\n':
				out.append("\\n");
				break;
			case '\f':
				out.append("\\f");
				break;
			case '\r':
				out.append("\\r");
				break;
			default:
				if (c < 0x20) {
					out.append(String.format("\\u%04x", (int) c));
				} else {
					out.append(c);
				}
			}
		}
		out.append('"');
	}

	private static String number(Number number) {
		if (number instanceof Float) {
			throw new IllegalArgumentException("a Float is not canonical; use a Double");
		}
		if (number instanceof Byte || number instanceof Short || number instanceof Integer || number instanceof Long) {
			return integer(number.longValue());
		}
		if (number instanceof BigInteger) {
			BigInteger big = (BigInteger) number;
			if (big.bitLength() > 54) { // cheap size check before any conversion
				throw new IllegalArgumentException("an integer above 2^53 is not canonical");
			}
			return integer(big.longValue());
		}
		double d;
		if (number instanceof BigDecimal) {
			BigDecimal decimal = (BigDecimal) number;
			// a huge exponent is judged by its magnitude, never expanded
			if (decimal.signum() != 0 && Math.abs((long) decimal.precision() - decimal.scale()) > 400) {
				throw new IllegalArgumentException("a number this large is not canonical");
			}
			d = decimal.doubleValue();
		} else {
			d = number.doubleValue();
		}
		if (Double.isNaN(d) || Double.isInfinite(d)) {
			throw new IllegalArgumentException("not a JSON number: " + d);
		}
		if (Math.abs(d) > MAX_SAFE_INTEGER) {
			throw new IllegalArgumentException("a number above 2^53 is not canonical");
		}
		return doubleText(d);
	}

	private static String integer(long value) {
		// no Math.abs: Math.abs(Long.MIN_VALUE) is negative
		if (value > MAX_SAFE_INTEGER || value < -MAX_SAFE_INTEGER) {
			throw new IllegalArgumentException("an integer above 2^53 is not canonical");
		}
		return Long.toString(value);
	}

	/** ECMAScript Number::toString for a finite double, in radix 10. */
	static String doubleText(double d) {
		if (d == 0) {
			return "0";
		}
		String sign = d < 0 ? "-" : "";
		double abs = Math.abs(d);
		// the shortest digit string that reads back as the same double (JDK independent)
		BigDecimal exact = new BigDecimal(abs);
		BigDecimal shortest = exact;
		// At a power of two the doubles above are twice as far apart as those below, so the
		// nearest k-digit decimal may miss while the one on the other side reads back. Try both
		// neighbours at each precision; if both read back, take the nearest (as ECMAScript asks).
		for (int precision = 1; precision <= 17; precision++) {
			BigDecimal floor = exact.round(new MathContext(precision, RoundingMode.FLOOR));
			BigDecimal ceiling = exact.round(new MathContext(precision, RoundingMode.CEILING));
			boolean floorFits = floor.doubleValue() == abs;
			boolean ceilingFits = ceiling.doubleValue() == abs;
			if (floorFits && ceilingFits) {
				shortest = exact.round(new MathContext(precision, RoundingMode.HALF_EVEN));
				break;
			} else if (floorFits) {
				shortest = floor;
				break;
			} else if (ceilingFits) {
				shortest = ceiling;
				break;
			}
		}
		shortest = shortest.stripTrailingZeros();
		String digits = shortest.unscaledValue().toString();
		int k = digits.length();
		int n = k - shortest.scale(); // value = 0.digits * 10^n
		StringBuilder out = new StringBuilder(sign);
		if (k <= n && n <= 21) {
			out.append(digits);
			for (int i = 0; i < n - k; i++) {
				out.append('0');
			}
		} else if (0 < n && n <= 21) {
			out.append(digits, 0, n).append('.').append(digits, n, k);
		} else if (-6 < n && n <= 0) {
			out.append("0.");
			for (int i = 0; i < -n; i++) {
				out.append('0');
			}
			out.append(digits);
		} else {
			int exponent = n - 1;
			out.append(digits.charAt(0));
			if (k > 1) {
				out.append('.').append(digits, 1, k);
			}
			out.append('e').append(exponent < 0 ? '-' : '+').append(Math.abs(exponent));
		}
		return out.toString();
	}
}
