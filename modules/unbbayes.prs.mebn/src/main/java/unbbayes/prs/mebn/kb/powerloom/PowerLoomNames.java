package unbbayes.prs.mebn.kb.powerloom;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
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

	/** A character in the form that {@link #withCodes(String)} gives it. */
	private static final Pattern CODE = Pattern.compile("~[uU]([0-9a-fA-F]{4})~");

	/** A whole number with 10 digits or more, as group 1; or a string, a barred name or a comment, which can have one inside. */
	private static final Pattern LONG_WHOLE = Pattern.compile("\"[^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+\"|\\|[^|\\\\]*+(?:\\\\.[^|\\\\]*+)*+\\||;[^\\n]*+"
			+ "|(?<![^\\s()])([-+]?\\d{10,}+)(?![^\\s()])", Pattern.DOTALL);

	/** A string, a barred name or a comment; or, as group 1, a bare word that follows a space in a command. */
	private static final Pattern STRING_OR_ARGUMENT = Pattern.compile("\"[^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+\""
			+ "|\\|[^|\\\\]*+(?:\\\\.[^|\\\\]*+)*+\\||;[^\\n]*+|(?<=\\s)([A-Za-z][A-Za-z-]*+)(?=[\\s)])");

	/**
	 * Words that lose an observation without a word as the name of a state or of an instance (#5064): PowerLoom turns Class into
	 * Concept, doesn't find Null again, and takes the name of a module of its own for the module. It doesn't tell capitals apart.
	 */
	private static final Set<String> OTHER_WORDS = Set.of("CLASS", "NULL", "COMMON-LISP", "CYC-FRAME-ONTOLOGY", "IDL-THEORY",
			"IDL-USER-THEORY", "KIF-FRAME-ONTOLOGY", "LOGIC", "LOOM-API", "PL-ANONYMOUS", "PL-KERNEL-KB", "PL-USER", "PLI",
			"ROOT-MODULE", "STELLA");

	/**
	 * PowerLoom's operators. An instance or a state of such a name takes the operator away: with one called not, no false
	 * observation was accepted (#5064). A file's own operators, which follow a parenthesis, must stay.
	 */
	private static final Set<String> OPERATORS = Set.of("AND", "EXISTS", "FORALL", "NOT", "OR");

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
		if (name == null) {
			return null;
		}
		name = withCodes(CODE.matcher(name).replaceAll("~U007E~U$1~")); // a name that has such a code itself
		if (isPlainSymbol(name)) {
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
	 * The name of a state or of an instance as a symbol: like {@link #symbol(String)}, but a word that would be lost, such as Class, gets
	 * another form, which reads back as the word. Its first letter is a code, in capitals so that Class and CLASS stay one name, as other names do.
	 *
	 * @param name a state or instance name; null is returned as null
	 * @return the name, safe to concatenate into a command
	 */
	public static String value(String name) {
		if (name != null && (OTHER_WORDS.contains(name.toUpperCase(Locale.ROOT))
				|| OPERATORS.contains(name.toUpperCase(Locale.ROOT)))) {
			return String.format("~U%04X~%s", (int) Character.toUpperCase(name.charAt(0)), name.substring(1));
		}
		return symbol(name);
	}

	/**
	 * Gives Class, Null and the other such words their other form where a file has them bare as an argument or a value of an assertion, typed by
	 * hand or saved before (#5064). PowerLoom had saved Class as Concept. The module's header before the first assertion stays.
	 *
	 * @param text a file of assertions
	 * @param conceptIsClass whether a bare Concept stands for Class, because the model has the name Class and no name Concept
	 * @param spellings where an operator's name is put as the file has it, by the name in small letters, to be read back so
	 * @return the text, so that each name is the one that a command gives it
	 */
	static String withOtherWords(String text, boolean conceptIsClass, Map<String, String> spellings) {
		int first = text.toUpperCase(Locale.ROOT).indexOf("(ASSERT");
		if (first < 0) {
			return text;
		}
		Matcher found = STRING_OR_ARGUMENT.matcher(text.substring(first));
		StringBuffer changed = new StringBuffer(text.substring(0, first));
		while (found.find()) {
			String word = found.group(1) == null ? "" : found.group(1).toUpperCase(Locale.ROOT);
			String instead = OTHER_WORDS.contains(word) || OPERATORS.contains(word) && !followsParenthesis(changed, found, text, first)
					? value(found.group())
					: word.equals("CONCEPT") && conceptIsClass ? value("Class") : found.group();
			if (OPERATORS.contains(word) && !instead.equals(found.group())) {
				spellings.putIfAbsent(word.toLowerCase(Locale.ROOT), found.group());
			}
			found.appendReplacement(changed, Matcher.quoteReplacement(instead));
		}
		return found.appendTail(changed).toString();
	}

	/** A line up to where its comment starts: a ; that is not in a string or between bars. */
	private static final Pattern UP_TO_COMMENT = Pattern.compile("(?:\"(?:\\\\.|[^\"\\\\])*\"|\\|(?:\\\\.|[^|\\\\])*\\||[^;\"|])*+;");

	/** @return whether only spaces and comments are between the match and an opening parenthesis: the word is then an operator */
	private static boolean followsParenthesis(StringBuffer changed, Matcher found, String text, int first) {
		int before = first + found.start() - 1;
		while (before >= 0) {
			if (Character.isWhitespace(text.charAt(before))) {
				before--;
				continue;
			}
			Matcher comment = UP_TO_COMMENT.matcher(text).region(text.lastIndexOf('\n', before) + 1, before + 1);
			if (!comment.lookingAt()) {
				break;
			}
			before = comment.end() - 2; // what is before the comment
		}
		return before >= 0 && text.charAt(before) == '(';
	}

	/**
	 * A number in a PowerLoom command (#2595). It reads back as the same number.
	 *
	 * @param value a finite number
	 * @return {@code 30}, {@code 28.4} or {@code 2.147483648E9}: PowerLoom needs a point from there on, and for -2147483648
	 */
	static String number(double value) {
		return isReadWithoutPoint(value) ? Integer.toString((int) value) : Double.toString(value);
	}

	/** @return whether PowerLoom reads a whole number without a point: it stops at more than 32 bits, and loses the lowest one without a word */
	private static boolean isReadWithoutPoint(double value) {
		return value == (int) value && value != Integer.MIN_VALUE;
	}

	/**
	 * Gives a decimal point to each whole number that PowerLoom can't read, so that one line with 3000000000 doesn't stop the load of
	 * a whole file (#2595).
	 */
	static String withPoints(String text) {
		Matcher found = LONG_WHOLE.matcher(text);
		StringBuffer changed = new StringBuffer(text.length() + 16);
		while (found.find()) {
			String number = found.group(1);
			boolean tooLong = number != null && !isReadWithoutPoint(Double.parseDouble(number));
			found.appendReplacement(changed, Matcher.quoteReplacement(tooLong ? number + ".0" : found.group()));
		}
		return found.appendTail(changed).toString();
	}

	/**
	 * Writes the characters that PowerLoom can't save. It saves one byte for each character, so the first letter of the Polish
	 * town Lodz became an A, and Chinese names became signs (#3498). A code such as ~U0141~ is the same bare and between bars.
	 *
	 * @param text a name, or a whole file
	 * @return the text with a code for each character after the first 256
	 */
	static String withCodes(String text) {
		StringBuilder coded = null;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c > 0xFF && coded == null) {
				coded = new StringBuilder(text.length() + 16).append(text, 0, i);
			}
			if (c > 0xFF) {
				coded.append(String.format("~U%04X~", (int) c));
			} else if (coded != null) {
				coded.append(c);
			}
		}
		return coded == null ? text : coded.toString();
	}

	private static String withoutCodes(String name) {
		if (name.indexOf('~') < 0) {
			return name;
		}
		Matcher code = CODE.matcher(name);
		StringBuffer text = new StringBuffer();
		while (code.find()) {
			code.appendReplacement(text, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(code.group(1), 16))));
		}
		return code.appendTail(text).toString();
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
	 * What PowerLoom makes of a plain name: it writes the letters a to z in capitals, and no others.
	 *
	 * @param name a name for which {@link #isPlainSymbol(String)} is true
	 * @return the name as PowerLoom has it
	 */
	static String inCapitals(String name) {
		StringBuilder capitals = new StringBuilder(name.length());
		for (char c : name.toCharArray()) {
			capitals.append(c >= 'a' && c <= 'z' ? (char) (c - 'a' + 'A') : c);
		}
		return capitals.toString();
	}

	/**
	 * Reads the names in an answer of PowerLoom, such as {@code ((|ST 5| FREIGHTER) (ST1 CRUISER))}. Brackets and white space end
	 * a name, but between bars they belong to it (#3498).
	 *
	 * @param printed an answer as PLI prints it
	 * @return its names in order, without their bars; the brackets are left out
	 */
	static List<String> allFromPowerLoom(String printed) {
		List<String> names = new ArrayList<String>();
		StringBuilder name = new StringBuilder();
		boolean barred = false;
		for (int i = 0; i < printed.length(); i++) {
			char c = printed.charAt(i);
			if (!barred && (c == '(' || c == ')' || Character.isWhitespace(c))) {
				if (name.length() > 0) {
					names.add(fromPowerLoom(name.toString()));
					name.setLength(0);
				}
				continue;
			}
			name.append(c);
			if (barred && c == '\\' && i + 1 < printed.length()) {
				name.append(printed.charAt(++i));
			} else if (c == '|') {
				barred = !barred;
			}
		}
		if (name.length() > 0) {
			names.add(fromPowerLoom(name.toString()));
		}
		return names;
	}

	/**
	 * Reads back a name PowerLoom printed in a result. A barred name, alone or after its module path
	 * ({@code /PL-KERNEL-KB/PL-USER/.../|bob smith|}), gives the name between the bars, unescaped. Anything
	 * else is returned unchanged, so plain names are handled as they were before. A code such as ~U0141~ gives its character.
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
			return withoutCodes(printed);
		}
		StringBuilder name = new StringBuilder();
		for (int i = open + 1; i < printed.length() - 1; i++) {
			char c = printed.charAt(i);
			if (c == '\\' && i + 1 < printed.length() - 1) {
				c = printed.charAt(++i);
			}
			name.append(c);
		}
		return withoutCodes(name.toString());
	}
}
