package unbbayes.gui.table.extension;

import java.awt.BorderLayout;
import java.awt.Dimension;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.TitledBorder;

import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.IGUIPotentialTableFactory;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Builds a panel to edit CPT of noisy OR+/OR- (noisy-or with nodes with
 * negative influence)
 * 
 * @author cardialfly
 */
public class NoisyOrPlusMinusPanelBuilder extends SimpleICIPanelBuilder {

	/**
	 * Default constructor must be public in order to allow plugin infrastructure to
	 * easily instantiate class
	 */
	public NoisyOrPlusMinusPanelBuilder() {
		setGUITableFactory(new NoisyORPlusMinusPotentialTableGUI(null));
	}

	@Override
	public JPanel buildProbabilityFunctionEditionPanel() {
		
		// extract node
		Node node = getProbabilityFunctionOwner();
		
		// check if parents are all booleans
		boolean isBooleanNode = true;
		for (INode parent : node.getParentNodes()) {
			if (parent.getStatesSize() != 2) {
				isBooleanNode = false;
				break;
			}
		}
		
		// if non-boolean, then just show label with message
		if (node.getStatesSize() != 2 || !isBooleanNode) {
			JPanel ret = new JPanel(new BorderLayout(0, 0));
			// do not render panel if we cannot use noisy-OR
			ret.add(new JLabel("This function can only be applied to boolean nodes with boolean parents."), BorderLayout.CENTER);
			return ret;
		}
		
		// delegate to superclass
		return super.buildProbabilityFunctionEditionPanel();
	}
}