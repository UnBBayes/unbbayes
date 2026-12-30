package unbbayes.prs.mebn.kb.powerloom;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.io.exception.UBIOException;
import unbbayes.prs.mebn.kb.FindingsFile;

/**
 * Reads a PowerLoom file of findings without PowerLoom (#3388). It knows what UnBBayes writes, <code>(ASSERT (STARSHIP_LABEL
 * ST1))</code>, <code>(ASSERT (= (STARSHIPCLASS ST1) FREIGHTER))</code> and <code>(ASSERT (not (CLOAKMODE ST1)))</code>, and
 * PowerLoom's other way to give a function's value, <code>(ASSERT (STARSHIPCLASS ST1 FREIGHTER))</code>. Anything else, such as a
 * rule, stays in the file for PowerLoom and isn't checked.
 */
final class PowerLoomFile extends FindingsFile {

	/** A list in brackets, or a name. */
	private static final class Form {
		private final int start, line;
		private int end;
		/** Null for a list. */
		private String atom;
		private final List<Form> parts = new ArrayList<Form>();

		Form(int start, int line) {
			this.start = start;
			this.line = line;
		}

		boolean isList() {
			return atom == null;
		}

		/** @return whether this is a list that starts with a word */
		boolean is(String word) {
			return isList() && !parts.isEmpty() && word.equalsIgnoreCase(parts.get(0).atom);
		}

		/** @return whether this is a name followed by names, such as (STARSHIPCLASS ST1) */
		boolean isFlat() {
			return isList() && !parts.isEmpty() && parts.stream().noneMatch(Form::isList);
		}

		String name(int part) {
			return PowerLoomNames.fromPowerLoom(parts.get(part).atom);
		}

		List<String> names(int from) {
			List<String> names = new ArrayList<String>();
			for (int i = from; i < parts.size(); i++) {
				names.add(name(i));
			}
			return names;
		}
	}

	private final File file;
	private final String text;
	private int at = 0, line = 1;
	private final List<Statement> statements = new ArrayList<Statement>();
	/** The text of each statement, to write it again. */
	private final Map<Statement, String> texts = new IdentityHashMap<Statement, String>();

	/**
	 * @param file the file to read
	 * @throws UnreadableException if a bracket or a quote is missing or one is too many
	 * @throws UBIOException       if the file can't be read at all
	 */
	PowerLoomFile(File file) throws UBIOException {
		this.file = file;
		try {
			text = new String(Files.readAllBytes(file.toPath()), Charset.defaultCharset()); // as PowerLoomKB reads it
		} catch (IOException e) {
			throw new UBIOException(UBIOException.ED_READWRITE_FILE, e);
		}
		boolean started = false; // before the first finding is the header, which PowerLoomKB writes itself
		for (skipSpace(); at < text.length(); skipSpace()) {
			Form form = read();
			started |= form.is("ASSERT") || form.is("PRESUME");
			if (started) {
				Statement statement = statement(form);
				statements.add(statement);
				texts.put(statement, text.substring(form.start, form.end));
			}
		}
	}

	private void next() {
		if (text.charAt(at++) == '\n') {
			line++;
		}
	}

	/** Skips white space and comments. */
	private void skipSpace() {
		while (at < text.length()) {
			if (text.charAt(at) == ';') {
				while (at < text.length() && text.charAt(at) != '\n') {
					next();
				}
			} else if (text.startsWith("#|", at)) {
				int end = text.indexOf("|#", at + 2);
				for (int stop = end < 0 ? text.length() : end + 2; at < stop;) {
					next();
				}
			} else if (Character.isWhitespace(text.charAt(at))) {
				next();
			} else {
				return;
			}
		}
	}

	/** Reads the list or name that starts here. It has no recursion, because a missing bracket can nest the rest of the file. */
	private Form read() throws UnreadableException {
		List<Form> open = new ArrayList<Form>();
		int started = line;
		do {
			skipSpace();
			if (at == text.length()) {
				throw new UnreadableException(file, started); // a list that never ends: the line where it starts is the one to look at
			}
			Form form = new Form(at, line);
			char c = text.charAt(at);
			if (c == '(') {
				next();
				open.add(form);
				continue;
			}
			if (c == ')') {
				if (open.isEmpty()) {
					throw new UnreadableException(file, line);
				}
				next();
				form = open.remove(open.size() - 1);
				if (!open.isEmpty() && form.is("ASSERT")) {
					throw new UnreadableException(file, started); // the bracket is missing here and there is one too many later
				}
			} else {
				readAtom(form, started);
			}
			form.end = at;
			if (open.isEmpty()) {
				return form;
			}
			open.get(open.size() - 1).parts.add(form);
		} while (true);
	}

