package unbbayes.gui.util.commands;

import unbbayes.prs.Node;

/**
 * Common interface for updating labels of nodes.
 * 
 * @author cardialfly
 */
public interface LabelUpdaterCommand {

	/**
	 * Performs updates/changes to the label of the provided node.
	 * 
	 * @param node
	 * @see #isCompatible(Node)
	 */
	public void updateLabel(Node node);

	/**
	 * @param node
	 * @return true if node is compatible with this command. False otherwise.
	 */
	public boolean isCompatible(Node node);

}
