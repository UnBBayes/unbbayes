package unbbayes.io;

import java.io.IOException;
import java.io.Reader;
import java.io.StreamTokenizer;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.io.exception.LoadException;

/**
 * The tokens of a .dne file, with every node in one form, so that {@link DneIO} reads it in one pass (#4119):
 * <ul>
 * <li>Netica allows the attributes of a node in any order. Here, what says which states the node has comes first, then its
 * parents, and its table comes last.</li>
 * <li>A node can be made from templates, {@code define node T {...}} and {@code node A (T) {...}}. Here it has their attributes
 * itself, except those that it declares again; of two templates, the first one counts. The templates are left out.</li>
 * <li>A node without {@code parents} has {@code parents = ();}.</li>
 * <li>{@code #0} and {@code @imposs} are one word each, with their sign.</li>
 * </ul>
 * Each token keeps its line in the file. What isn't a whole node stays as it is, and the reader says what is wrong with it.
 */
final class DneTokenizer extends StreamTokenizer {

	/** The order of the attributes of a node; the others come at {@link #OTHERS}. */
	private static final List<String> FIRST = Arrays.asList("kind", "discrete", "states", "statetitles", "levels", "numstates", "parents");
	/** What {@link DneIO} reads of the others. */
	private static final List<String> READ = Arrays.asList("title", "whenchanged", "delays", "evidence", "value", "belief", "equation", "visual");
	private static final int OTHERS = FIRST.size();
	private static final int TABLE = OTHERS + 1;

	private static final class Token {
		private final int type;
		private final String text;
		private final int line;

		Token(int type, String text, int line) {
			this.type = type;
			this.text = text;
			this.line = line;
		}

		boolean is(String word) {
			return type == TT_WORD && word.equals(text);
		}
	}

	/** One attribute of a node with its ";", such as {@code states = (yes, no);} or {@code visual V1 {...};}. */
	private static final class Attribute {
		private final List<Token> tokens;
		private final String name; // with the name of the block, if it is one: "visual V1"

		Attribute(List<Token> tokens) {
			this.tokens = tokens;
			StringBuilder words = new StringBuilder();
			for (Token token : tokens) {
				if (token.type != TT_WORD) {
					break;
				}
				words.append(words.length() == 0 ? "" : " ").append(token.text);
			}
			this.name = words.toString();
		}

		int place() {
			return isTable() ? TABLE : FIRST.contains(name) ? FIRST.indexOf(name) : OTHERS;
		}

		boolean isTable() {
			return name.equals("probs") || name.equals("functable");
		}

		/**
		 * @return the tokens for {@link DneIO}, which knows an attribute by its word. In an attribute that it doesn't read, such as
		 *         {@code inputs = (states);}, the words are values in quotes. A block stays as it is, because its name is reported.
		 */
		List<Token> forReader() {
			if (place() != OTHERS || READ.contains(tokens.get(0).text) || tokens.stream().anyMatch(token -> token.type == '{')) {
				return tokens;
			}
			List<Token> ret = new ArrayList<Token>();
			for (Token token : tokens) {
				ret.add(token.type == TT_WORD && !ret.isEmpty() ? new Token('"', token.text, token.line) : token);
			}
			return ret;
		}
	}

	private final ResourceBundle resource;
	private final Map<String, List<Attribute>> templates = new HashMap<String, List<Attribute>>();
	private List<Token> tokens; // null until the first one is asked for, because the signs are set up before
	private boolean isReading = false;
	private int next = 0;
	private int line = 1;

	/** @param resource has the messages */
	DneTokenizer(Reader reader, ResourceBundle resource) {
		super(reader);
		this.resource = resource;
	}

	@Override
	public int nextToken() throws IOException {
		if (isReading) {
			return super.nextToken(); // it calls itself after a comment
		}
		if (tokens == null) {
			tokens = inOrder(readAll());
		}
		Token token = tokens.get(Math.min(next, tokens.size() - 1)); // the last one is the end of the file, again and again
		next++;
		ttype = token.type;
		sval = token.text;
		line = token.line;
		return ttype;
	}

	@Override
	public void pushBack() {
		next = Math.max(0, next - 1);
	}

	@Override
	public int lineno() {
		return line;
	}

