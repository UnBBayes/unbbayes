package unbbayes.prs.mebn.compiler.lpd;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregate;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregated;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Application;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Argument;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Arm;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Bin;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Bins;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Block;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Case;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Cause;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Compare;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Comparison;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Entry;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Holds;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Let;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ListLiteral;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Noisy;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ParentCount;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Row;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Script;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Truth;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Value;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Node;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NumberLiteral;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;

/**
 * Turns an LPD 2 script into its {@link Lpd2Tree}, or into the list of its errors (#3162). The language is the one of
 * {@code docs/design/lpd2.md}, whose "Grammar" section this class follows rule by rule. It reads the text only: whether a name exists,
 * and whether a value has the right type, needs the model.
 *
 * <p>Three choices the grammar leaves open:</p>
 * <ul>
 * <li>After the ":" of a set, {@code any}, {@code all} and {@code count} read a condition, and the other aggregates a value.</li>
 * <li>Named arguments and lists are read only where a distribution can be: they are what tells it from a function.</li>
 * <li>A number is digits with at most one point, as in today's scripts.</li>
 * </ul>
 *
 * <p>After an error the parser goes on at the next definition, arm, entry, cause, bin or argument, so one call finds the errors of
 * separate places.</p>
 *
 * <p>A parser is used once; the static methods are safe from any thread.</p>
 */
public final class Lpd2Parser {

	/** What {@link Lpd2Parser#parse(String)} found: a script, or errors. */
	public static final class Result {
		private final Script script;
		private final List<LpdDiagnostic> errors;

		Result(Script script, List<LpdDiagnostic> errors) {
			this.script = script;
			this.errors = Collections.unmodifiableList(errors);
		}

		/** @return the tree, or null if there are errors */
		public Script getScript() {
			return script;
		}

		/** @return the errors, in the order of the text; empty if the script parses */
		public List<LpdDiagnostic> getErrors() {
			return errors;
		}
	}

	private enum Type {
		/** a name or a keyword */
		WORD,
		/** a name in back-quotes, or one that should have them; it is never a keyword, and its text is without the quotes */
		QUOTED, NUMBER, SYMBOL, END
	}

	private static final class Token {
		final Type type;
		final String text;
		final int start;
		final int end;
		/** how many brackets are open around it; a bracket counts as inside itself */
		int depth;
		/** for "(", the index of the token after its ")"; 0 if it has none */
		int after;

		Token(Type type, String text, int start, int end) {
			this.type = type;
			this.text = text;
			this.start = start;
			this.end = end;
		}

		boolean is(String wordOrSymbol) {
			return (type == Type.WORD || type == Type.SYMBOL) && text.equals(wordOrSymbol);
		}

		boolean isOneOf(String... wordsOrSymbols) {
			for (String each : wordsOrSymbols) {
				if (is(each)) {
					return true;
				}
			}
			return false;
		}
	}

	/** Leaves the part of the script that has an error, which is already in the list. */
	private static final class Bail extends Exception {
		private static final long serialVersionUID = 1L;

		Bail() {
			super(null, null, false, false);
		}
	}

	/** Reads one item of a list. */
	private interface Item<T> {
		T read() throws Bail;
	}

