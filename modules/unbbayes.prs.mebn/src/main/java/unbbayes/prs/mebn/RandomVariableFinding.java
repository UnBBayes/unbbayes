package unbbayes.prs.mebn;

import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.util.Debug;

/**
 * Represent a finding for a random variable (a domain resident node).
 *
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @author Shou Matsumoto
 * @version 1.0 10/26/2007
 * @version 09/08/2020 : let equals and hash to call toString, so that if
 *          findings have the same label they are considered equivalent.
 */
public class RandomVariableFinding {

	private ResidentNode node;

	private ObjectEntityInstance[] arguments;

	MultiEntityBayesianNetwork mebn;

	// boolean, categorical or object entity
	private Entity state;

//	private String name;
//	private static int rvfNumber = 1; 

	/**
	 *
	 * @param node
	 * @param arguments
	 * @param state
	 */
	public RandomVariableFinding(ResidentNode node, ObjectEntityInstance[] arguments, Entity state,
			MultiEntityBayesianNetwork mebn) {

		this.node = node;
		this.state = state;
		this.mebn = mebn;
		// store a clone, so that changes in the elements in array won't effect the
		// arguments afterwards
		this.arguments = arguments.clone();

		// these objects were not used
//		name = "RVF" + "_" + rvfNumber;
//	    rvfNumber++; 
	}

	/**
	 * Return the arguments of the random variable finding. This arguments are in
	 * the same order that the expected ordinary variables at the resident node
	 * original.
	 */
	public ObjectEntityInstance[] getArguments() {
		return arguments;
	}

	public ResidentNode getNode() {
		return node;
	}

	public Entity getState() {
		return state;
	}

	public String toString() {
		String nameFinding = node.getName();
		nameFinding += "(";
		for (int i = 0; i < arguments.length - 1; i++) {
			nameFinding += arguments[i];
			nameFinding += ",";
		}

		if (arguments.length > 0) {
			nameFinding += arguments[arguments.length - 1];
		}

		nameFinding += ")";
		nameFinding += "=";
//		nameFinding+=state.getName();
		nameFinding += state;

		return nameFinding;
	}

	@Override
	public boolean equals(Object obj) {

		try {
			// two findings are equal if node, argument, and state are equal
			if (obj != null && (obj instanceof RandomVariableFinding)) {
				// check the node
				if (!this.getNode().equals(((RandomVariableFinding) obj).getNode())) {
					return false;
				}
				// check the state
				if (!this.getState().equals(((RandomVariableFinding) obj).getState())) {
					return false;
				}
				// check the number of arguments
				ObjectEntityInstance[] argumentsOfTheOtherObject = ((RandomVariableFinding) obj).getArguments();
				if (arguments.length != argumentsOfTheOtherObject.length) {
					return false;
				}
				// check the arguments
				for (int argIndex = 0; argIndex < arguments.length; argIndex++) {
					if (!arguments[argIndex].equals(argumentsOfTheOtherObject[argIndex])) {
						return false;
					}
				}
				// at this point, all the tests passed
				return true;
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to compare " + this + " with " + obj + ". Delegating to superclass...",
					e);
		}

		return super.equals(obj);
	}

}