	private List<Token> readAll() throws IOException {
		List<Token> all = new ArrayList<Token>();
		isReading = true;
		do {
			super.nextToken();
			line += ttype == '\n' ? 1 : 0; // a token of its own, because no sign is set up as a space
			Token last = all.isEmpty() ? null : all.get(all.size() - 1);
			if (ttype == TT_WORD && last != null && (last.type == '#' || last.type == '@')) {
				all.set(all.size() - 1, new Token(TT_WORD, (char) last.type + sval, last.line));
			} else if (ttype < 0 || ttype > ' ') { // not the spaces and line breaks
				all.add(new Token(ttype, sval, line));
			}
		} while (ttype != TT_EOF);
		isReading = false;
		line = 1;
		return all;
	}

	private List<Token> inOrder(List<Token> all) throws LoadException {
		List<Token> ret = new ArrayList<Token>(all.size());
		for (int i = 0; i < all.size(); i++) {
			boolean isTemplate = all.get(i).is("define") && i + 1 < all.size() && all.get(i + 1).is("node");
			int node = isTemplate ? i + 1 : i;
			int open = all.get(node).is("node") ? open(all, node + 1) : -1;
			int close = open < 0 ? -1 : close(all, open);
			if (close < 0) {
				ret.add(all.get(i));
				continue;
			}
			String name = all.get(node + 1).text;
			List<Attribute> attributes = attributes(all.subList(open + 1, close));
			for (Token used : all.subList(node + 2, open)) {
				if (used.type == TT_WORD) {
					inherit(attributes, name, used);
				}
			}
			templates.put(name, attributes);
			if (isTemplate) {
				i = close; // the ";" after it stays, which is nothing
				continue;
			}
			ret.add(all.get(node));
			ret.add(all.get(node + 1));
			ret.add(all.get(open));
			List<Attribute> ordered = new ArrayList<Attribute>(attributes);
			if (attributes.stream().noneMatch(own -> own.name.equals("parents"))) {
				int at = all.get(open).line;
				ordered.add(new Attribute(Arrays.asList(new Token(TT_WORD, "parents", at), new Token('=', null, at),
						new Token('(', null, at), new Token(')', null, at), new Token(';', null, at))));
			}
			ordered.sort(Comparator.comparingInt(Attribute::place)); // keeps the order of those with the same place
			ordered.forEach(attribute -> ret.addAll(attribute.forReader()));
			ret.add(all.get(close));
			i = close;
		}
		return ret;
	}

	/** @return where the "{" after the name and the templates is, or -1 if this isn't the start of a node */
	private static int open(List<Token> all, int name) {
		if (all.get(name).type != TT_WORD) {
			return -1;
		}
		int i = name + 1;
		if (all.get(i).type == '(') {
			while (all.get(i).type == '(' || all.get(i).type == ',' || all.get(i).type == TT_WORD) {
				i++;
			}
			i += all.get(i).type == ')' ? 1 : 0;
		}
		return all.get(i).type == '{' ? i : -1;
	}

	private static int close(List<Token> all, int open) {
		int depth = 0;
		for (int i = open; i < all.size(); i++) {
			depth += all.get(i).type == '{' ? 1 : all.get(i).type == '}' ? -1 : 0;
			if (depth == 0) {
				return i;
			}
		}
		return -1;
	}

	private static List<Attribute> attributes(List<Token> body) {
		List<Attribute> ret = new ArrayList<Attribute>();
		int depth = 0;
		int start = 0;
		for (int i = 0; i < body.size(); i++) {
			Token token = body.get(i);
			depth += token.type == '{' ? 1 : token.type == '}' ? -1 : 0;
			if (depth == 0 && token.type == ';') {
				ret.add(new Attribute(new ArrayList<Token>(body.subList(start, i + 1))));
				start = i + 1;
			}
		}
		if (start < body.size()) { // the last one without its ";", which it needs if another one comes after it
			List<Token> last = new ArrayList<Token>(body.subList(start, body.size()));
			last.add(new Token(';', null, body.get(body.size() - 1).line));
			ret.add(new Attribute(last));
		}
		return ret;
	}

	private void inherit(List<Attribute> attributes, String node, Token used) throws LoadException {
		List<Attribute> template = templates.get(used.text);
		if (template == null) {
			throw new LoadException(resource.getString("errorDne") + " l." + used.line + ": "
					+ MessageFormat.format(resource.getString("dneNoTemplate"), node, used.text));
		}
		boolean hasTable = attributes.stream().anyMatch(Attribute::isTable); // "probs" and "functable" are two forms of one thing
		List<Attribute> added = new ArrayList<Attribute>();
		for (Attribute each : template) {
			boolean isDeclared = each.isTable() ? hasTable
					: attributes.stream().anyMatch(own -> own.name.equals(each.name));
			if (!isDeclared) {
				added.add(each);
			}
		}
		attributes.addAll(added);
	}
}