	/** Reads a name; between bars or quotes it can have any character. */
	private void readAtom(Form form, int started) throws UnreadableException {
		char quote = 0;
		while (at < text.length()) {
			char c = text.charAt(at);
			if (quote != 0) {
				if (c == '\\' && at + 1 < text.length()) {
					next();
				} else if (c == quote) {
					quote = 0;
				}
			} else if (c == '|' || c == '"') {
				quote = c;
			} else if (c == '(' || c == ')' || c == ';' || Character.isWhitespace(c)) {
				break;
			}
			next();
		}
		if (quote != 0) {
			throw new UnreadableException(file, started);
		}
		form.atom = text.substring(form.start, at);
	}

	private static Statement statement(Form form) {
		Statement other = new Statement(form.line);
		if (!(form.is("ASSERT") || form.is("PRESUME")) || form.parts.size() != 2) {
			return other;
		}
		Form said = form.parts.get(1);
		int nots = 0; // a variable is looked for under any number of them
		while (said.is("not") && said.parts.size() == 2) {
			said = said.parts.get(1);
			nots++;
		}
		if (said.is("=") && said.parts.size() == 3) {
			Form left = said.parts.get(1), right = said.parts.get(2);
			if (left.atom != null && right.isList()) { // (= FREIGHTER (STARSHIPCLASS ST1)) says the same
				Form swap = left;
				left = right;
				right = swap;
			}
			if (!left.isFlat() || right.isList()) {
				return other;
			}
			String value = PowerLoomNames.fromPowerLoom(right.atom);
			if (hasVariable(left) || right.atom.startsWith("?")) {
				return Statement.variable(form.line, left.name(0), left.names(1), value);
			}
			return nots == 0 && form.is("ASSERT") ? new Statement(form.line, left.name(0), left.names(1), value) : other;
		}
		if (!said.isFlat()) {
			return other; // a rule, such as one with => or <=
		}
		if (hasVariable(said)) {
			return Statement.variable(form.line, said.name(0), said.names(1), String.valueOf(nots % 2 == 0));
		}
		return nots <= 1 && form.is("ASSERT") ? new Statement(form.line, said.name(0), said.names(1), String.valueOf(nots == 0)) : other;
	}

	/** @return whether a name after the first one is a variable; between bars, {@code ?} is a sign of a name like any other */
	private static boolean hasVariable(Form list) {
		return list.parts.stream().skip(1).anyMatch(part -> part.atom.startsWith("?"));
	}

	/**
	 * @return a copy of the file without its lines for which {@link Statement#isVariable()} is true, or null if it has none. The caller deletes it
	 */
	File withoutVariables() throws IOException {
		List<Statement> variables = new ArrayList<Statement>();
		for (Statement statement : statements) {
			if (statement.isVariable()) {
				variables.add(statement);
			}
		}
		if (variables.isEmpty()) {
			return null;
		}
		File copy = File.createTempFile("unbbayes-findings-", ".tmp");
		write(copy, variables);
		return copy;
	}

	@Override
	public List<Statement> getStatements() {
		return Collections.unmodifiableList(statements);
	}

	/** PowerLoom doesn't tell capitals apart in a plain name, but between bars it does. */
	@Override
	public boolean isSameEntity(String one, String other) {
		return one.equals(other)
				|| one.equalsIgnoreCase(other) && PowerLoomNames.isPlainSymbol(one) && PowerLoomNames.isPlainSymbol(other);
	}

	@Override
	public void write(File target, Collection<Statement> leftOut) throws IOException {
		StringBuilder kept = new StringBuilder("; ASSERT\n"); // PowerLoomKB drops what comes before the first line with this word
		for (Statement statement : statements) {
			if (!leftOut.contains(statement)) {
				kept.append(texts.get(statement)).append('\n');
			}
		}
		for (String spelling : PowerLoomKB.spellingsIn(text).values()) {
			kept.append(PowerLoomKB.SPELLING_COMMENT).append(spelling).append('\n'); // a comment, so it isn't in a statement's text
		}
		Files.write(target.toPath(), kept.toString().getBytes(Charset.defaultCharset()));
	}
}
