package unbbayes.prs.msbn;

import unbbayes.prs.SameName;
import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.Separator;
import unbbayes.util.SetToolkit;

/**
 * Linkage tree separating two adjacents sub-networks.
 * @author Michael S. Onishi
 */
public class Linkage {
	private SubNetwork n1, n2;
	private  ArrayList<Node> nodes;
	
	private JunctionTree jt;
	private ArrayList<Link> linkList;
	
	/**
	 * Creates a new Linkage separating the two subnetworks.
	 * 
	 * @param n1 The parent sub-network.
	 * @param n2 The child sub-network
	 */
	public Linkage(SubNetwork n1, SubNetwork n2) {
		this.n1 = n1;
		this.n2 = n2;
		linkList = new ArrayList<Link>();
		n1.addAdjacent(n2);
		n2.setParent(n1);
		nodes = SetToolkit.intersection(n1.getNodes(), n2.getNodes());		
	}
	
	/**
	 * Must be called after the Junction Tree creation
	 */
	protected void makeLinkageTree() throws Exception {
		linkList.clear();
		jt = new JunctionTree();
		Clique root = (Clique) n1.getJunctionTree().getCliques().get(0);
		makeCliqueList(root);
		
		remove1stPass();
		
		remove2ndPass();
		
		/*
		root = (Clique) jt.getCliques().get(0);
		assert root.getParent() == null;
		*/
		
		
		assignV1();	
			
		
		// DEBUG-------------------
		for (int i = linkList.size()-1; i >=0; i--) {
			System.out.println("-------");			
			System.out.println(linkList.get(i));
			System.out.println("-------");			
		}
		System.out.println();
		// DEBUG-------------------
		
		initTables();
	}
	
	
	private void remove1stPass() {
		boolean retirou = true;
		while (retirou) {
			retirou = false;
			for (int i = linkList.size()-1; i>=0; i--) {
				Link link = linkList.get(i);
				Clique c = link.getClique();
				if (c.getChildrenSize() == 0) {
					// c is tree leaf					
					if (c.getNodes().size() == 0) {
						removeLink(link);
						retirou = true;
					} else {
						if (c.getParent() != null && SameName.containsAll(c.getParent().getNodes(), c.getNodes())) {
							removeLink(link);
							retirou = true;
						}	
					}
				}
			}
		}
	}
	
	private void remove2ndPass() {
		for (int i = linkList.size()-1; i >=0; i--) {
			Link link = linkList.get(i);
			Clique c = link.getClique();
			if (c.getParent() != null && SameName.containsAll(c.getParent().getNodes(), c.getNodes())) {
				removeLink(link);
				continue;																
			}
			
			for (int j = c.getChildrenSize()-1; j>=0; j--) {
				Clique c2 = c.getChildAt(j);
				if (SameName.containsAll(c2.getNodes(), c.getNodes())) {
					replaceWithChild(c, c2);
					removeLink(link);
					break;					
				}					
			}
		}
	}
	
	/**
	 * Puts a child into the place of its parent, which has only nodes of the child. If the parent's other children went to the
	 * parent's parent, or nowhere because the parent is the root, their separator would be lost, and the probabilities of its
	 * nodes would count twice (#201).
	 */
	private static void replaceWithChild(Clique c, Clique child) {
		for (int i = c.getChildrenSize()-1; i>=0; i--) {
			Clique other = c.getChildAt(i);
			if (other != child) {
				c.removeChild(other);
				child.addChild(other);
				other.setParent(child);
			}
		}
		if (c.getParent() == null) {
			c.removeChild(child);
			child.setParent(null);
		}
	}
	
	private void assignV1() {
		List cliquesN2 = n2.getJunctionTree().getCliques();
		for (int i = linkList.size()-1; i >=0; i--) {
			Link link = linkList.get(i);
			Clique c = link.getClique();
			for (int j = cliquesN2.size()-1; j>=0; j--) {
				Clique c2 = (Clique) cliquesN2.get(j);
				if (SameName.containsAll(c2.getNodes(), c.getNodes())) {
					link.setHost1(c2);
					break;
				}
			}
		}
	}
	
