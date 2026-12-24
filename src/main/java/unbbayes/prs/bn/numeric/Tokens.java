package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Splits a text of the language into names, numbers and symbols. White space and {@code //} comments are free. */
final class Tokens {

	enum Kind {
		NAME, QUOTED, NUMBER, SYMBOL, END
	}

	static final class Token {
		final Kind kind;
		final String text;
		final int position;

		Token(Kind kind, String text, int position) {
			this.kind = kind;
			this.text = text;
			this.position = position;
		}

		/** @return whether it is this keyword or symbol; a name in back-quotes is neither */
		boolean is(String wanted) {
			return kind != Kind.QUOTED && kind != Kind.END && text.equals(wanted);
		}
	}

	/** Names of the language, which need back-quotes to be the name of a node or a state. */
	private static final Set<String> KEYWORDS = new HashSet<String>(Arrays.asList("lpd2", "let", "case", "else", "normalize", "rest",
			"noisy_or", "noisy_max", "leak", "for", "where", "in", "bins", "and", "or", "not", "true", "false", "any", "all",
			"parent_count", "inf"));

	private Tokens() {
	}

	static boolean isKeyword(String name) {
		return KEYWORDS.contains(name);
	}

	/** @return the name as it is written: in back-quotes unless it is a simple one */
	static String quoted(String name) {
		boolean simple = !name.isEmpty() && Character.isLetter(name.charAt(0)) && !isKeyword(name)
				&& name.chars().allMatch(c -> Character.isLetterOrDigit(c) || c == '_');
		if (simple) {
			return name;
		}
		if (name.isEmpty() || name.indexOf('`') >= 0) {
			throw new NumericModelException("The name \"" + name + "\" can't be written in a distribution: it "
					+ (name.isEmpty() ? "is empty." : "has a back-quote."));
		}
		return "`" + name + "`";
	}

	/** @return a state as it is written; true and false are states too, without quotes */
	static String state(String state) {
		return state.equals("true") || state.equals("false") ? state : quoted(state);
	}

	static List<Token> split(String text) {
		List<Token> tokens = new ArrayList<Token>();
		int i = 0;
		while (i < text.length()) {
			char c = text.charAt(i);
			int start = i;
			if (Character.isWhitespace(c)) {
				i++;
			} else if (text.startsWith("//", i)) {
				while (i < text.length() && text.charAt(i) != '\n') {
					i++;
				}
			} else if (Character.isLetter(c)) {
				while (i < text.length() && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '_')) {
					i++;
				}
				tokens.add(new Token(Kind.NAME, text.substring(start, i), start));
			} else if (c == '`') {
				int end = text.indexOf('`', i + 1);
				if (end < 0) {
					throw fail(text, "The name after this back-quote has no closing one", start);
				}
				if (end == i + 1) {
					throw fail(text, "There is no name between these back-quotes", start);
				}
				tokens.add(new Token(Kind.QUOTED, text.substring(i + 1, end), start));
				i = end + 1;
			} else if (isDigit(c)) {
				i = endOfNumber(text, i);
				if (i < text.length() && (Character.isLetter(text.charAt(i)) || text.charAt(i) == '_')) {
					throw fail(text, "A name can't start with a digit; write it in back-quotes", start);
				}
				tokens.add(new Token(Kind.NUMBER, text.substring(start, i), start));
			} else {
				String symbol = Arrays.stream(new String[] { "->", "..", "<=", ">=", "!=", "(", ")", "[", "]", "{", "}", ",", ";", ":",
						"+", "-", "*", "/", "<", ">", "=", "~" }).filter(s -> text.startsWith(s, start)).findFirst()
						.orElseThrow(() -> fail(text, "This character has no meaning here: " + c, start));
				tokens.add(new Token(Kind.SYMBOL, symbol, start));
				i += symbol.length();
			}
		}
		tokens.add(new Token(Kind.END, "the end of the text", text.length()));
		return tokens;
	}

	/** Reads 12, 1.5, 2e-3. In 0..200 the number is 0: a point needs a digit after it. */
	private static int endOfNumber(String text, int from) {
		int i = digits(text, from);
		if (i + 1 < text.length() && text.charAt(i) == '.' && isDigit(text.charAt(i + 1))) {
			i = digits(text, i + 1);
		}
		if (i < text.length() && (text.charAt(i) == 'e' || text.charAt(i) == 'E')) {
			int power = i + 1 < text.length() && (text.charAt(i + 1) == '-' || text.charAt(i + 1) == '+') ? i + 2 : i + 1;
			if (power < text.length() && isDigit(text.charAt(power))) {
				i = digits(text, power);
			}
		}
		return i;
	}

	private static int digits(String text, int i) {
		int end = i;
		while (end < text.length() && isDigit(text.charAt(end))) {
			end++;
		}
		return end;
	}

	private static boolean isDigit(char c) {
		return c >= '0' && c <= '9';
	}

	/** @return an error that says where in the text the problem is */
	static NumericModelException fail(String text, String message, int position) {
		String before = text.substring(0, position);
		int line = 1 + (int) before.chars().filter(c -> c == '\n').count();
		return new NumericModelException(
				message + " (line " + line + ", column " + (position - before.lastIndexOf('\n')) + ").", position);
	}
}
