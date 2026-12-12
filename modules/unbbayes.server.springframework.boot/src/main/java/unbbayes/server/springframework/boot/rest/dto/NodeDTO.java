package unbbayes.server.springframework.boot.rest.dto;

import java.util.List;

/**
 * Data Transfer Object for nodes in the Bayesian Network.
 * 
 * @see unbbayes.server.springframework.boot.rest.UnBBayesRestController
 */
public class NodeDTO {

	private String name;

	private String description;

	private List<String> states;

	/**
	 * @return the name (unique identifier) of the node.
	 */
	public String getName() {
		return name;
	}

	/**
	 * @param name : the name (unique identifier) of the node.
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return the list of possible states for this categorical node.
	 */
	public List<String> getStates() {
		return states;
	}

	/**
	 * @param states : the list of possible states for this categorical node.
	 */
	public void setStates(List<String> states) {
		this.states = states;
	}

	/**
	 * @return the description/comments.
	 */
	public String getDescription() {
		return description;
	}

	/**
	 * @param description : the description/comments
	 */
	public void setDescription(String description) {
		this.description = description;
	}

	@Override
	public String toString() {
		return "NodeDTO [name=" + name + ", description=" + description + ", states=" + states + "]";
	}

}
