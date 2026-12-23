package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.ResourceBundle;

import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Arm;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Call;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Cardinality;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Case;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Compare;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Comparison;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Entry;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Kind;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Let;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Name;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NumberLiteral;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Row;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Script;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.TextLiteral;

/**
 * Turns an LPD script into its {@link LpdTree}, or into the list of its errors (#2602). It reads the text only: it knows no model, so it
 * does not say whether a name exists.
 *
 * <pre>
 * script     ::= [ block | if ]
 * if         ::= "if" ("any" | "all") varset "have" "(" or ")" block "else" ( block | if )
 * block      ::= "[" ( if | entry { "," entry } [ [","] if ] ) "]"
 * entry      ::= name "=" sum
 * varset     ::= name { ("." | ",") name }          no space after the separator
 * or         ::= and { "|" and }
 * and        ::= not { "&amp;" not }
 * not        ::= [ "~" ] ( "(" or ")" | operand "=" operand )
 * operand    ::= name [ "(" varset ")" ]
 * sum        ::= product { ("+" | "-") product }
 * product    ::= signed { ("*" | "/") signed }
 * signed     ::= [ "+" | "-" ] ( number | text | "(" sum ")" | name | call )
 * call       ::= "CARDINALITY" "(" [ varset ] ")" | name "(" [ sum { (";" | ",") sum } ] ")"
 * </pre>
 *
 * <p>Keywords and function names are not case-sensitive. {@code MIN} and {@code MAX} take two or more arguments, {@code UNIFORM} none.
 * After an error the parser goes on at the next entry, condition or block, so one call finds the errors of separate places.</p>
 *
 * <p>A parser is used once; {@link #parse(String)} is safe from any thread.</p>
 */
public final class LpdParser {

