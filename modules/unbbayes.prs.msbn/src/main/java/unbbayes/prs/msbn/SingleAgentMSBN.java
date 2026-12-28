package unbbayes.prs.msbn;

import unbbayes.prs.bn.JunctionTreeAlgorithm;

/**
 * A multi-sectioned network. 
 * @author Michael S. Onishi
 */
public class SingleAgentMSBN extends AbstractMSBN {
	protected SubNetwork activeNet;

	private final SectionFindings findings = new SectionFindings(this);
	
	/**
	 * Creates a new multi-sectioned network with the specified id.
	 * @param id	the id of this multi-sectioned network
	 */
	public SingleAgentMSBN(String id) {
		super(id);
	}
	
	protected void initBeliefs() throws Exception {
		SubNetwork raiz = (SubNetwork) nets.get(0);		
		coletBeliefs(raiz);
		distributeBelief(raiz);
	}

	
	/**
	 * Shifts attention from the active sub-network to the specified sub-network, which then has the probabilities given the
	 * findings of all sections. Likelihoods on nodes that it shares move to it, so that they can be changed there.
	 * @param net	the subnetwork to shift attention.
	 * @throws unbbayes.prs.bn.ImpossibleEvidenceException if there is no answer for the findings of all sections together. The
	 *         findings stay, and the sections have their probabilities without findings
	 */
	public void shiftAttention(SubNetwork net) throws Exception {
		activeNet = net;
		findings.moveLikelihoods(net);
		findings.calculate(net);
	}

	/**
	 * Takes back the findings of every section (#3093). Each section then has its probabilities from before any finding.
	 */
	public void clearFindings() throws Exception {
		findings.clear();
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.msbn.AbstractMSBN#compile(unbbayes.prs.msbn.SubNetwork)
	 */
	@Override
	public void compile(SubNetwork activeNet) throws Exception {
		this.activeNet = activeNet;
		for (SubNetwork net : nets) {
			net.setFindings(null);
			new JunctionTreeAlgorithm(net).clearVirtualNodes(); // the nodes of likelihoods aren't the user's
		}
		super.compile(activeNet);
		findings.compiled();
		for (SubNetwork net : nets) {
			net.setFindings(findings);
		}
	}
	
	
	
}
