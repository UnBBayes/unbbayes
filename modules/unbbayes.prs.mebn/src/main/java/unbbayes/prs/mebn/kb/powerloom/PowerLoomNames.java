package unbbayes.prs.mebn.kb.powerloom;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Writes the names of a MEBN model and of its findings into PowerLoom commands, so that a name can never
 * break a command or change its meaning (#342).
 * <p>
 * {@link PowerLoomKB} builds its commands by concatenating names. PowerLoom reads a command with the STELLA
 * reader, where some characters have a meaning of their own: with a bare name, {@code a#b} is read as
 * {@code a}, {@code a,b} as three arguments, {@code a/b} as the name {@code b} in module {@code a},
 * {@code a;b} starts a comment, and a space or a parenthesis ends the name and lets the rest be read as
 * more of the command ({@code x) (Person y} asserts two facts instead of one).
 * <p>
 * STELLA escapes such a name by writing it between vertical bars ({@code |bob smith|}), with {@code |} and
 * {@code \} escaped by a backslash inside the bars. A barred name keeps its case, while a bare name is
 * upper-cased in the case-insensitive modules {@link PowerLoomKB} uses. So this class bars only the names
 * that need it: a plain name ({@link #isPlainSymbol(String)}) is written exactly as before, and existing
 * models, files and queries behave as they did.
 * <p>
 * Variables ({@code ?x}) can't be barred ({@code ?|x y|} doesn't parse), so {@link #variable(String)} writes
 * an unusual ordinary-variable name in an encoded form instead. A variable only names a slot inside one
 * command, and results are read by position, so the encoding is never read back.
 */
public final class PowerLoomNames {

	/**
	 * A name PowerLoom reads unchanged as one symbol: letters (any script), digits and
	 * {@code _ - . * + ! ? = $ % ~ ^}, not starting with {@code ?} (a variable) and not a number.
	 * Checked against PowerLoom 1.0 as bundled.
	 */
	private static final Pattern PLAIN_SYMBOL = Pattern.compile("[\\p{L}\\p{N}_\\-.*+!=$%~^][\\p{L}\\p{N}_\\-.*+!?=$%~^]*");

	/** What the STELLA reader takes as a number rather than a symbol: {@code 123}, {@code -1.5}, {@code 2e3}. */
	private static final Pattern NUMBER = Pattern.compile("[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?");

	/** A variable name written as is after {@code ?}: letters, digits and underscores. */
	private static final Pattern PLAIN_VARIABLE = Pattern.compile("[\\p{L}\\p{N}_]+");

	/** Prefix of an encoded variable name. Plain variable names have no {@code -}, so they never clash. */
	static final String ENCODED_VARIABLE_PREFIX = "V-";

	private PowerLoomNames() {
		// static helpers only
	}

	/**
	 * @param name a name from the model or the findings
	 * @return true if PowerLoom reads the bare name as exactly one symbol, so {@link #symbol(String)}
	 *         leaves it as it is
	 */
	public static boolean isPlainSymbol(String name) {
		return name != null && PLAIN_SYMBOL.matcher(name).matches() && !NUMBER.matcher(name).matches();
	}

	/**
	 * The name as a symbol in a PowerLoom command: as is when plain, else between vertical bars with
	 * {@code |} and {@code \} escaped.
	 *
	 * @param name an entity, instance, type, node or state name; null is returned as null
	 * @return the name, safe to concatenate into a command
	 */
	public static String symbol(String name) {
		if (name == null || isPlainSymbol(name)) {
			return name;
		}
		StringBuilder quoted = new StringBuilder(name.length() + 2).append('|');
		for (int i = 0; i < name.length(); i++) {
			char c = name.charAt(i);
			if (c == '|' || c == '\\') {
				quoted.append('\\');
			}
			quoted.append(c);
		}
		return quoted.append('|').toString();
	}

	/**
	 * An ordinary variable as a PowerLoom variable: {@code ?} and the name when it is letters, digits and
	 * underscores, else {@code ?V-} and the hexadecimal UTF-8 bytes of the name. The same name always gives
	 * the same variable, and two names never give the same one.
	 *
	 * @param name an ordinary variable's name
	 * @return the variable, with its {@code ?}
	 */
	public static String variable(String name) {
		if (name != null && PLAIN_VARIABLE.matcher(name).matches()) {
			return "?" + name;
		}
		StringBuilder encoded = new StringBuilder("?").append(ENCODED_VARIABLE_PREFIX);
		for (byte b : String.valueOf(name).getBytes(StandardCharsets.UTF_8)) {
			encoded.append(String.format("%02X", b & 0xFF));
		}
		return encoded.toString();
	}

	/**
	 * Reads back a name PowerLoom printed in a result. A barred name, alone or after its module path
	 * ({@code /PL-KERNEL-KB/PL-USER/.../|bob smith|}), gives the name between the bars, unescaped. Anything
	 * else is returned unchanged, so plain names are handled as they were before.
	 *
	 * @param printed a name as PLI prints it; null is returned as null
	 * @return the original name if it was barred, else {@code printed}
	 */
	public static String fromPowerLoom(String printed) {
		if (printed == null) {
			return null;
		}
		int open = printed.indexOf('|');
		if (open < 0 || (open > 0 && printed.charAt(open - 1) != '/')
				|| printed.length() - open < 2 || printed.charAt(printed.length() - 1) != '|') {
			return printed;
		}
		StringBuilder name = new StringBuilder();
		for (int i = open + 1; i < printed.length() - 1; i++) {
			char c = printed.charAt(i);
			if (c == '\\' && i + 1 < printed.length() - 1) {
				c = printed.charAt(++i);
			}
			name.append(c);
		}
		return name.toString();
	}
}
