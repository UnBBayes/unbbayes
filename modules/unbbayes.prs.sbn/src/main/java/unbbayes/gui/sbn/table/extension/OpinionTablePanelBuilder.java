package unbbayes.gui.sbn.table.extension;

import javax.swing.JPanel;

import unbbayes.gui.table.IGUIPotentialTableFactory;
import unbbayes.gui.table.extension.CountTablePanelBuilder;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;

/**
 * <p>
 * Builder of a panel for probabilistic nodes so that we can edit the table of
 * Subjective Logic's opinions instead of relative frequency (probabilities) to
 * model second-order uncertainty.
 * </p>
 * 
 * <p>
 * An opinion is a tuple of (state1, state2, ..., stateN, uncertainty,
 * baseRate), in which:
 * <ul>
 * <li>state1,...,stateN : these are beliefs on each possible values/states of
 * the random variable.</li>
 * <li>uncertainty : amount of uncommitted belief, also interpreted as epistemic
 * uncertainty. The sum of all beliefs (including this uncommitted belief)
 * should be 1.</li>
 * <li>baseRate : prior probability in the absence of beliefs in
 * state1,...,stateN. This can be uniform by default.</li>
 * </ul>
 * </p>
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 *
 */
public class OpinionTablePanelBuilder extends CountTablePanelBuilder {

	/**
	 * Default constructor must be kept public so that the plug-in library can
	 * instantiate it.
	 */
	public OpinionTablePanelBuilder() {
		// Auto-generated constructor stub
	}

	@Override
	public void setProbabilityFunctionOwner(Node node) {
		// TODO Auto-generated method stub
		super.setProbabilityFunctionOwner(node);
	}

	@Override
	public Node getProbabilityFunctionOwner() {
		// TODO Auto-generated method stub
		return super.getProbabilityFunctionOwner();
	}

	@Override
	public JPanel buildProbabilityFunctionEditionPanel() {
		// TODO Auto-generated method stub
		return super.buildProbabilityFunctionEditionPanel();
	}

	@Override
	public PotentialTable getCountTable() {
		// TODO Auto-generated method stub
		return super.getCountTable();
	}

	@Override
	public PotentialTable getProbTable() {
		// TODO Auto-generated method stub
		return super.getProbTable();
	}

	@Override
	public synchronized IGUIPotentialTableFactory getGuiTableFactory() {
		// TODO Auto-generated method stub
		return super.getGuiTableFactory();
	}

	@Override
	public synchronized void setGuiTableFactory(IGUIPotentialTableFactory guiTableFactory) {
		// TODO Auto-generated method stub
		super.setGuiTableFactory(guiTableFactory);
	}

	@Override
	public void setNetwork(Graph network) {
		// TODO Auto-generated method stub
		super.setNetwork(network);
	}

	@Override
	public Graph getNetwork() {
		// TODO Auto-generated method stub
		return super.getNetwork();
	}


}
