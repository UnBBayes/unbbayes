package unbbayes.web.rest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * JSON in its RFC 8785 (JCS) canonical form, for REST v1's cacheable reads (ADR #1315 section 5, #1466):
 * {@code GET .../actions/{action}?args=<JSON>} answers 308 to the canonical text when the client's differs,
 * so every query has one URL and one cache key.
 * <ul>
 * <li>Parsing is strict JSON (RFC 8259): no comments, single quotes, trailing commas or bare words.
 * A syntax error is {@link IllegalArgumentException}.</li>
 * <li>Object members are sorted by their names' UTF-16 code units, with no whitespace anywhere.</li>
 * <li>Numbers are written as ECMAScript writes a double ({@code 1e+21}, {@code 0.000001}, {@code 1e-7}).</li>
 * <li>Strings escape only {@code "}, {@code \}, and the control characters (the short forms where they
 * exist, else {@code a six-character escape} in lower case).</li>
 * </ul>
 * Values the canonical form cannot carry exactly are {@link NonCanonicalException}: an integer beyond
 * ±2^53, a number that overflows a double, a duplicate member name, or a lone surrogate.
 */
public final class CanonicalJson {

	/** The largest integer a double holds exactly. */
	private static final BigDecimal MAX_SAFE = BigDecimal.valueOf((1L << 53));

	/** A value that has no exact canonical form; REST answers it with 400 non_canonical_args. */
	public static final class NonCanonicalException extends IllegalArgumentException {
		private static final long serialVersionUID = 1L;

		NonCanonicalException(String message) {
			super(message);
		}
	}

	private final String text;
	private int at;

	private CanonicalJson(String text) {
		this.text = text;
	}

	/**
	 * The canonical form of a JSON text.
	 *
	 * @throws NonCanonicalException    for a value with no exact canonical form
	 * @throws IllegalArgumentException for text that is not JSON
	 */
	public static String canonical(String json) {
		CanonicalJson parser = new CanonicalJson(json);
		parser.space();
		Object value = parser.value();
		parser.space();
		if (parser.at != json.length()) {
			throw parser.error("text after the JSON value");
		}
		StringBuilder out = new StringBuilder();
		write(value, out);
		return out.toString();
	}

	// ---- parsing ----

	private Object value() {
		if (at >= text.length()) {
			throw error("a value is missing");
		}
		char c = text.charAt(at);
		switch (c) {
		case '{':
			return object();
		case '[':
			return array();
		case '"':
			return string();
		case 't':
			return word("true", Boolean.TRUE);
		case 'f':
			return word("false", Boolean.FALSE);
		case 'n':
			return word("null", null);
		default:
			if (c == '-' || (c >= '0' && c <= '9')) {
				return number();
			}
			throw error("unexpected '" + c + "'");
		}
	}

	private Map<String, Object> object() {
		Map<String, Object> members = new TreeMap<>();
		at++;
		space();
		if (peek('}')) {
			at++;
			return members;
		}
		while (true) {
			space();
			if (!peek('"')) {
				throw error("a member name must be a string");
			}
			String name = string();
			space();
			expect(':');
			space();
			Object value = value();
			if (members.containsKey(name)) {
				throw new NonCanonicalException("the member \"" + name + "\" appears twice");
			}
			members.put(name, value);
			space();
			if (peek(',')) {
				at++;
				continue;
			}
			expect('}');
			return members;
		}
	}

	private List<Object> array() {
		List<Object> items = new ArrayList<>();
		at++;
		space();
		if (peek(']')) {
			at++;
			return items;
		}
		while (true) {
			space();
			items.add(value());
			space();
			if (peek(',')) {
				at++;
				continue;
			}
			expect(']');
			return items;
		}
	}

