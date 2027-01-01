package unbbayes.gui.mebn.editor;

import unbbayes.prs.mebn.kb.ExplainedProblem;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.exception.MFragContextFailException;
import unbbayes.prs.mebn.ssbn.NumberNotAnsweredException;
import unbbayes.prs.mebn.ssbn.UncertainFindingWithNumberException;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;

/** What to say about a question that failed (#2880): why, in which MFrag, and everything for <i>Show details</i>. */
final class QueryProblem {

	/** The class that an exception writes before its cause's message. */
	private static final Pattern CLASS = Pattern.compile("^(?:[a-z][\\w$]*\\.)+[A-Z][\\w$]*(?::\\s*|$)");

	/** So many numbers that nobody observed are named in the message. */
	private static final int NAMED = 5;

	private QueryProblem() {
	}

	/**
	 * @return the message nearest to the cause, without the names of Java classes; a network that is too large has words of its own, and so
	 *         has a table that can't be used: which one to correct
	 */
	static String reason(Throwable problem, MultiEntityBayesianNetwork model, Words words) {
		String found = null;
		for (Throwable e = problem; e != null; e = e.getCause()) {
			if (e instanceof OutOfMemoryError) {
				return words.get("askNoMemory");
			}
			if (e instanceof SSBNTableTooLargeException) {
				return tooLarge((SSBNTableTooLargeException) e, model, words);
			}
			if (e instanceof UncertainFindingWithNumberException) {
				UncertainFindingWithNumberException finding = (UncertainFindingWithNumberException) e;
				return words.get("askUncertain", finding.getNode() + "(" + String.join(", ", finding.getEntities()) + ")");
			}
			String text = e.getMessage() == null ? "" : e.getMessage().trim();
			for (String shorter = CLASS.matcher(text).replaceFirst(""); !shorter.equals(text); shorter = CLASS.matcher(text).replaceFirst("")) {
				text = shorter;
			}
			if (!text.isEmpty()) {
				found = text;
			}
		}
		ResidentNode node = tableOf(problem, model, words);
		if (node != null) {
			return words.get("tableFirst", node.getName()); // the engine's own message is in the details
		}
		return found == null ? words.get("askNoReason") : found;
	}

	/** @return the node whose table must be corrected before the question can be answered; null if a table isn't the reason */
	static ResidentNode tableOf(Throwable problem, MultiEntityBayesianNetwork model, Words words) {
		for (Throwable e = problem; e != null; e = e.getCause()) {
			if (e instanceof OutOfMemoryError || e instanceof SSBNTableTooLargeException) {
				return null; // the network is too large, whatever else is wrong
			}
		}
		ResidentNode node = nodeOf(problem, model);
		return node != null && TableCheck.isRefused(node, words) ? node : null;
	}

	/** The engine's own message is about the program's memory and how to start it, so it is only in <i>Show details</i>. */
	private static String tooLarge(SSBNTableTooLargeException e, MultiEntityBayesianNetwork model, Words words) {
		String limit = words.number(e.getBudget()), said;
		if (e.getGroundParents() == -1) { // no table is too large, but what they make together is
			said = words.get("askNetworkTooLarge", limit);
		} else if (e.getCells() == Long.MAX_VALUE) {
			said = words.get("askTableMuchTooLarge", asQuestion(e.getWhat(), model), limit);
		} else {
			said = words.get("askTableTooLarge", asQuestion(e.getWhat(), model), words.number(e.getCells()), limit);
		}
		if (e.getUnobserved().isEmpty()) {
			return canNarrow(e) ? said : said + " " + words.get("askFewer"); // else nothing would say what helps
		}
		List<String> labels = new ArrayList<String>();
		for (String label : e.getUnobserved()) {
			labels.add(withEntitiesAsEntered(label, model));
		}
		int many = labels.size();
		if (many == 1) {
			return said + " " + words.get("askUnobservedOne", labels.get(0));
		}
		// more would push the button out of sight; the details have them all
		String names = many <= NAMED ? String.join(", ", labels)
				: words.get("someAndMore", String.join(", ", labels.subList(0, NAMED)), many - NAMED);
		return said + " " + words.get("askUnobservedMany", many, names);
	}

	/** The engine can write an entity in other letters than the knowledge base has it (#3389). */
	static String asEntered(String name, MultiEntityBayesianNetwork model) {
		for (ObjectEntityInstance entity : model.getObjectEntityContainer().getListEntityInstances()) {
			if (entity.getName().equalsIgnoreCase(name)) {
				return entity.getName();
			}
		}
		return name;
	}