	/** The first word of every script in LPD 2. */
	public static final String MARKER = "lpd2";
	/** The words that need back-quotes to be a name. The aggregates that give a value are not among them. */
	private static final Set<String> KEYWORDS = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList("let", "case", "else", "normalize", "rest", "noisy_or",
			"noisy_max", "for", "where", "in", "bins", "any", "all", "and", "or", "not", "true", "false", "parent_count")));
	private static final String[] TWO_CHARACTERS = { "->", "..", "!=", "<=", ">=" };

	private final String source;
	private final List<Token> tokens;
	private final List<LpdDiagnostic> errors = new ArrayList<LpdDiagnostic>();
	private int at;

	private Lpd2Parser(String source) {
		this.source = source;
		this.tokens = tokens(source);
		for (Token t : tokens) {
			if (t.type == Type.QUOTED && source.charAt(t.start) != '`') {
				String quoted = "`" + t.text + "`";
				errors.add(LpdDiagnostic.at(source, Code.NAME_NEEDS_QUOTES, t.start, t.end, "NameNeedsQuotes", t.text, quoted).withFix(quoted));
			}
		}
		nest();
	}

	/**
	 * @param script a script, or null
	 * @return whether it starts with the {@code lpd2} marker, after comments and white space; the others are today's scripts
	 */
	public static boolean isLpd2(String script) {
		return script != null && tokens(script).get(0).is(MARKER);
	}

	/**
	 * @param script the script, with its marker; null is the same as an empty one
	 * @return its tree, or its errors
	 */
	public static Result parse(String script) {
		Lpd2Parser parser = new Lpd2Parser(script == null ? "" : script);
		Script tree = parser.script();
		Collections.sort(parser.errors, new Comparator<LpdDiagnostic>() {
			@Override
			public int compare(LpdDiagnostic a, LpdDiagnostic b) {
				return Integer.compare(a.getStart(), b.getStart()); // a missing "else" is found late but points at its "case"
			}
		});
		return new Result(parser.errors.isEmpty() ? tree : null, parser.errors);
	}

	/** @return the words that need back-quotes to be a name, such as {@code case}; an editor gives them a colour. The marker isn't one */
	public static Set<String> getKeywords() {
		return KEYWORDS;
	}

	/** @return whether the name can be written without back-quotes */
	static boolean isSimpleName(String name) {
		if (name.isEmpty() || !isLetter(name.charAt(0)) || KEYWORDS.contains(name)) {
			return false;
		}
		return endOfWord(name, 0) == name.length();
	}

	// ---- the text as tokens

	private static List<Token> tokens(String s) {
		return tokens(s, new ArrayList<int[]>());
	}

	/** @param comments gets the start and end of each comment */
	private static List<Token> tokens(String s, List<int[]> comments) {
		List<Token> out = new ArrayList<Token>();
		int i = 0;
		while (i < s.length()) {
			char c = s.charAt(i);
			int from = i;
			if (Character.isWhitespace(c)) {
				i++;
			} else if (s.startsWith("//", i)) {
				i = endOfLine(s, i);
				comments.add(new int[] { from, i });
			} else if (isLetter(c) || Character.isLetter(c)) {
				int simple = endOfWord(s, i);
				while (i < s.length() && Character.isUnicodeIdentifierPart(s.charAt(i))) {
					i++;
				}
				// a name with an accent has an error of its own, and is a name for the rest of the parser
				out.add(new Token(i > simple ? Type.QUOTED : Type.WORD, s.substring(from, i), from, i));
			} else if (isDigit(s, i) || c == '.' && isDigit(s, i + 1)) {
				i = endOfDigits(s, i);
				if (i < s.length() && s.charAt(i) == '.' && !s.startsWith("..", i)) { // "0..200" is a range
					i = endOfDigits(s, i + 1);
				}
				out.add(new Token(Type.NUMBER, s.substring(from, i), from, i));
			} else if (c == '`' && s.indexOf('`', i + 1) > i + 1 && s.indexOf('`', i + 1) < endOfLine(s, i)) {
				i = s.indexOf('`', i + 1) + 1;
				out.add(new Token(Type.QUOTED, s.substring(from + 1, i - 1), from, i));
			} else {
				i++;
				for (String symbol : TWO_CHARACTERS) {
					if (s.startsWith(symbol, from)) {
						i = from + 2;
					}
				}
				out.add(new Token(Type.SYMBOL, s.substring(from, i), from, i));
			}
		}
		out.add(new Token(Type.END, "", s.length(), s.length()));
		return out;
	}

	/** @return the start and end of each name, keyword and number, in the order of the text; formatting a script changes none of them */
	static List<int[]> words(String script) {
		List<int[]> out = new ArrayList<int[]>();
		for (Token token : tokens(script)) {
			if (token.type == Type.WORD || token.type == Type.QUOTED || token.type == Type.NUMBER) {
				out.add(new int[] { token.start, token.end });
			}
		}
		return out;
	}

	/** @return the start and end of each comment, without its line break, in the order of the text */
	static List<int[]> comments(String script) {
		List<int[]> out = new ArrayList<int[]>();
		tokens(script, out);
		return out;
	}

	private static int endOfLine(String s, int i) {
		while (i < s.length() && s.charAt(i) != '\n' && s.charAt(i) != '\r') {
			i++;
		}
		return i;
	}

	private static int endOfWord(String s, int i) {
		while (i < s.length() && (isLetter(s.charAt(i)) || isDigit(s, i))) {
			i++;
		}
		return i;
	}

	private static int endOfDigits(String s, int i) {
		while (isDigit(s, i)) {
			i++;
		}
		return i;
	}

	private static boolean isLetter(char c) {
		return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
	}

	private static boolean isDigit(String s, int i) {
		return i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9';
	}

	/**
	 * Gives every token its depth, and every "(" the place after its ")". A bracket that is never closed ends where the text shows that it
	 * should have: at the closing bracket of an outer one, at a ";" (only between arms and after definitions) or at a "->" (only in arms and
	 * causes). So a forgotten bracket spoils its own arm and not the rest of the script.
	 */
	private void nest() {
		Deque<Integer> open = new ArrayDeque<Integer>();
		for (int i = 0; i < tokens.size(); i++) {
			Token t = tokens.get(i);
			if (t.isOneOf("(", "[", "{")) {
				open.push(i);
			} else if (t.is(";")) {
				closeUntil(open, "case");
			} else if (t.is("->")) {
				for (int bracket : open) {
					if (bracket > 0 && tokens.get(bracket - 1).isOneOf("case", "noisy_or", "noisy_max")) {
						closeUntil(open, "case", "noisy_or", "noisy_max");
						break;
					}
				}
			}
			t.depth = open.size();
			if (t.isOneOf(")", "]", "}")) {
				String opening = t.is(")") ? "(" : t.is("]") ? "[" : "{";
				int popped = 0;
				boolean found = false;
				for (int bracket : open) {
					popped++;
					found = tokens.get(bracket).is(opening);
					if (found || tokens.get(bracket).is("{")) {
						break;
					}
				}
				if (!found) {
					t.depth++; // it closes nothing, so it must not end the part it is in
					continue;
				}
				for (; popped > 1; popped--) {
					open.pop();
				}
				t.depth = open.size();
				tokens.get(open.pop()).after = i + 1;
			}
		}
	}

	/** Closes the brackets up to a "{" that follows one of the words, or all if there is none. */
	private void closeUntil(Deque<Integer> open, String... words) {
		while (!open.isEmpty()) {
			int bracket = open.peek();
			if (bracket > 0 && tokens.get(bracket).is("{") && tokens.get(bracket - 1).isOneOf(words)) {
				return;
			}
			open.pop();
		}
	}

	private Token look() {
		return tokens.get(at);
	}

	/** @return the token after the one being looked at, or the end */
	private Token lookNext() {
		return tokens.get(Math.min(at + 1, tokens.size() - 1));
	}

	private Token next() {
		Token t = look();
		if (t.type != Type.END) {
			at++;
		}
		return t;
	}

	/** @return the end of the last token read */
	private int end() {
		return at == 0 ? 0 : tokens.get(at - 1).end;
	}

	private boolean is(String wordOrSymbol) {
		return look().is(wordOrSymbol);
	}

	/** Reads the word or symbol if it is next. */
	private boolean accept(String wordOrSymbol) {
		boolean found = is(wordOrSymbol);
		if (found) {
			next();
		}
		return found;
	}

	private Token need(String wordOrSymbol) throws Bail {
		if (!is(wordOrSymbol)) {
			throw expected("'" + wordOrSymbol + "'");
		}
		return next();
	}

	private boolean isName() {
		return look().type == Type.QUOTED || look().type == Type.WORD && !KEYWORDS.contains(look().text);
	}

	private String name() throws Bail {
		if (!isName()) {
			throw expected(text(look().type == Type.WORD ? "ANameInQuotes" : "AName"));
		}
		return next().text;
	}

	private boolean isTruth() {
		return look().isOneOf("true", "false");
	}

	// ---- errors

	private static String text(String key) {
		return LpdDiagnostic.text(key);
	}

	private static String either(String a, String b) {
		return "'" + a + "' " + text("Or") + " '" + b + "'";
	}

	/** Records that the grammar needs something else at the token being looked at. */
	private Bail expected(String what) {
		Token found = look();
		String was = found.type == Type.END ? text("EndOfScript") : "'" + source.substring(found.start, found.end) + "'";
		if (errors.isEmpty() || errors.get(errors.size() - 1).getStart() != found.start) {
			errors.add(LpdDiagnostic.expected(source, found.start, found.end, what, was, false));
		}
		return new Bail();
	}

	/**
	 * Skips the rest of a part that has an error: to one of the words or symbols at the given depth, or else to the bracket that closes that
	 * depth or to the end of the script.
	 */
	private void skip(int depth, String... stops) {
		while (look().type != Type.END && look().depth >= depth) {
			if (look().depth == depth && (look().isOneOf(")", "]", "}") || look().isOneOf(stops))) {
				return;
			}
			next();
		}
	}

	/** Reads "{", "[" or "(", the items up to the bracket that closes it, and that bracket. */
	private <T> List<T> list(String open, String separator, String close, Item<T> item) throws Bail {
		need(open);
		int depth = tokens.get(at - 1).depth;
		boolean arms = separator.equals(";");
		List<T> out = new ArrayList<T>();
		do {
			if (arms && !out.isEmpty() && is(close)) {
				break; // a ";" after the last arm
			}
			try {
				out.add(item.read());
				if (!is(separator) && !is(close)) {
					throw expected(either(separator, close));
				}
			} catch (Bail e) {
				out.add(null);
				skip(depth, separator, arms ? "else" : separator);
				if (look().depth != depth || !look().isOneOf(separator, close, "else")) {
					throw e;
				}
			}
		} while (accept(separator) || is("else"));
		need(close);
		return out;
	}

	// ---- the grammar

	private Script script() {
		int start = look().start;
		Block body = null;
		try {
			need(MARKER);
			body = block();
			if (look().type != Type.END) {
				expected(text("EndOfScript"));
			}
		} catch (Bail e) {
			// the error is in the list
		}
		return new Script(start, end(), body);
	}

	private Block block() throws Bail {
		int start = look().start;
		int depth = look().is("{") ? look().depth - 1 : look().depth;
		List<Let> lets = new ArrayList<Let>();
		while (is("let")) {
			int from = next().start;
			try {
				String name = name();
				need("=");
				Expression value = expression();
				need(";");
				lets.add(new Let(from, end(), name, value));
			} catch (Bail e) {
				if (is("case") && !lookNext().is("{")) {
					next(); // meant as a name
				}
				skip(depth, ";", "let", "case");
				if (!accept(";") && !look().isOneOf("let", "case")) {
					throw e;
				}
			}
		}
		Body distribution = distribution();
		return new Block(start, end(), lets, distribution);
	}

	private Body distribution() throws Bail {
		int start = look().start;
		if (is("case")) {
			return cases();
		}
		if (is("{")) {
			return row(start, false);
		}
		if (accept("normalize")) {
			return row(start, true);
		}
		if (look().isOneOf("noisy_or", "noisy_max")) {
			return noisy();
		}
		if (accept("bins")) {
			List<Bin> bins = list("{", ",", "}", this::bin);
			return new Bins(start, end(), bins);
		}
		if (look().type == Type.WORD && !isName() && !isTruth() && !is("parent_count")) {
			throw expected(text("ADistribution"));
		}
		Expression value = sum(true);
		return new Value(start, end(), value);
	}

	private Case cases() throws Bail {
		Token first = next();
		List<Arm> arms = new ArrayList<Arm>();
		Block[] otherwise = new Block[1];
		boolean[] hasElse = new boolean[1];
		list("{", ";", "}", () -> {
			if (hasElse[0]) {
				Bail afterElse = expected("'}'");
				next();
				throw afterElse;
			}
			if (accept("else")) {
				hasElse[0] = true;
				need("->");
				otherwise[0] = block();
			} else {
				arms.add(arm());
			}
			return null;
		});
		if (!hasElse[0]) {
			errors.add(LpdDiagnostic.at(source, Code.MISSING_ELSE, first.start, first.end, "MissingElseInCase"));
		}
		return new Case(first.start, end(), arms, otherwise[0]);
	}

	private Arm arm() throws Bail {
		int start = look().start;
		Condition guard = guard();
		Block body = block();
		return new Arm(start, end(), guard, body);
	}

	/** Reads a condition and its "->". After an error in it, goes on after the "->", so that the errors on both sides are found. */
	private Condition guard() throws Bail {
		int depth = look().isOneOf("(", "[", "{") ? look().depth - 1 : look().depth;
		try {
			Condition guard = or();
			need("->");
			return guard;
		} catch (Bail e) {
			skip(depth, "->", ";", ",", "else");
			if (!accept("->")) {
				throw e;
			}
			return null;
		}
	}

	private Row row(int start, boolean normalized) throws Bail {
		List<Entry> entries = list("{", ",", "}", this::entry);
		return new Row(start, end(), normalized, entries);
	}

	private Entry entry() throws Bail {
		int start = look().start;
		if (accept("rest")) {
			return new Entry(start, end(), null, null);
		}
		String state = isTruth() ? next().text : name();
		need(":");
		Expression value = expression();
		return new Entry(start, end(), state, value);
	}

	private Noisy noisy() throws Bail {
		Token kind = next();
		boolean max = kind.is("noisy_max");
		Node[] leak = new Node[1];
		boolean[] hasLeak = new boolean[1];
		List<Cause> causes = new ArrayList<Cause>();
		list("{", ",", "}", () -> {
			if (hasLeak[0]) {
				causes.add(cause());
			} else {
				hasLeak[0] = true;
				need("leak");
				need(":");
				leak[0] = max ? row(look().start, false) : expression();
			}
			return null;
		});
		return new Noisy(kind.start, end(), max, leak[0], causes);
	}

	private Cause cause() throws Bail {
		int start = look().start;
		List<Variable> variables = Collections.emptyList();
		Condition where = null;
		if (accept("for")) {
			variables = variables();
			where = accept("where") ? or() : null;
			need(":");
		}
		Condition guard = guard();
		Node effect = is("{") ? row(look().start, false) : expression();
		return new Cause(start, end(), variables, where, guard, effect);
	}

	private Bin bin() throws Bail {
		int start = look().start;
		String low = limit();
		need("..");
		String high = limit();
		need(":");
		Expression probability = expression();
		return new Bin(start, end(), low, high, probability);
	}

	/** @return an end of a range, as written */
	private String limit() throws Bail {
		String sign = accept("-") ? "-" : "";
		if (look().type != Type.NUMBER && !is("inf")) {
			throw expected(text("ALimit"));
		}
		return sign + next().text;
	}

	private Condition or() throws Bail {
		int start = look().start;
		List<Condition> operands = new ArrayList<Condition>();
		do {
			operands.add(and());
		} while (accept("or"));
		return operands.size() == 1 ? operands.get(0) : new Or(start, end(), operands);
	}

	private Condition and() throws Bail {
		int start = look().start;
		List<Condition> operands = new ArrayList<Condition>();
		do {
			operands.add(not());
		} while (accept("and"));
		return operands.size() == 1 ? operands.get(0) : new And(start, end(), operands);
	}

	private Condition not() throws Bail {
		int start = look().start;
		if (accept("not")) {
			Condition operand = not();
			return new Not(start, end(), operand);
		}
		if (look().isOneOf("any", "all")) {
			Aggregate kind = aggregate(next());
			Lpd2Tree.Set set = set(kind);
			return new Quantified(start, end(), kind, set);
		}
		if (is("(") && !continuesValue(tokens.get(look().after))) {
			next();
			Condition inside = or();
			need(")");
			return inside;
		}
		if (isTruth() && !continuesValue(lookNext())) {
			return new Truth(start, look().end, next().text.equals("true"));
		}
		Expression left = expression();
		for (Comparison op : Comparison.values()) {
			if (accept(op.symbol)) {
				Expression right = expression();
				return new Compare(start, end(), left, op, right);
			}
		}
		if (!isParent(left)) {
			throw expected(text("AComparison"));
		}
		return new Holds(start, end(), (Application) left);
	}

	/** @return whether the token after a ")", {@code true} or {@code false} shows that they belong to a value and not to a condition */
	private static boolean continuesValue(Token after) {
		return after.isOneOf("=", "!=", "<", "<=", ">", ">=", "+", "-", "*", "/");
	}

	/** @return whether it is a name with names as arguments */
	private static boolean isParent(Expression expression) {
		if (!(expression instanceof Application)) {
			return false;
		}
		for (Argument arg : ((Application) expression).args) {
			if (arg == null || arg.name != null || !(arg.value instanceof NameValue)) {
				return false;
			}
		}
		return true;
	}

	/** @return the aggregate the token names, or null */
	private static Aggregate aggregate(Token word) {
		for (Aggregate each : Aggregate.values()) {
			if (word.is(each.word())) {
				return each;
			}
		}
		return null;
	}

	private Lpd2Tree.Set set(Aggregate kind) throws Bail {
		int start = need("{").start;
		List<Variable> variables = variables();
		Condition where = accept("where") ? or() : null;
		Node head = null;
		if (accept(":")) {
			head = kind.isCondition() || kind == Aggregate.COUNT ? or() : expression();
		}
		need("}");
		return new Lpd2Tree.Set(start, end(), variables, where, head);
	}

	private List<Variable> variables() throws Bail {
		List<Variable> out = new ArrayList<Variable>();
		do {
			int start = look().start;
			String name = name();
			String type = accept("in") ? name() : null;
			out.add(new Variable(start, end(), name, type));
		} while (accept(","));
		return out;
	}

	private Expression expression() throws Bail {
		return sum(false);
	}

	/** @param distribution whether a distribution can be here; it can't be a part of a formula */
	private Expression sum(boolean distribution) throws Bail {
		int start = look().start;
		Expression left = product(distribution);
		while (look().isOneOf("+", "-")) {
			left = binary(start, left, false);
		}
		return left;
	}

	private Expression product(boolean distribution) throws Bail {
		int start = look().start;
		Expression left = unary(distribution);
		while (look().isOneOf("*", "/")) {
			left = binary(start, left, true);
		}
		return left;
	}

	private Expression binary(int start, Expression left, boolean product) throws Bail {
		if (left instanceof Application && ((Application) left).isDistribution()) {
			distributionInFormula((Application) left);
		}
		char operator = next().text.charAt(0);
		Expression right = product ? unary(false) : product(false);
		return new Binary(start, end(), operator, left, right);
	}

	private void distributionInFormula(Application found) {
		errors.add(LpdDiagnostic.at(source, Code.DISTRIBUTION_IN_FORMULA, found.start, found.end, "DistributionInFormula", found.name));
	}

	private Expression unary(boolean distribution) throws Bail {
		int start = look().start;
		if (accept("-")) {
			Expression operand = atom(false);
			return new Negate(start, end(), operand);
		}
		return atom(!accept("+") && distribution);
	}

	private Expression atom(boolean distribution) throws Bail {
		Token t = look();
		if (accept("(")) {
			Expression inside = expression();
			need(")");
			return inside;
		}
		if (t.type == Type.NUMBER) {
			next();
			return new NumberLiteral(t.start, t.end, t.text);
		}
		if (accept("parent_count")) {
			return new ParentCount(t.start, t.end);
		}
		if (isTruth()) {
			next();
			return new NameValue(t.start, t.end, t.text);
		}
		if (!isName()) {
			throw expected(text("AValue"));
		}
		next();
		if (is("(")) {
			return application(t, distribution);
		}
		Aggregate kind = is("{") ? aggregate(t) : null;
		if (kind != null) {
			Lpd2Tree.Set set = set(kind);
			return new Aggregated(t.start, end(), kind, set);
		}
		return new NameValue(t.start, t.end, t.text);
	}

	private Application application(Token name, boolean distribution) throws Bail {
		List<Argument> args = new ArrayList<Argument>();
		if (lookNext().is(")")) {
			next();
			next();
		} else {
			args = list("(", ",", ")", () -> argument(distribution));
		}
		Application out = new Application(name.start, end(), name.text, args);
		if (!distribution) {
			for (Argument arg : args) {
				if (arg != null && (arg.name != null || arg.value instanceof ListLiteral)) {
					distributionInFormula(out);
					break;
				}
			}
		}
		return out;
	}

	private Argument argument(boolean distribution) throws Bail {
		int start = look().start;
		String name = null;
		if (lookNext().is(":")) {
			name = name();
			next();
		}
		int from = look().start;
		Expression value;
		if (is("[")) {
			List<Expression> items = list("[", ",", "]", this::expression);
			value = new ListLiteral(from, end(), items);
		} else {
			value = sum(distribution);
		}
		return new Argument(start, end(), name, value);
	}
}