	private void initTables() throws Exception {
		insertSeparators();
				
		for (int i = linkList.size()-1; i >=0; i--) {
			Link l = linkList.get(i);
			Clique c = l.getClique();
			PotentialTable tab = c.getProbabilityFunction();
			for (int j = 0; j < c.getNodes().size(); j++) {
				tab.addVariable(c.getNodes().get(j));
			}
		}

		
		for (int k = jt.getSeparatorsSize() - 1; k >= 0; k--) {
			Separator auxSep = (Separator) jt.getSeparatorAt(k);
			PotentialTable tab = auxSep.getProbabilityFunction();
			for (int c = 0; c < auxSep.getNodes().size(); c++) {
				tab.addVariable(auxSep.getNodes().get(c));
			}
		}
		resetTables();
	}

	/** Nothing has passed between the two sections yet. */
	void resetTables() {
		for (Link link : linkList) {
			link.getClique().getProbabilityFunction().fillTable(1);
		}
		for (int i = jt.getSeparatorsSize() - 1; i >= 0; i--) {
			jt.getSeparatorAt(i).getProbabilityFunction().fillTable(1);
		}
	}
	
	private void insertSeparators() {
		for (int i = jt.getCliques().size()-1; i>=0; i--) {
			Clique c = (Clique) jt.getCliques().get(i);
			for (int j = c.getChildrenSize()-1; j>=0; j--) {			
				Separator sep = new Separator(c, c.getChildAt(j), false);
				sep.setNodes(SetToolkit.intersection(c.getNodes(), c.getChildAt(j).getNodes()));
				jt.addSeparator(sep);
			} 
		}
	}
	
	private void removeLink(Link l) {
		linkList.remove(l);
		Clique c = l.getClique();
		jt.getCliques().remove(c);
				
		if (c.getParent() != null) {
			c.getParent().removeChild(c);						
			for (int i = c.getChildrenSize()-1; i>=0; i--) {
				Clique child = c.getChildAt(i);				
				c.getParent().addChild(child);
				child.setParent(c.getParent());
			}
		}
	}
	
	
	/**
	 * Makes the tree with DFS.
	 */ 
	private Clique makeCliqueList(Clique c) {
		Clique cliqueClone = new Clique();
		cliqueClone.getNodes().addAll(SetToolkit.intersection(c.getNodes(), nodes));
		Link l = new Link(cliqueClone);
		l.setHost0(c);
		linkList.add(l);
		jt.getCliques().add(cliqueClone);
		for (int i = c.getChildrenSize()-1; i>=0; i--) {
			Clique c2 = makeCliqueList(c.getChildAt(i));
			c2.setParent(cliqueClone);
			cliqueClone.addChild(c2);
		}
		return cliqueClone;
	}
	
	
	/**
	 * Returns the parent subnetwork of this Linkage.
	 * @return the parent subnetwork of this Linkage.
	 */
	public SubNetwork getNet1() {
		return n1;
	}

	/**
	 * Returns the child subnetwork of this Linkage.
	 * @return the child subnetwork of this Linkage.
	 */
	public SubNetwork getNet2() {
		return n2;
	}
	
	
	protected void absorb(boolean naOrdem) throws Exception {
		int treeSize = linkList.size();
		
		for (int i = 0; i < treeSize; i++) {
			Link l = linkList.get(i);
			l.absorbIn(naOrdem);
		}
		
		removeRedundance();
		
		for (int i = 0; i < treeSize; i++) {		
			Link l = linkList.get(i);
			l.absorbOut(naOrdem);
		}
		
		SubNetwork net = (naOrdem) ? n1 : n2;
		net.getJunctionTree().consistency();
		net.updateMarginais();
	}

	private void removeRedundance() {
		for (int i = jt.getSeparatorsSize()-1; i >=0; i--) {
			Separator sep = jt.getSeparatorAt(i);
			if (sep.getNodes().isEmpty()) {
				continue; // the two parts share nothing, so nothing counts twice
			}
			PotentialTable oldRedTab = (PotentialTable) sep.getProbabilityFunction().clone();
			
			 ArrayList<Node> toDie = SetToolkit.clone(sep.getClique2().getNodes());
			SameName.removeAll(toDie, sep.getNodes());
			PotentialTable tA =
				(PotentialTable) sep.getClique2().getProbabilityFunction().clone();
				
			for (int j = toDie.size()-1; j >= 0; j--) {
				tA.removeVariable(toDie.get(j));
			}
			
			for (int j = tA.tableSize()-1; j>=0; j--) {
				sep.getProbabilityFunction().setValue(j, tA.getValue(j));								
			}
			
			for (int j = linkList.size()-1; j>=0; j--) {
				Link l = linkList.get(j);
				if (l.getClique() == sep.getClique2()) {
					l.removeRedundancy(tA, oldRedTab);					
					break;					
				}
			}
		}
	}
}
