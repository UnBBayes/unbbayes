package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.gui.mebn.cpt.ScriptErrors;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.prs.mebn.compiler.lpd.LpdParser;
import unbbayes.prs.mebn.exception.MEBNException;

/**
 * What is wrong with the script of a table, or worth knowing (#2883). It never changes the node or its model.
 * <p>
 * The script is read by a compiler of its own while the user types. One that a plug-in brought may keep what it read, so
 * it reads a script only when that is about to go into the model.
 */
final class TableCheck {

	/** One thing about the script, with its place. */
	static final class Finding {

		/** From 1; 0 when the place isn't known. */
		final int line;
		final int start, end;
		/** In the user's language, with the line. */
		final String message;
		/** What to write there instead, or null. */
		final String fix;

		Finding(int line, int start, int end, String message, String fix) {
			this.line = line;
			this.start = start;
			this.end = end;
			this.message = message;
			this.fix = fix;
		}
	}

	private static final TableCheck LATER = new TableCheck(Collections.<Finding>emptyList(), false, true);

	private final List<Finding> findings;
	private final boolean refused, later;
	/** Whether the names in the script couldn't be checked yet, because it can't be read. */
	private final boolean unread;

	TableCheck(List<Finding> findings, boolean refused, boolean later) {
		this(findings, refused, later, false);
	}

	private TableCheck(List<Finding> findings, boolean refused, boolean later, boolean unread) {
		this.unread = unread;
		this.findings = findings;
		this.refused = refused;
		this.later = later;
	}

	/**
	 * @return whether the script that the model has for a node can't be used, as after a file was saved while it had a problem. No script is
	 *         fine, and one that a plug-in reads isn't judged here
	 */
	static boolean isRefused(ResidentNode node, Words words) {
		String script = node.getTableFunction();
		return script != null && !script.trim().isEmpty() && of(node, script, words).refused;
	}

	/** Checks a script that is being typed. */
	static TableCheck of(ResidentNode node, String script, Words words) {
		ICompiler own = node.getCompiler();
		if (own != null && own.getClass() != Compiler.class) {
			return LATER;
		}
		Compiler compiler = Compiler.getInstance(node);
		return compiler == own ? LATER // one for the whole program: it holds what the model has
				: read(compiler, node, Lpd2Parts.isOnlyMarker(script) ? "" : script, words); // a new table (#3805)
	}

	/** Checks a script that is about to go into the model, also with a plug-in's compiler, which has the model's script again if it refuses this one. */
	static TableCheck beforeApplying(ResidentNode node, String script, Words words) {
		TableCheck check = of(node, script, words);
		if (!check.later) {
			return check;
		}
		ICompiler compiler = node.getCompiler();
		check = read(compiler, node, script, words);
		if (check.refused) {
			compiler.init(node.getTableFunction());
		}
		return check;
	}

	private static TableCheck read(ICompiler compiler, ResidentNode node, String script, Words words) {
		String problem;
		try {
			compiler.init(script);
			compiler.parse();
			return new TableCheck(findings(ScriptErrors.warnings(compiler, node, script)), false, false);
		} catch (MEBNException e) {
			problem = e.getMessage();
		} catch (RuntimeException e) {
			e.printStackTrace(); // not a mistake of the user's, but the script can't be used
			problem = e.getMessage();
		}
		List<Finding> errors = findings(ScriptErrors.find(compiler, node, script));
		if (errors.isEmpty()) { // the compiler refuses it for a reason that the checker doesn't know
			int at = Math.max(0, Math.min(compiler.getIndex(), script.length()));
			int line = 1 + (int) script.substring(0, at).chars().filter(c -> c == '\n').count();
			errors = Collections.singletonList(new Finding(line, at, at,
					problem == null || problem.trim().isEmpty() ? words.get("tableRefused") : problem, null));
		}
		return new TableCheck(errors, true, false, compiler.getClass() == Compiler.class && !canBeRead(script));
	}

	/** @return whether the parser of the script's language can read it. The checkers look at names only then */
	private static boolean canBeRead(String script) {
		return Lpd2Parser.isLpd2(script) ? Lpd2Parser.parse(script).getScript() != null : LpdParser.parse(script).getScript() != null;
	}

	private static List<Finding> findings(List<LpdDiagnostic> found) {
		List<Finding> all = new ArrayList<Finding>();
		for (LpdDiagnostic one : found) {
			all.add(new Finding(one.getLine(), one.getStart(), one.getEnd(), one.getMessage(), one.getFix()));
		}
		return Collections.unmodifiableList(all);
	}

	/** @return the problems of a script that can't be used, else what is worth knowing about it */
	List<Finding> getFindings() {
		return findings;
	}

	/** @return whether the script can't be used */
	boolean isRefused() {
		return refused;
	}

	/** @return whether there may be more to find, in the names, once the script can be read */
	boolean isUnread() {
		return unread;
	}

	/** @return whether a plug-in reads it, only when it goes into the model */
	boolean isLater() {
		return later;
	}
}
