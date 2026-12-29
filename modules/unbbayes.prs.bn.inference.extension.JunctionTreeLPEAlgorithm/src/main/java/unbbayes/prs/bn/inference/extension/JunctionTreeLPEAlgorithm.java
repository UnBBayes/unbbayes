/**
 * 
 */
package unbbayes.prs.bn.inference.extension;

import unbbayes.controller.resources.ControllerResources;
import unbbayes.util.ResourceController;

import java.util.Date;
import java.util.Map;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.DefaultJunctionTreeBuilder;
import unbbayes.prs.bn.IJunctionTreeBuilder;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;

/**
 * @author Shou Matsumoto
 *
 */
public class JunctionTreeLPEAlgorithm extends JunctionTreeMAPAlgorithm {


	/** Default value of {@link #getDefaultJunctionTreeBuilder()} */
	public static final IJunctionTreeBuilder DEFAULT_MIN_PROPAGATION_JUNCTION_TREE_BUILDER = new DefaultJunctionTreeBuilder(MinProductJunctionTree.class);

	/** Two combinations tie if their probabilities differ by less than this part. */
	private static final double TIE = 1e-5;

	/**
	 * Default constructor is public just to allow the plugin infrastructure to
	 * instantiate this class easily. However, use {@link #JunctionTreeLPEAlgorithm(ProbabilisticNetwork)}
	 * when possible.
	 */
	public JunctionTreeLPEAlgorithm() {
		this(null);
	}

	/**
	 * Constructor initializing fields.
	 * @param net
	 */
	public JunctionTreeLPEAlgorithm(ProbabilisticNetwork net) {
		super(net);
		// initialize default junction tree with a min-product operator
		this.setDefaultJunctionTreeBuilder(DEFAULT_MIN_PROPAGATION_JUNCTION_TREE_BUILDER);
	}
	

