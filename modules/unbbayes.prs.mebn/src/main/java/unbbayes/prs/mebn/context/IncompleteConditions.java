package unbbayes.prs.mebn.context;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.exception.IncompleteConditionException;
import unbbayes.util.ResourceController;

/**
 * The conditions (formulas of context nodes) of a model in which something is missing (#3545). Up to version 1.23.0, the MEBN
 * module left states, entities and the variables of &#8704; and &#8707; out of the file. Such a model opens, and the user has to
 * hear which conditions to write again; what was there isn't guessed.
 */
public final class IncompleteConditions {

	private static final int LONGEST_LIST = 8;
	private static final int LONGEST_LINE = 90;

	private IncompleteConditions() { }

	/** @return whether the context node's condition can be asked about */
	public static boolean isComplete(ContextNode context) {
		return context.getFormulaTree() != null && context.getFormulaTree().isComplete();
	}

	/** @return the context nodes whose condition isn't complete, in the order of the model */
	public static List<ContextNode> in(MultiEntityBayesianNetwork mebn) {
		List<ContextNode> incomplete = new ArrayList<ContextNode>();
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			for (ContextNode context : mFrag.getContextNodeList()) {
				if (!isComplete(context)) {
					incomplete.add(context);
				}
			}
		}
		return incomplete;
	}

	/**
	 * @return what to tell the user after a model was opened, with the MFrag and the name of each condition that has to be written
	 *         again; it has several lines. Null when every condition is complete
	 */
	public static String message(MultiEntityBayesianNetwork mebn) {
		List<ContextNode> incomplete = in(mebn);
		if (incomplete.isEmpty()) {
			return null;
		}
		ResourceBundle words = words();
		StringBuilder message = new StringBuilder(words.getString("IncompleteConditions"));
		int shown = incomplete.size() > LONGEST_LIST ? LONGEST_LIST - 1 : incomplete.size();
		for (ContextNode context : incomplete.subList(0, shown)) {
			String line = MessageFormat.format(words.getString("IncompleteConditionLine"), context.getName(),
					context.getMFrag().getName(), text(context));
			message.append('\n').append(line.length() <= LONGEST_LINE ? line : line.substring(0, LONGEST_LINE - 1) + "\u2026");
		}
		if (shown < incomplete.size()) {
			message.append('\n').append(MessageFormat.format(words.getString("IncompleteConditionsMore"), incomplete.size() - shown));
		}
		return message.append('\n').append(words.getString("IncompleteConditionsRepair")).toString();
	}

	/**
	 * Stops a question that needs a condition in which something is missing. Without this, the reasoner gets half a formula, and
	 * its answer looks like a real one.
	 *
	 * @throws IncompleteConditionException naming the MFrag and the context node
	 */
	public static void check(ContextNode context) {
		if (!isComplete(context)) {
			throw new IncompleteConditionException(MessageFormat.format(words().getString("IncompleteConditionInQuestion"),
					context.getName(), context.getMFrag() == null ? "" : context.getMFrag().getName(), text(context)));
		}
	}

	/** What is left of the condition; a blank one shows as &#8230; */
	private static String text(ContextNode context) {
		String text = context.getFormulaTree() == null ? "" : context.getFormulaTree().getFormulaViewText().trim();
		return text.isEmpty() ? "\u2026" : text;
	}

	private static ResourceBundle words() {
		return ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());
	}
}
