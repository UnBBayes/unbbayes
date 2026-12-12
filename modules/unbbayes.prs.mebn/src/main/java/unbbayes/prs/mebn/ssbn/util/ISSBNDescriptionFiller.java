package unbbayes.prs.mebn.ssbn.util;

import unbbayes.prs.INode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * Common interface for filling
 * {@link unbbayes.prs.Node#setAlternativeLabel(String)} and
 * {@link unbbayes.prs.Node#setDescription(String)} in
 * {@link SSBN#getNetwork()}.
 * 
 * @author cardialfly
 */
public interface ISSBNDescriptionFiller {

	/**
	 * Attempts to populate static explanation text of the provided node.
	 * 
	 * @param node     : node to populate
	 * @param ssbnNode : reference to respective {@link SSBNNode} node
	 * @param ssbn     : {@link SSBN} containing the {@link SSBNNode}
	 */
	public void visitNode(INode node, SSBNNode ssbnNode, SSBN ssbn);

}
