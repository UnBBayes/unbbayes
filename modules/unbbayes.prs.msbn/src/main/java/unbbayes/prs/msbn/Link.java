package unbbayes.prs.msbn;

import unbbayes.prs.SameName;
import java.util.ArrayList;

import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.SetToolkit;

/**
 * Link representing one Clique in the linkage tree.
 * It has references to the host cliques on the two adjacents
 * Sub-Networks.
 * Used by the Linkage class.
 * 
 * @author michael
 */
public class Link {	
	private Clique clique, v0, v1;
	private PotentialTable originalLinkTable;
	private PotentialTable newLinkTable;
	
	/**
	 * Constructs a new Link with the parameter clique as the 
	 * clique of this new link.
	 * 
	 * @param clique clique of this new link.	
	 */
	public Link(Clique clique) {
		this.clique = clique;
	}
	
	/**
	 * First pass to absorb
	 * @param naOrdem
	 */
	protected void absorbIn(boolean naOrdem) {
		Clique c2 = (naOrdem) ? v1 : v0;
		
		originalLinkTable = (PotentialTable) clique.getProbabilityFunction().clone();
				
		ArrayList<Node> toDie = SetToolkit.clone(c2.getNodes());
		SameName.removeAll(toDie, clique.getNodes());
		newLinkTable = 
			(PotentialTable) c2.getProbabilityFunction().clone();
			
		for (int i = toDie.size()-1; i >= 0; i--) {
			newLinkTable.removeVariable(toDie.get(i));
		}
		
		for (int i = clique.getProbabilityFunction().tableSize() - 1; i >= 0; i--) {
			clique.getProbabilityFunction().setValue(i, newLinkTable.getValue(i));
		}
	}
	
	/**
	 * Second pass to absorb.
	 * @param newRedTab the modified redundance table. (sepset in Linkage)
	 * @param oldRedTab the old redundance table. (sepset in Linkage) 
	 */
	protected void removeRedundancy(PotentialTable newRedTab, PotentialTable oldRedTab) {
		divide(newLinkTable, newRedTab);
		divide(originalLinkTable, oldRedTab);
	}

	/** Divides, and leaves 0 where both are 0: after a finding, what is impossible in the separator is impossible in the link (#201). */
	private static void divide(PotentialTable table, PotentialTable divisor) {
		boolean[] isImpossible = new boolean[table.tableSize()];
		for (int i = 0; i < isImpossible.length; i++) {
			isImpossible[i] = table.getValue(i) == 0;
		}
		table.opTab(divisor, PotentialTable.DIVISION_OPERATOR);
		for (int i = 0; i < isImpossible.length; i++) {
			if (isImpossible[i]) {
				table.setValue(i, 0);
			}
		}
	}
	
	/**
	 * Third pass to absorb.
	 * @param naOrdem
	 */
	protected void absorbOut(boolean naOrdem) {
		Clique c1 = (naOrdem) ? v0 : v1;
				
		newLinkTable.directOpTab(originalLinkTable, PotentialTable.DIVISION_OPERATOR);
		
		c1.getProbabilityFunction().opTab(newLinkTable, PotentialTable.PRODUCT_OPERATOR);		
	}
	
	/**
	 * Sets the host clique on the first.sub-network.
	 * @param v0 The host clique on the first.sub-network
	 */
	public void setHost0(Clique v0) {
		this.v0 = v0;
	}

	/**
	 * Sets the host clique on the second.sub-network.
	 * @param v1 the host clique on the second.sub-network.
	 */
	public void setHost1(Clique v1) {
		this.v1 = v1;
	}

	/**
	 * Returns the clique of this Link.
	 * @return Clique the clique of this Link.
	 */
	public Clique getClique() {
		return clique;
	}

	/**
	 * Returns the host clique on the first.sub-network.
	 * @return Clique the host clique on the first.sub-network.
	 */
	public Clique getHost0() {
		return v0;
	}

	/**
	 * Returns the host clique on the second.sub-network.
	 * @return Clique the host clique on the second.sub-network.
	 */
	public Clique getHost1() {
		return v1;
	}

	/**
	 * @see java.lang.Object#toString()
	 */
	public String toString() {
		return (v0 + "-> " + clique + "<- " + v1);
	}

}
