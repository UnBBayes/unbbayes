package unbbayes.gui.mebn.editor;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.regex.Pattern;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.exception.MFragContextFailException;

/** What to say about a question that failed (#2880): why, in which MFrag, and everything for <i>Show details</i>. */
final class QueryProblem {

	/** The class that an exception writes before its cause's message. */
	private static final Pattern CLASS = Pattern.compile("^(?:[a-z][\\w$]*\\.)+[A-Z][\\w$]*(?::\\s*|$)");

	private QueryProblem() {
	}

	/** @return the message nearest to the cause, without the names of Java classes */
	static String reason(Throwable problem, Words words) {
		String found = null;
		for (Throwable e = problem; e != null; e = e.getCause()) {
			if (e instanceof OutOfMemoryError) {
				return words.get("askNoMemory");
			}
			String text = e.getMessage() == null ? "" : e.getMessage().trim();
			for (String shorter = CLASS.matcher(text).replaceFirst(""); !shorter.equals(text); shorter = CLASS.matcher(text).replaceFirst("")) {
				text = shorter;
			}
			if (!text.isEmpty()) {
				found = text;
			}
		}
		return found == null ? words.get("askNoReason") : found;
	}

	/**
	 * The engine's exceptions seldom say where they come from, but their messages name the node, with or without its entities.
	 *
	 * @return the MFrag that the problem is in; null if nothing says which
	 */
	static MFrag mfragOf(Throwable problem, MultiEntityBayesianNetwork model) {
		MFrag found = null;
		for (Throwable e = problem; e != null; e = e.getCause()) {
			if (e instanceof MFragContextFailException) {
				ContextNode condition = ((MFragContextFailException) e).getContextNode();
				if (condition != null && condition.getMFrag() != null) {
					return condition.getMFrag();
				}
			}
			String text = e.getMessage() == null ? "" : e.getMessage();
			int first = Integer.MAX_VALUE;
			for (MFrag mfrag : model.getDomainMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					int at = indexOf(node.getName(), text);
					if (at >= 0 && at < first) {
						first = at;
						found = mfrag; // the nearest to the cause wins, and in it the first that is named
					}
				}
			}
		}
		return found;
	}

	/** @return where a text names a node: "Danger" isn't named by "DangerToSelf", but it is by "Danger__ST0" */
	private static int indexOf(String name, String text) {
		java.util.regex.Matcher named = Pattern.compile("(?<!\\w)" + Pattern.quote(name) + "(?=\\W|__|$)").matcher(text);
		return named.find() ? named.start() : -1;
	}

	/** @return the whole error */
	static String log(Throwable problem) {
		StringWriter log = new StringWriter();
		problem.printStackTrace(new PrintWriter(log, true));
		return log.toString();
	}
}
