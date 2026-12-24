package unbbayes.gui.mebn;

import java.awt.Component;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.JOptionPane;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IMultiEntityNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.util.ResourceController;

/**
 * The question before something is deleted that the formula of a context node names (#3245). Without a resident node, the model
 * can't be saved any more. Without a variable, the same can happen, or the formula is saved with a gap in its arguments.
 * <p>
 * A resident node loses the argument whose variable is deleted, and then every formula and input node that uses the node loses
 * it too, also in other MFrags (#3323). The model can be saved, but it says something else, so this is asked as well.
 */
public final class FormulaQuestion {

	private static final int LONGEST_LIST = 8;
	private static final int LONGEST_LINE = 90;

	private FormulaQuestion() { }

	/**
	 * @param deleted nodes and MFrags of one model that are about to be deleted together. Anything else in it is ignored
	 * @return the question, which has several lines; null when no formula that stays names one of them, and no formula or input
	 *         node that stays loses an argument, so there is nothing to ask
	 */
	public static String about(Collection<?> deleted) {
		Set<Object> gone = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>()); // nodes with one name are equal
		MFrag any = null;
		for (Object element : deleted) {
			if (element instanceof MFrag) {
				any = (MFrag) element;
				gone.addAll(any.getResidentNodeList());
				gone.addAll(any.getOrdinaryVariableList());
				gone.addAll(any.getContextNodeList());
				gone.addAll(any.getInputNodeList());
			} else if (element instanceof IMultiEntityNode || element instanceof OrdinaryVariable) {
				any = element instanceof OrdinaryVariable ? ((OrdinaryVariable) element).getMFrag()
						: ((IMultiEntityNode) element).getMFrag();
				gone.add(element);
			}
		}
		if (any == null) {
			return null;
		}
		ResourceBundle words = ResourceController.newInstance().getBundle(
				unbbayes.gui.mebn.resources.Resources.class.getName());
		List<MFrag> mfrags = any.getMultiEntityBayesianNetwork().getDomainMFragList();
		Set<String> variables = new LinkedHashSet<String>();
		Set<Object> shorter = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>()); // residents that lose an argument
		Set<String> shorterNames = new LinkedHashSet<String>();
		for (MFrag mfrag : mfrags) {
			for (ResidentNode resident : mfrag.getResidentNodeList()) {
				for (OrdinaryVariable argument : resident.getOrdinaryVariableList()) {
					if (gone.contains(argument) && !gone.contains(resident)) {
						variables.add(argument.getName());
						shorter.add(resident);
						shorterNames.add(resident.getName());
					}
				}
			}
		}
		Set<String> named = new LinkedHashSet<String>();
		List<String> lines = new ArrayList<String>();
		List<String> cut = new ArrayList<String>();
		for (MFrag mfrag : mfrags) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				if (gone.contains(context) || context.getFormulaTree() == null) {
					continue;
				}
				boolean names = false;
				boolean loses = false;
				for (Node node : context.getFormulaTree().getNamedNodes()) {
					if (gone.contains(node)) {
						named.add(node.getName());
						names = true;
					}
					loses |= shorter.contains(node);
				}
				if (names || loses) {
					(names ? lines : cut).add(line(words, context, mfrag, context.getFormulaTree().getFormulaViewText()));
				}
			}
			for (InputNode input : mfrag.getInputNodeList()) {
				if (!gone.contains(input) && shorter.contains(input.getInputInstanceOf())) {
					cut.add(line(words, input, mfrag, input.getLabel()));
				}
			}
		}
		if (lines.isEmpty() && cut.isEmpty()) {
			return null;
		}
		StringBuilder question = new StringBuilder();
		if (!cut.isEmpty()) {
			append(question, words, MessageFormat.format(words.getString("deletedArgument"), String.join(", ", variables),
					String.join(", ", shorterNames)), cut);
		}
		if (lines.isEmpty()) {
			return question.append(words.getString("deleteAndShorten")).toString();
		}
		append(question, words, MessageFormat.format(words.getString("deletedNodeInFormulas"), String.join(", ", named)), lines);
		return question.append(words.getString("deleteAndRepair")).toString();
	}

	private static String line(ResourceBundle words, Node node, MFrag mfrag, String text) {
		return shorten(MessageFormat.format(words.getString("formulaOfContextNode"), node.getName(), mfrag.getName(), text));
	}

	/** Adds a title and its list, each line with its end. */
	private static void append(StringBuilder question, ResourceBundle words, String title, List<String> lines) {
		for (String line : title.split("\n")) {
			question.append(shorten(line)).append('\n');
		}
		int shown = lines.size() > LONGEST_LIST ? LONGEST_LIST - 1 : lines.size();
		for (String line : lines.subList(0, shown)) {
			question.append(line).append('\n');
		}
		if (shown < lines.size()) {
			question.append(MessageFormat.format(words.getString("moreFormulas"), lines.size() - shown)).append('\n');
		}
	}

	/** A dialog doesn't wrap its lines. */
	private static String shorten(String line) {
		return line.length() <= LONGEST_LINE ? line : line.substring(0, LONGEST_LINE - 1) + "\u2026";
	}

	/** Asks in a dialog. <i>Cancel</i> has the focus; Esc and the close button are a no too. */
	static boolean ask(Component parent, String question) {
		ResourceBundle words = ResourceController.newInstance().getBundle(
				unbbayes.gui.mebn.resources.Resources.class.getName());
		Object[] answers = {words.getString("deleteAnyway"), words.getString("cancelDeleting")};
		return JOptionPane.showOptionDialog(parent, question, words.getString("warning"), JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.WARNING_MESSAGE, null, answers, answers[1]) == 0;
	}
}
