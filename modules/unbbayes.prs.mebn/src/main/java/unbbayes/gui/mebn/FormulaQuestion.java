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
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.util.ResourceController;

/**
 * The question before something is deleted that the formula of a context node names (#3245). Without a resident node, the model
 * can't be saved any more. Without a variable, the same can happen, or the formula is saved with a gap in its arguments.
 */
public final class FormulaQuestion {

	private static final int LONGEST_LIST = 8;
	private static final int LONGEST_LINE = 90;

	private FormulaQuestion() { }

	/**
	 * @param deleted nodes and MFrags of one model that are about to be deleted together. Anything else in it is ignored
	 * @return the question, which has several lines; null when no formula that stays names one of them, so there is nothing to ask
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
		Set<String> named = new LinkedHashSet<String>();
		List<String> lines = new ArrayList<String>();
		for (MFrag mfrag : any.getMultiEntityBayesianNetwork().getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				if (gone.contains(context) || context.getFormulaTree() == null) {
					continue;
				}
				boolean names = false;
				for (Node node : context.getFormulaTree().getNamedNodes()) {
					if (gone.contains(node)) {
						named.add(node.getName());
						names = true;
					}
				}
				if (names) {
					lines.add(shorten(MessageFormat.format(words.getString("formulaOfContextNode"), context.getName(),
							mfrag.getName(), context.getFormulaTree().getFormulaViewText())));
				}
			}
		}
		if (lines.isEmpty()) {
			return null;
		}
		StringBuilder question = new StringBuilder(shorten(
				MessageFormat.format(words.getString("deletedNodeInFormulas"), String.join(", ", named))));
		int shown = lines.size() > LONGEST_LIST ? LONGEST_LIST - 1 : lines.size();
		for (String line : lines.subList(0, shown)) {
			question.append('\n').append(line);
		}
		if (shown < lines.size()) {
			question.append('\n').append(MessageFormat.format(words.getString("moreFormulas"), lines.size() - shown));
		}
		return question.append('\n').append(words.getString("deleteAndRepair")).toString();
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
