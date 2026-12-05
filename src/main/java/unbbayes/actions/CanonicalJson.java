package unbbayes.actions;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The canonical text of a JSON value (issue #613, phase 0 of the web platform design): the
 * same value always gives the same text, so an action and its arguments can be compared,
 * hashed, logged and replayed byte for byte.
 * <p>
 * The rules: no white space; object keys sorted by their UTF-16 code units; arrays keep
 * their order; strings are escaped as {@link JSONObject#quote(String)} does; a number with no
 * fraction is written as an integer ({@code 2.0} and {@code 2} are both {@code 2}, and
 * {@code -0} is {@code 0}); other numbers use the shortest plain decimal that reads back as
 * the same double. NaN and infinity are not JSON and are refused.
 */
public final class CanonicalJson {

	private CanonicalJson() {
	}

	/**
	 * The canonical text of {@code value}.
	 *
	 * @param value a {@link JSONObject}, {@link JSONArray}, String, Boolean, Number,
	 *              {@link JSONObject#NULL} or null
	 * @throws IllegalArgumentException for NaN, infinity or a type JSON cannot hold
	 */
	public static String of(Object value) {
		StringBuilder out = new StringBuilder();
		write(out, value);
		return out.toString();
	}

	/** The canonical text of an action call: {@code {"action":name,"args":{...}}}. */
	public static String call(String action, JSONObject args) {
		return of(new JSONObject().put("action", action).put("args", args == null ? new JSONObject() : args));
	}

	private static void write(StringBuilder out, Object value) {
		if (value == null || value == JSONObject.NULL) {
			out.append("null");
		} else if (value instanceof JSONObject) {
			JSONObject object = (JSONObject) value;
			List<String> keys = new ArrayList<String>(object.keySet());
			Collections.sort(keys);
			out.append('{');
			for (int i = 0; i < keys.size(); i++) {
				if (i > 0) {
					out.append(',');
				}
				out.append(JSONObject.quote(keys.get(i))).append(':');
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
			out.append(JSONObject.quote((String) value));
		} else if (value instanceof Boolean) {
			out.append(value.toString());
		} else if (value instanceof Number) {
			out.append(number((Number) value));
		} else {
			throw new IllegalArgumentException("not a JSON value: " + value.getClass().getName());
		}
	}

	private static String number(Number number) {
		BigDecimal decimal;
		if (number instanceof BigDecimal) {
			decimal = (BigDecimal) number;
		} else if (number instanceof Double || number instanceof Float) {
			double d = number.doubleValue();
			if (Double.isNaN(d) || Double.isInfinite(d)) {
				throw new IllegalArgumentException("not a JSON number: " + d);
			}
			// the shortest text that reads back as the same double
			decimal = new BigDecimal(Double.toString(d));
		} else if (number instanceof java.math.BigInteger) {
			decimal = new BigDecimal((java.math.BigInteger) number);
		} else {
			decimal = BigDecimal.valueOf(number.longValue());
		}
		if (decimal.signum() == 0) {
			return "0";
		}
		decimal = decimal.stripTrailingZeros();
		return decimal.scale() <= 0 ? decimal.toBigInteger().toString() : decimal.toPlainString();
	}
}
