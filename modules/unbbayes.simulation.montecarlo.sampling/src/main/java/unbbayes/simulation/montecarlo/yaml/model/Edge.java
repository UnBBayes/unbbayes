package unbbayes.simulation.montecarlo.yaml.model;

/**
 * @author Alexandre B Barreto <adebarro@gmu.edu>
 * 
 * */
public class Edge implements Cloneable {
	private String id;
	private Node parentNode;
	private Node childNode;

	public Edge(String id, Node parentNode, Node childNode) {
		this.id = id;
		this.parentNode = parentNode;
		this.childNode = childNode;
		this.childNode.addParents(parentNode);
	}

	public String getId() {
		return id;
	}

	public Node getParentNode() {
		return parentNode;
	}

	public Node getChildNode() {
		return childNode;
	}

	public Object clone() throws CloneNotSupportedException {
		return super.clone();
	}

}