	private static String withEntitiesAsEntered(String label, MultiEntityBayesianNetwork model) {
		int open = label.indexOf('(');
		if (open < 0 || !label.endsWith(")")) {
			return label;
		}
		List<String> entities = new ArrayList<String>();
		for (String entity : label.substring(open + 1, label.length() - 1).split(", ")) {
			entities.add(asEntered(entity, model));
		}
		return label.substring(0, open + 1) + String.join(", ", entities) + ")";
	}

	/** @return whether the number that the engine names can be given the steps that it says, as the model is now */
	static boolean canNarrow(SSBNTableTooLargeException e) {
		ResidentNode node = e.getNodeToNarrow();
		// a number given in shares has their steps, and its page has Steps off
		return node != null && node.getNumber() != null && node.getNumber().getWantedBins() > e.getFewerSteps() && !NumberEdits.hasShares(node);
	}

	/**
	 * @return what the panel can help with: a table that is too large, an uncertain finding next to a number, or an algorithm that doesn't know
	 *         numbers; null if the problem is none of these
	 */
	static Throwable helpFor(Throwable problem) {
		for (Throwable e = problem; e != null; e = e.getCause()) {
			if (e instanceof ExplainedProblem) {
				return e;
			}
		}
		for (Throwable e = problem; e != null; e = e.getCause()) {
			if (e instanceof SSBNTableTooLargeException || e instanceof UncertainFindingWithNumberException
					|| e instanceof NumberNotAnsweredException && ((NumberNotAnsweredException) e).anotherAlgorithmCan()) {
				return e;
			}
		}
		return null;
	}

	/** @return a node of the network as a question is written: <code>DangerToSelf(ST0, T0)</code> for <code>DangerToSelf__ST0_T0</code> */
	static String asQuestion(String name, MultiEntityBayesianNetwork model) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (name.startsWith(node.getName() + "__")) {
					String arguments = name.substring(node.getName().length() + 2);
					int count = node.getOrdinaryVariableList().size();
					if (count == 0 && arguments.isEmpty()) {
						return node.getName();
					}
					List<String> entities = split(arguments, count, model);
					if (entities != null) {
						return node.getName() + "(" + String.join(", ", entities) + ")";
					}
				}
			}
		}
		return name;
	}

	/** An entity's name can have a <code>_</code> too, so the parts must be entities of the model. @return null if they can't be told apart */
	private static List<String> split(String names, int count, MultiEntityBayesianNetwork model) {
		if (count == 1) {
			return new ArrayList<String>(Collections.singletonList(names));
		}
		for (int i = names.indexOf('_'); i > 0; i = names.indexOf('_', i + 1)) {
			String first = names.substring(0, i);
			boolean known = false;
			for (ObjectEntityInstance entity : model.getObjectEntityContainer().getListEntityInstances()) {
				known |= entity.getName().equalsIgnoreCase(first);
			}
			List<String> rest = known ? split(names.substring(i + 1), count - 1, model) : null;
			if (rest != null) {
				rest.add(0, first);
				return rest;
			}
		}
		return null;
	}

	/**
	 * The engine's exceptions seldom say where they come from, but their messages name the node, with or without its entities.
	 *
	 * @return the MFrag that the problem is in; null if nothing says which
	 */
	static MFrag mfragOf(Throwable problem, MultiEntityBayesianNetwork model) {
		ResidentNode node = nodeOf(problem, model);
		return node == null ? mfragOfCondition(problem) : node.getMFrag();
	}

	private static MFrag mfragOfCondition(Throwable problem) {
		for (Throwable e = problem; e != null; e = e.getCause()) {
			ContextNode condition = e instanceof MFragContextFailException ? ((MFragContextFailException) e).getContextNode() : null;
			if (condition != null && condition.getMFrag() != null) {
				return condition.getMFrag();
			}
		}
		return null;
	}

	/** @return the node that the problem names: the nearest to the cause, and there the first; null if none is, or if a condition failed */
	private static ResidentNode nodeOf(Throwable problem, MultiEntityBayesianNetwork model) {
		if (mfragOfCondition(problem) != null) {
			return null;
		}
		ResidentNode found = null;
		for (Throwable e = problem; e != null; e = e.getCause()) {
			String text = e.getMessage() == null ? "" : e.getMessage();
			int first = Integer.MAX_VALUE;
			for (MFrag mfrag : model.getDomainMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					int at = indexOf(node.getName(), text);
					if (at >= 0 && at < first) {
						first = at;
						found = node;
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
