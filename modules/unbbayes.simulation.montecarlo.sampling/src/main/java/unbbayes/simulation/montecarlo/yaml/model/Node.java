package unbbayes.simulation.montecarlo.yaml.model;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * @author Alexandre B Barreto <adebarro@gmu.edu>
 * 
 */
public class Node implements Cloneable {
	private String id;
	private String name;
	private String description;
	private String type; // DecisionVariable, ProbabilisticVariable, UtilityVariable
	private Color color;
	private List<String> states;
	private HashSet<Node> parents;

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
	private float[] cpt;

	/**
	 * marginal methodology Ex. p1 3 states
	 * 
	 * | marginal | p1 state1 | 0 | p1 state2 | 1 | p1 state3 | 2 |
	 ***/
	private float[] marginal;

	private double posX;
	private double posY;

	public Node(String id, String name, String description, String type) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.type = type;
		this.color = Color.yellow;
		this.states = new ArrayList<>();
		cpt = new float[0];
		marginal = new float[0];
		parents = new HashSet<>();
	}

	public Color getColor() {
		return color;
	}

	public void setColor(Color color) {
		if (color == null)
			color = Color.yellow;
		this.color = color;
	}

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public String getType() {
		return type;
	}

	public List<String> getStates() {
		return states;
	}

	public void setState(String state) {
		this.states.add(state);
	}

	public float[] getCpt() {
		return cpt;
	}

	public void setCpt(float[] cpt) {
		this.cpt = cpt;
	}

	public float[] getMarginal() {
		return marginal;
	}

	public void setMarginal(float[] marginal) {
		this.marginal = marginal;
	}

	public double getPosX() {
		return posX;
	}

	public void setPosX(double x) {
		this.posX = x;
	}

	public double getPosY() {
		return posY;
	}

	public void setPosY(double posY) {
		this.posY = posY;
	}

	public List<Node> getParents() {
		return new ArrayList<>(parents);
	}

	public void addParents(Node parent) {
		this.parents.add(parent);
	}

	public Object clone() throws CloneNotSupportedException {
		return super.clone();
	}

}
