package unbbayes.prs.msbn;

import java.util.List;

/**
 * A multi-sectioned network. 
 * @author Michael S. Onishi
 */
public class SingleAgentMSBN extends AbstractMSBN {
	protected SubNetwork activeNet;
	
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
	 * Shifts attention from the active sub-network to the specified sub-network.
	 * @param net	the subnetwork to shift attention.
	 */
	public void shiftAttention(SubNetwork net) throws Exception {
		List caminho = activeNet.makePath(net);		
		for (int i = 1; i < caminho.size(); i++) {
			SubNetwork netAux = (SubNetwork) caminho.get(i);
			updateBelief(netAux, activeNet);
			activeNet = netAux;
		}
		
//		assert activeNet == net;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.msbn.AbstractMSBN#compile(unbbayes.prs.msbn.SubNetwork)
	 */
	@Override
	public void compile(SubNetwork activeNet) throws Exception {
		this.activeNet = activeNet;
		super.compile(activeNet);
	}
	
	
	
}
