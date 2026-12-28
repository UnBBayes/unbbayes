package unbbayes.gui.mebn;

import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.util.ResourceController;

/** Tells the user which tables keep the old name of a resident node or variable that was renamed (#3253, #3472). */
public final class TablesLeft {

	private static final int LONGEST_LIST = 8;

	private TablesLeft() { }

	/**
	 * @param oldName what the node or variable was called
	 * @param renamed the node or variable, with its new name
	 * @param inModel the nodes whose tables keep the old name in the model
	 * @param inWindows those whose tables keep it in an open window
	 * @return the message, which has several lines; null if there is nothing to tell
	 */
	public static String message(String oldName, Node renamed, Collection<ResidentNode> inModel,
			Collection<ResidentNode> inWindows) {
		Set<ResidentNode> nodes = Collections.newSetFromMap(new IdentityHashMap<ResidentNode, Boolean>());
		Set<String> lines = new LinkedHashSet<String>();
		ResourceBundle words = ResourceController.newInstance().getBundle(
				unbbayes.gui.mebn.resources.Resources.class.getName());
		for (Collection<ResidentNode> some : Arrays.asList(inModel, inWindows)) {
			for (ResidentNode node : some) {
				if (nodes.add(node)) {
					lines.add(MessageFormat.format(words.getString("tableOfNode"), node.getName(), node.getMFrag().getName()));
				}
			}
		}
		if (lines.isEmpty()) {
			return null;
		}
		StringBuilder message = new StringBuilder(MessageFormat.format(words.getString("tablesLeft"), oldName, renamed.getName()));
		int shown = lines.size() > LONGEST_LIST ? LONGEST_LIST - 1 : lines.size();
		lines.stream().limit(shown).forEach(line -> message.append('\n').append(line));
		if (shown < lines.size()) {
			message.append('\n').append(MessageFormat.format(words.getString("moreFormulas"), lines.size() - shown));
		}
		return message.append('\n').append(words.getString("tablesLeftRepair")).toString();
	}
}
