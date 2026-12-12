package unbbayes.simulation.montecarlo.yaml.model;

import java.util.List;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;

/**
 * @author Alexandre B Barreto <adebarro@gmu.edu>
 * 
 */
public class ADGBNEntityFactory {

	public static ProbabilisticNode createProbabilisticNode(String name, String label, String description, String type,
			List<String> stateL) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setLabel(label);
		node.setDescription(description);
		node.setAlternativeLabel(type);
		for (String state : stateL) {
			node.appendState(state);
		}
		
		return node;
	}
	
	/**
	 * This method update the cpt using a hard code method. In this method the cpt
	 * is build using follow procedure.
	 * 
	 * Ex. p1 2 states and there is no father
	 * 
	 * | state 1 | p1 state1 | 0 | p1 state2 | 1 | p1 state3 | 2 |
	 * 
	 * Ex. (p2 && p3) |p1 p1 (3 states) p2 (2 states) p3 (2 states)
	 * 
	 * | n2 - state1 | n2_state2 | |n1 state1|n1-state2 |n1 state1| n1-state2 | p1
	 * state 1 | 0 | 3 | 6 | 9 | p1 state 2 | 1 | 4 | 7 | 10 | p1 state 3 | 2 | 5 |
	 * 8 | 11 |
	 * 
	 * Ex. (p2 && p3) |p1 p1 (2 states) p2 (2 states) p3 (2 states)
	 * 
	 * | n2 - state1 | n2_state2 | |n1 state1|n1-state2 |n1 state1| n1-state2 | p1
	 * state 1 | 0 | 2 | 4 | 6 | p1 state 2 | 1 | 3 | 5 | 7 |
	 * 
	 * 
	 * After it all node has their cpt set.
	 * 
	 * @param list of nodes and a probabilistic network
	 */
	public static void setCPT(ProbabilisticNode node, ProbabilisticNetwork bn, float[] cpt) {
		PotentialTable cptTb = node.getProbabilityFunction();
		for (int i = 0; i < cpt.length; i++) {
			if (i < cptTb.tableSize())
				cptTb.setValue(i, cpt[i]);
			else
				cptTb.addValueAt(i, cpt[i]);
		}
	}

	public static Edge createEdge(ProbabilisticNode node1, ProbabilisticNode node2) {
		Edge edge = new Edge(node1, node2);
		try {
			node1.addChild(node2);
			node2.addParent(node1);
		} catch (InvalidParentException e) {
			e.printStackTrace();
			return null;
		}
		return edge;
	}

	/**
	 * CPT methodology.
	 * 
	 * Ex. p1 3 states and there is no father
	 * 
	 * | state 1 | p1 state1 | 0 | p1 state2 | 1 | p1 state3 | 2 |
	 * 
	 * Ex. (p2 && p3) |p1 p1 (3 states) p2 (2 states) p3 (2 states)
	 * 
	 * | n2 - state1 | n2_state2 | |n1 state1|n1-state2 |n1 state1| n1-state2 | p1
	 * state 1 | 0 | 3 | 6 | 9 | p1 state 2 | 1 | 4 | 7 | 10 | p1 state 3 | 2 | 5 |
	 * 8 | 11 |
	 * 
	 * Ex. (p2 && p3) |p1 p1 (2 states) p2 (2 states) p3 (2 states)
	 * 
	 * | n2 - state1 | n2_state2 | |n1 state1|n1-state2 |n1 state1| n1-state2 | p1
	 * state 1 | 0 | 2 | 4 | 6 | p1 state 2 | 1 | 3 | 5 | 7 |
	 */
	/*
	 * private float[] cpt;
	 * 
	 * /** marginal methodology Ex. p1 3 states
	 * 
	 * | marginal | p1 state1 | 0 | p1 state2 | 1 | p1 state3 | 2 |
	 ***/
	/*
	 * private float[] marginal;
	 * 
	 * private double posX; private double posY;
	 * 
	 * public NodeADGFactory(String name, String label, String description, String
	 * type) { super(); super.setName(name); super.setLabel(label);
	 * super.setDescription(description); this.nodeType = type; cpt = new float[0];
	 * marginal = new float[0];
	 * 
	 * }
	 * 
	 * public Color getColor() { return super.getColor(); }
	 * 
	 * public void setColor(Color color) { if (color == null) color = Color.yellow;
	 * super.setColor(color); }
	 * 
	 * 
	 * public String getName() { return super.getName(); }
	 * 
	 * public String getDescription() { return super.getDescription(); }
	 * 
	 * public String getADGType() { return nodeType; }
	 * 
	 * public float[] getCpt() { return cpt; }
	 * 
	 * public void setCpt(float[] cpt) {
	 * 
	 * 
	 * this.cpt = cpt; }
	 * 
	 * public float[] getMarginal() { return marginal; }
	 * 
	 * public void setMarginal(float[] marginal) { this.marginal = marginal; }
	 * 
	 * public void setPosition(double x, double y) { this.posX = x; this.posY=y; }
	 * 
	 * public double getPosX() { return posX; }
	 * 
	 * 
	 * public double getPosY() { return posY; }
	 * 
	 * public void addParents(NodeADGFactory parent) { super.parents.add(parent); }
	 * 
	 * @Override public int getType() { return 0; }
	 */

}