	private String string() {
		at++;
		StringBuilder out = new StringBuilder();
		while (true) {
			if (at >= text.length()) {
				throw error("a string is not closed");
			}
			char c = text.charAt(at++);
			if (c == '"') {
				break;
			}
			if (c < 0x20) {
				throw error("a control character inside a string");
			}
			if (c != '\\') {
				out.append(c);
				continue;
			}
			if (at >= text.length()) {
				throw error("a string is not closed");
			}
			char e = text.charAt(at++);
			switch (e) {
			case '"', '\\', '/' -> out.append(e);
			case 'b' -> out.append('\b');
			case 'f' -> out.append('\f');
			case 'n' -> out.append('\n');
			case 'r' -> out.append('\r');
			case 't' -> out.append('\t');
			case 'u' -> {
				if (at + 4 > text.length()) {
					throw error("a short \\u escape");
				}
				try {
					out.append((char) Integer.parseInt(text.substring(at, at + 4), 16));
				} catch (NumberFormatException bad) {
					throw error("a bad \\u escape");
				}
				at += 4;
			}
			default -> throw error("a bad escape \\" + e);
			}
		}
		String value = out.toString();
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (Character.isHighSurrogate(c) && i + 1 < value.length() && Character.isLowSurrogate(value.charAt(i + 1))) {
				i++;
			} else if (Character.isSurrogate(c)) {
				throw new NonCanonicalException("a string holds a lone surrogate");
			}
		}
		return value;
	}

	private BigDecimal number() {
		int start = at;
		if (peek('-')) {
			at++;
		}
		if (peek('0')) {
			at++;
		} else {
			digits();
		}
		if (peek('.')) {
			at++;
			digits();
		}
		if (peek('e') || peek('E')) {
			at++;
			if (peek('+') || peek('-')) {
				at++;
			}
			digits();
		}
		return new BigDecimal(text.substring(start, at));
	}

	private void digits() {
		int start = at;
		while (at < text.length() && text.charAt(at) >= '0' && text.charAt(at) <= '9') {
			at++;
		}
		if (at == start) {
			throw error("a digit is missing");
		}
	}

	private Object word(String word, Object value) {
		if (!text.startsWith(word, at)) {
			throw error("unexpected text");
		}
		at += word.length();
		return value;
	}

	private void space() {
		while (at < text.length() && " \t\n\r".indexOf(text.charAt(at)) >= 0) {
			at++;
		}
	}

	private boolean peek(char c) {
		return at < text.length() && text.charAt(at) == c;
	}

	private void expect(char c) {
		if (!peek(c)) {
			throw error("'" + c + "' expected");
		}
		at++;
	}

	private IllegalArgumentException error(String what) {
		return new IllegalArgumentException("not JSON at character " + at + ": " + what);
	}

	// ---- writing ----

	@SuppressWarnings("unchecked")
	private static void write(Object value, StringBuilder out) {
		if (value == null) {
			out.append("null");
		} else if (value instanceof Boolean b) {
			out.append(b.booleanValue());
		} else if (value instanceof String s) {
			quote(s, out);
		} else if (value instanceof BigDecimal n) {
			out.append(number(n));
		} else if (value instanceof List<?> list) {
			out.append('[');
			for (int i = 0; i < list.size(); i++) {
				if (i > 0) {
					out.append(',');
				}
				write(list.get(i), out);
			}
			out.append(']');
		} else {
			out.append('{');
			boolean first = true;
			for (Map.Entry<String, Object> member : ((Map<String, Object>) value).entrySet()) {
				if (!first) {
					out.append(',');
				}
				first = false;
				quote(member.getKey(), out);
				out.append(':');
				write(member.getValue(), out);
			}
			out.append('}');
		}
	}

	private static void quote(String s, StringBuilder out) {
		out.append('"');
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			switch (c) {
			case '"' -> out.append("\\\"");
			case '\\' -> out.append("\\\\");
			case '\b' -> out.append("\\b");
			case '\f' -> out.append("\\f");
			case '\n' -> out.append("\\n");
			case '\r' -> out.append("\\r");
			case '\t' -> out.append("\\t");
			default -> {
				if (c < 0x20) {
					out.append(String.format("\\u%04x", (int) c));
				} else {
					out.append(c);
				}
			}
			}
		}
		out.append('"');
	}

	/** A number as ECMAScript's Number.prototype.toString writes the nearest double. */
	static String number(BigDecimal value) {
		BigDecimal whole = value.stripTrailingZeros();
		if (whole.scale() <= 0 && whole.abs().compareTo(MAX_SAFE) > 0) {
			throw new NonCanonicalException("the integer " + value.toPlainString() + " is beyond ±2^53");
		}
		double d = value.doubleValue();
		if (Double.isInfinite(d)) {
			throw new NonCanonicalException("the number " + value + " does not fit in a double");
		}
		if (d == 0) {
			return "0";
		}
		// the shortest digits that read back as d (Double.toString since Java 19), then ECMAScript's layout
		BigDecimal shortest = new BigDecimal(Double.toString(Math.abs(d))).stripTrailingZeros();
		String digits = shortest.unscaledValue().toString();
		int k = digits.length();
		int n = k - shortest.scale();
		StringBuilder out = new StringBuilder(d < 0 ? "-" : "");
		if (k <= n && n <= 21) {
			out.append(digits).append("0".repeat(n - k));
		} else if (0 < n && n <= 21) {
			out.append(digits, 0, n).append('.').append(digits.substring(n));
		} else if (-6 < n && n <= 0) {
			out.append("0.").append("0".repeat(-n)).append(digits);
		} else {
			out.append(digits.charAt(0));
			if (k > 1) {
				out.append('.').append(digits.substring(1));
			}
			int e = n - 1;
			out.append('e').append(e < 0 ? '-' : '+').append(Math.abs(e));
		}
		return out.toString();
	}

}