	/**
	 * Marks the least probable explanation on the nodes: its states get 100%.
	 * @param network : its nodes have, for each state, the probability of the least probable combination with that state
	 * (see {@link #updateMarginals(Graph)}), and 0 if no combination with it is possible.
	 * @param isToCalculateRelativeProb : if true, the nodes show the numbers of {@link #markStates(TreeVariable, Integer)}.
	 * If false, the least probable explanation is entered as findings and propagated.
	 */
	protected void markMPEAs100Percent(Graph network, boolean isToCalculateRelativeProb) {
		Map<INode, Integer> explanation = null;
		if (network instanceof SingleEntityNetwork) {
			SingleEntityNetwork singleEntityNetwork = (SingleEntityNetwork) network;
			IExplanationJunctionTree jt = (IExplanationJunctionTree) singleEntityNetwork.getJunctionTree();
			explanation = jt.calculateExplanation(singleEntityNetwork, this).iterator().next();
		}
		if (isToCalculateRelativeProb) {
			for (Node node : network.getNodes()) {
				if (node instanceof TreeVariable) {
					markStates((TreeVariable) node, explanation == null ? null : explanation.get(node));
				}
			}
		}
		// recalculate joint probability
		if ((network instanceof SingleEntityNetwork)) {
			try {
				SingleEntityNetwork singleEntityNetwork = (SingleEntityNetwork) network;
				if (!isToCalculateRelativeProb) {
					// Reset evidence in order to allow changes in node which already had a different evidence set
					this.reset();
					// Enter the list of evidence again
//					for (String name : evidenceMap.keySet()) {
//						((TreeVariable)singleEntityNetwork.getNode(name)).addFinding(evidenceMap.get(name));
//					}
					for (INode inode : explanation.keySet()) {
						if (inode instanceof TreeVariable) {
							TreeVariable node = (TreeVariable) inode;
							node.addFinding(explanation.get(node));
						}
					}
					// Enter the likelihood 
//					for (String name : likelihoodMap.keySet()) {
//						float[] likelihood = new float[likelihoodMap.get(name).length];
//						for (int i = 0; i < likelihood.length; i++) {
//							likelihood[i] = likelihoodMap.get(name)[i];
//						}
//						((TreeVariable)singleEntityNetwork.getNode(name)).addLikeliHood(likelihood);
//					}
					// Finally propagate evidence
					singleEntityNetwork.updateEvidences();
					// update status
					if (getStatusLine() != null) {
						// if there is a window, update status label
						float totalEstimateProb = this.getNet().PET();
						getStatusLine().accept(ResourceController.newInstance().getBundle(ControllerResources.class.getName())
								.getString("statusEvidenceProbabilistic")
								+ (totalEstimateProb * 100.0) + "%");
					}
				} else {
					// display explanation
					String explMessage = "\n\n[" + new Date() + "] " + LPEText.get("lpeLabel") + ": \n\n";
					String simpleMessage = LPEText.get("lpeLabel") + " = {";
					for (INode node : explanation.keySet()) {
						explMessage += "\t" + node + " = " + node.getStateAt(explanation.get(node)) + "; \n";
						simpleMessage += node.getName() + " = " + node.getStateAt(explanation.get(node)) + "; ";
					}
					explMessage = explMessage.substring(0, explMessage.lastIndexOf("\n"));	// remove last \n
					explMessage += "\n";
					simpleMessage = simpleMessage.substring(0, simpleMessage.lastIndexOf(";"));	// remove last ';'
					simpleMessage += " }";
					if (getStatusLine() != null) {
						// if there is a window, update status label
						getStatusLine().accept(simpleMessage);
						try {
							// use wrapper to extract the log manager and update network log.
							singleEntityNetwork.getLogManager().append(explMessage);
							// show network log (click the "show log" button)
//							this.getMediator().getScreen().getNetWindowCompilation().getLog().doClick();
						} catch (Exception e) {
							try {
								Debug.println(getClass(), "Could not update log" ,e);
							} catch (Throwable t) {
								t.printStackTrace();
							}
						}
					}
					Debug.println(explMessage);
				}
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}
	}

	/**
	 * Shows the state of the least probable explanation at 100%, and any other state at <i>least / p</i>: how probable the
	 * least probable combination is, compared with the least probable one that has this state. So a state that ties also gets
	 * 100%, and one that is not possible, for example because a finding excludes it, 0%. {@link JunctionTreeMAPAlgorithm}
	 * shows the most probable explanation in the same way.
	 * <p>
	 * It was <i>(1 - p) / (1 - least)</i>, which is 1 for every very small p, and 0 / 0 if the only possible state has p = 1
	 * (#4333).
	 * @param node : its numbers are replaced
	 * @param explained : index of the node's state in the least probable explanation; null if it is not known
	 */
	private static void markStates(TreeVariable node, Integer explained) {
		double least = Double.POSITIVE_INFINITY;
		for (int i = 0; i < node.getStatesSize(); i++) {
			float p = node.getMarginalAt(i);
			if (p > 0 && p < least) {
				least = p;
			}
		}
		for (int i = 0; i < node.getStatesSize(); i++) {
			float p = node.getMarginalAt(i);
			double shown = p > 0 ? least / p : 0;
			// combinations that tie can differ in the last digits, because their numbers were multiplied in another order
			boolean isLeast = shown > 1 - TIE || (explained != null && explained == i);
			node.setMarginalAt(i, isLeast ? 1 : (float) shown);
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getDescription()
	 */
	public String getDescription() {
		return LPEText.get("lpeAlgorithmDescription");
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getName()
	 */
	public String getName() {
		return LPEText.get("lpeAlgorithmName");
	}

//	/* (non-Javadoc)
//	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#reset()
//	 */
//	public void reset() {
//		super.reset();
//		InferenceAlgorithmOptionPanel bkp = this.getOptionPanel();	// backup the option panel
//		this.setOptionPanel(null);	// setting option panel to null disables access to GUI (so, log will be disabled)
//		this.propagate();	// propagate with log disabled
//		this.setOptionPanel(bkp);	// restore backup
//	}

	

	@Override
	public boolean isLeastProbableExplanation() {
		return true;
	}
}
