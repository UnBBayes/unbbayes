package unbbayes.gui.table.extension;

import java.awt.BorderLayout;
import java.awt.Dimension;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.TitledBorder;

import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.IGUIPotentialTableFactory;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Builds a panel to edit CPT of noisy-min/max/xor nodes
 * 
 * @author cardialfly
 */
public class SimpleICIPanelBuilder implements IProbabilityFunctionPanelBuilder {

	private Node node;

	private IGUIPotentialTableFactory guiTableFactory = new SimpleICIPotentialTableGUI(null);

	private Graph network;

	/**
	 * Default constructor must be public in order to allow plugin infrastructure to
	 * easily instantiate class
	 */
	public SimpleICIPanelBuilder() {
		// initialization of attributes should be performed with setters.
	}

	@Override
	public JPanel buildProbabilityFunctionEditionPanel() {
		JPanel ret = new JPanel(new BorderLayout(0, 0));
		Node tableOwner = getProbabilityFunctionOwner();
		if (tableOwner.getStatesSize() < 2 || tableOwner.getParentNodes().size() < 2) {
			// do not render panel if we cannot use noisy-max at all
			ret.add(new JLabel("This version requires at least 2 parents and 2 states for ICI distribution."),
					BorderLayout.CENTER);
		} else if (tableOwner instanceof ProbabilisticNode) {
			// build the noisy min/max/xor table GUI by using a factory
			IGUIPotentialTableFactory factory = getGUITableFactory();
			factory.setPotentialTable(((ProbabilisticNode) tableOwner).getProbabilityFunction());
			IGUIPotentialTable table = factory.makeTable();
			ret.add(table.getTopComponent(), BorderLayout.CENTER);
			ret.setSize(table.getTable().getWidth(), table.getTable().getHeight() + 70);
			ret.setPreferredSize(new Dimension(table.getTable().getWidth(), table.getTable().getHeight() + 70));
			ret.setBorder(new TitledBorder(
					"Select a distribution and provide its parameters. Pressing \"Confirm\" will overwrite the original conditional probability table."));
			ret.setToolTipText(
					"Parents' null states are assumed to be their 1st states, and node's last state will be automatically set to 1-previous values.");
		}
		return ret;
	}

	@Override
	public void setProbabilityFunctionOwner(Node node) {
		this.node = node;
	}

	@Override
	public Node getProbabilityFunctionOwner() {
		return node;
	}

	/**
	 * @return the factory
	 */
	public IGUIPotentialTableFactory getGUITableFactory() {
		return guiTableFactory;
	}

	/**
	 * @param factory the factory to set
	 */
	public void setGUITableFactory(IGUIPotentialTableFactory factory) {
		this.guiTableFactory = factory;
	}

	@Override
	public void setNetwork(Graph network) {
		this.network = network;
	}

	/**
	 * @return the network set with {@link #setNetwork(Graph)}
	 */
	public Graph getNetwork() {
		return this.network;
	}

}