	/** What {@link LpdParser#parse(String)} found: a script, or errors. */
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
		NAME, NUMBER, TEXT, SYMBOL, END
	}

	private static final class Token {
		final Type type;
		final String text;
		final int start;
		final int end;

		Token(Type type, String text, int start, int end) {
			this.type = type;
			this.text = text;
			this.start = start;
			this.end = end;
		}
	}

	/** Leaves the part of the script that has an error, which is already in the list. */
	private static final class Bail extends Exception {
		private static final long serialVersionUID = 1L;

		Bail() {
			super(null, null, false, false);
		}
	}

	private static final String[] KEYWORDS = { "if", "else", "all", "any", "have" };

	private final String source;
	private final List<Token> tokens;
	private final List<LpdDiagnostic> errors = new ArrayList<LpdDiagnostic>();
	private int at;
	/** how many parentheses are open, to tell the commas between entries from those between arguments */
	private int depth;

	private LpdParser(String source) {
		this.source = source;
		this.tokens = tokens(source);
	}

	/**
	 * @param script the script; null is the same as an empty one
	 * @return its tree, or its errors
	 */
	public static Result parse(String script) {
		if (script == null || script.isEmpty()) {
			return new Result(new Script(0, 0, null), new ArrayList<LpdDiagnostic>());
		}
		LpdParser parser = new LpdParser(script);
		Script tree = parser.script();
		Collections.sort(parser.errors, new Comparator<LpdDiagnostic>() {
			@Override
			public int compare(LpdDiagnostic a, LpdDiagnostic b) {
				return Integer.compare(a.getStart(), b.getStart()); // a missing "else" is found late but points at its "if"
			}
		});
		return new Result(parser.errors.isEmpty() ? tree : null, parser.errors);
	}

	// ---- the text as tokens

	private static List<Token> tokens(String s) {
		List<Token> out = new ArrayList<Token>();
		int i = 0;
		while (i < s.length()) {
			char c = s.charAt(i);
			int from = i;
			if (isWhite(c)) {
				i++;
			} else if (isLetter(c)) {
				while (i < s.length() && (isLetter(s.charAt(i)) || isDigit(s.charAt(i)))) {
					i++;
				}
				out.add(new Token(Type.NAME, s.substring(from, i), from, i));
			} else if (isDigit(c) || c == '.' && i + 1 < s.length() && isDigit(s.charAt(i + 1))) {
				boolean point = false;
				while (i < s.length() && (isDigit(s.charAt(i)) || !point && s.charAt(i) == '.')) {
					point |= s.charAt(i) == '.';
					i++;
				}
				out.add(new Token(Type.NUMBER, s.substring(from, i), from, i));
			} else if (c == '"' && s.indexOf('"', i + 1) >= 0) {
				i = s.indexOf('"', i + 1) + 1;
				out.add(new Token(Type.TEXT, s.substring(from + 1, i - 1), from, i));
			} else {
				i++;
				out.add(new Token(Type.SYMBOL, s.substring(from, i), from, i));
			}
		}
		out.add(new Token(Type.END, "", s.length(), s.length()));
		return out;
	}

	private static boolean isWhite(char c) {
		return c == ' ' || c >= '\t' && c <= '\r';
	}

	private static boolean isLetter(char c) {
		return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
	}

	private static boolean isDigit(char c) {
		return c >= '0' && c <= '9';
	}

	private Token look() {
		return tokens.get(at);
	}

	private Token next() {
		Token t = look();
		if (isSymbol("(")) {
			depth++;
		} else if (isSymbol(")")) {
			depth--;
		}
		if (t.type != Type.END) {
			at++;
		}
		return t;
	}

	/** @return the end of the last token read */
	private int end() {
		return at == 0 ? 0 : tokens.get(at - 1).end;
	}

	private boolean isSymbol(String symbol) {
		return look().type == Type.SYMBOL && look().text.equals(symbol);
	}

	private boolean isKeyword(String keyword) {
		return look().type == Type.NAME && look().text.equalsIgnoreCase(keyword);
	}

	private boolean isAnyKeyword() {
		for (String keyword : KEYWORDS) {
			if (isKeyword(keyword)) {
				return true;
			}
		}
		return false;
	}

	private boolean isEnd() {
		return look().type == Type.END;
	}

	private Token symbol(String symbol) throws Bail {
		if (!isSymbol(symbol)) {
			throw expected("'" + symbol + "'");
		}
		return next();
	}

	private Token keyword(String keyword) throws Bail {
		if (!isKeyword(keyword)) {
			throw expected("'" + keyword + "'");
		}
		return next();
	}

	/** @return a name that is not a keyword */
	private Token name() throws Bail {
		if (look().type != Type.NAME || isAnyKeyword()) {
			throw expected(text("AName"));
		}
		return next();
	}

	// ---- errors

	private static String text(String key) {
		return ResourceBundle.getBundle(unbbayes.prs.mebn.compiler.resources.Resources.class.getName()).getString(key);
	}

	/** Records that the grammar needs something else at the token being looked at. */
	private Bail expected(String what) {
		return error(Code.EXPECTED, what, look(), look().start);
	}

	private Bail error(Code code, String what, Token found, int offset) {
		int line = 1;
		int lineStart = 0;
		for (int i = 0; i < offset; i++) {
			if (source.charAt(i) == '\n') {
				line++;
				lineStart = i + 1;
			}
		}
		int column = offset - lineStart + 1;
		String message;
		if (code == Code.MISSING_ELSE) {
			message = MessageFormat.format(text("MissingElse"), String.valueOf(line), String.valueOf(column));
		} else {
			String was = found.type == Type.END ? text("EndOfScript") : "'" + source.substring(found.start, found.end) + "'";
			message = MessageFormat.format(text("ExpectedButFoundAt"), String.valueOf(line), String.valueOf(column), what, was);
		}
		errors.add(new LpdDiagnostic(code, offset, Math.max(offset, found.end), line, column, message));
		return new Bail();
	}

	/** Skips to a "," between entries, a bracket that ends the block, a keyword that starts another part, or the end of the script. */
	private void skipEntry(int entryDepth) {
		while (!isEnd() && !isSymbol("[") && !isSymbol("]") && !isKeyword("if") && !isKeyword("else")
				&& !(isSymbol(",") && depth <= entryDepth)) {
			next();
		}
		depth = entryDepth;
	}

	/** Skips past the "]" that ends the block being read, or to an "else" of the same level or the end of the script. */
	private void skipBlock() {
		int open = 0;
		while (!isEnd() && !(open == 0 && isKeyword("else"))) {
			if (isSymbol("[")) {
				open++;
			} else if (isSymbol("]") && open-- == 0) {
				next();
				return;
			}
			next();
		}
	}

	// ---- the grammar

	private Script script() {
		int start = look().start;
		Body body = null;
		try {
			body = isSymbol("[") ? block() : ifs();
			if (!isEnd()) {
				expected(text("EndOfScript"));
			}
		} catch (Bail e) {
			// the error is in the list
		}
		return new Script(start, end(), body);
	}

	/** An "if" with its "else if"s and its "else". */
	private Case ifs() throws Bail {
		int start = look().start;
		List<Arm> arms = new ArrayList<Arm>();
		while (true) {
			Token first = isKeyword("if") ? next() : null;
			if (first == null) {
				throw expected(text(arms.isEmpty() ? "IfOrBlock" : "BlockOrIf"));
			}
			Quantified guard = guard();
			Body body = guard == null && !isSymbol("[") ? null : block();
			if (guard != null && body != null) {
				arms.add(new Arm(first.start, end(), guard, body));
			}
			if (!isKeyword("else")) {
				if (body == null) {
					throw new Bail();
				}
				throw error(Code.MISSING_ELSE, null, first, first.start);
			}
			next();
			if (isSymbol("[")) {
				Body otherwise = block();
				return new Case(start, end(), arms, otherwise);
			}
		}
	}

	/** @return what is between "if" and "[", or null after an error, with the parser at the next "[", "]" or "else" */
	private Quantified guard() {
		int guardDepth = depth;
		int start = look().start;
		try {
			boolean any = isKeyword("any");
			if (!any && !isKeyword("all")) {
				throw expected(text("AnyOrAll"));
			}
			next();
			List<String> varset = varset();
			keyword("have");
			symbol("(");
			Condition head = or();
			symbol(")");
			if (!isSymbol("[")) {
				throw expected("'['");
			}
			return new Quantified(start, end(), any ? Kind.ANY : Kind.ALL, varset, head);
		} catch (Bail e) {
			while (!isEnd() && !isSymbol("[") && !isSymbol("]") && !isKeyword("else")) {
				next();
			}
			depth = guardDepth;
			return null;
		}
	}

	private List<String> varset() throws Bail {
		List<String> names = new ArrayList<String>();
		names.add(name().text);
		while (isSymbol(".") || isSymbol(",")) {
			Token separator = next();
			if (look().start != separator.end) {
				// today's compiler refuses a space here; say so instead of "a name expected, but found a name"
				throw error(Code.EXPECTED, text("NameWithoutSpace"), separator, separator.start);
			}
			names.add(name().text);
		}
		return names;
	}

	private Body block() throws Bail {
		int start = symbol("[").start;
		int blockDepth = depth;
		List<Entry> entries = new ArrayList<Entry>();
		Case nested = null;
		while (true) {
			if (isKeyword("if")) {
				try {
					nested = ifs();
				} catch (Bail e) {
					skipBlock();
					return new Row(start, end(), entries);
				}
				break;
			}
			try {
				entries.add(entry());
				if (!isSymbol(",") && !isSymbol("]") && !isKeyword("if")) {
					throw expected(text("CommaOrBracket"));
				}
			} catch (Bail e) {
				skipEntry(blockDepth);
			}
			if (isSymbol(",")) {
				next();
			} else if (!isKeyword("if")) {
				break;
			}
		}
		if (isSymbol("]")) {
			next();
		} else {
			if (nested != null) {
				expected("']'");
			} else if (isEnd() && (errors.isEmpty() || errors.get(errors.size() - 1).getStart() != look().start)) {
				expected("']'");
			}
			skipBlock();
		}
		if (nested == null) {
			return new Row(start, end(), entries);
		}
		return entries.isEmpty() ? nested : new Let(entries.get(0).start, nested.end, entries, nested);
	}

	private Entry entry() throws Bail {
		Token name = name();
		symbol("=");
		Expression value = sum();
		return new Entry(name.start, end(), name.text, value);
	}

	private Condition or() throws Bail {
		int start = look().start;
		List<Condition> operands = new ArrayList<Condition>();
		operands.add(and());
		while (isSymbol("|")) {
			next();
			operands.add(and());
		}
		return operands.size() == 1 ? operands.get(0) : new Or(start, end(), operands);
	}

	private Condition and() throws Bail {
		int start = look().start;
		List<Condition> operands = new ArrayList<Condition>();
		operands.add(not());
		while (isSymbol("&")) {
			next();
			operands.add(not());
		}
		return operands.size() == 1 ? operands.get(0) : new And(start, end(), operands);
	}

	private Condition not() throws Bail {
		int start = look().start;
		boolean negated = isSymbol("~");
		if (negated) {
			next();
		}
		Condition condition;
		if (isSymbol("(")) {
			next();
			condition = or();
			symbol(")");
		} else {
			int from = look().start;
			Name left = operand();
			symbol("=");
			Name right = operand();
			condition = new Compare(from, end(), left, Comparison.EQUAL, right);
		}
		return negated ? new Not(start, end(), condition) : condition;
	}

	private Name operand() throws Bail {
		Token name = name();
		List<String> args = null;
		if (isSymbol("(")) {
			next();
			args = varset();
			symbol(")");
		}
		return new Name(name.start, end(), name.text, args);
	}

	private Expression sum() throws Bail {
		int start = look().start;
		Expression left = product();
		while (isSymbol("+") || isSymbol("-")) {
			char operator = next().text.charAt(0);
			Expression right = product();
			left = new Binary(start, end(), operator, left, right);
		}
		return left;
	}

	private Expression product() throws Bail {
		int start = look().start;
		Expression left = signed();
		while (isSymbol("*") || isSymbol("/")) {
			char operator = next().text.charAt(0);
			Expression right = signed();
			left = new Binary(start, end(), operator, left, right);
		}
		return left;
	}

	private Expression signed() throws Bail {
		int start = look().start;
		if (isSymbol("-")) {
			next();
			Expression operand = value();
			return new Negate(start, end(), operand);
		}
		if (isSymbol("+")) {
			next();
		}
		return value();
	}

	private Expression value() throws Bail {
		Token t = look();
		if (isSymbol("(")) {
			next();
			Expression inside = sum();
			symbol(")");
			return inside;
		}
		switch (t.type) {
		case NUMBER:
			next();
			return new NumberLiteral(t.start, t.end, t.text);
		case TEXT:
			next();
			return new TextLiteral(t.start, t.end, t.text);
		case NAME:
			next();
			return isSymbol("(") ? call(t) : new NameValue(t.start, t.end, t.text);
		default:
			throw expected(text("AValue"));
		}
	}

	private Expression call(Token name) throws Bail {
		symbol("(");
		if (name.text.equalsIgnoreCase("CARDINALITY")) {
			List<String> varset = isSymbol(")") ? Collections.<String>emptyList() : varset();
			symbol(")");
			return new Cardinality(name.start, end(), varset);
		}
		boolean several = name.text.equalsIgnoreCase("MIN") || name.text.equalsIgnoreCase("MAX");
		List<Expression> args = new ArrayList<Expression>();
		if (!name.text.equalsIgnoreCase("UNIFORM") && (several || !isSymbol(")"))) {
			args.add(sum());
			if (several && !isSymbol(";") && !isSymbol(",")) {
				throw expected("';'");
			}
			while (isSymbol(";") || isSymbol(",")) {
				next();
				args.add(sum());
			}
		}
		symbol(")");
		return new Call(name.start, end(), name.text, args);
	}
}
