package unbbayes.prs.mebn;

import unbbayes.prs.Node;

/**
 * Node used in order to draw an MFrag in MTheory view.
 * 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @version 1.0 06/18/2011 - (feature:3317031)
 */
public class MFragNode extends Node {
	
	private static final long serialVersionUID = 4602471673250304773L;
	
	private MFrag mfrag;
	
	public MFragNode(MFrag mfrag) {
		this.mfrag = mfrag;
		this.setLabel(mfrag.getName());
	}

	// There is no specific type for this node 
	// Using 0, but it does not really matter
	public int getType() {
		return 0;
	}
	
	public MFrag getMfrag() {
		return mfrag;
	}

	public void setMfrag(MFrag mfrag) {
		this.mfrag = mfrag;
	}
	
	public String getName() {
		return mfrag.getName();
	}

}
