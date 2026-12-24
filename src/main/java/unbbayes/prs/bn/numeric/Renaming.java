package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** New names for a parent of a plain network and its states, or for the states of the node itself. */
final class Renaming {

	private final String parent;
	private final String newName;
	private final Map<String, String> states;

	/** @param states the new name of each state that changes; all change at the same time, so two can swap names */
	Renaming(String parent, String newName, Map<String, String> states) {
		this.parent = parent;
		this.newName = newName;
		this.states = states;
	}

	/** For the states of the node that has the distribution. */
	Renaming(Map<String, String> ownStates) {
		this(null, null, ownStates);
	}

	private boolean isAbout(ParentReference reference) {
		return reference.getArguments() == null && reference.getName().equals(parent);
	}

	ParentReference parent(ParentReference reference) {
		return isAbout(reference) ? new ParentReference(newName, null) : reference;
	}

	String state(ParentReference reference, String state) {
		return isAbout(reference) ? states.getOrDefault(state, state) : state;
	}

	String ownState(String state) {
		return parent == null ? states.getOrDefault(state, state) : state;
	}

	List<Expression> all(List<Expression> expressions) {
		List<Expression> renamed = new ArrayList<Expression>();
		for (Expression expression : expressions) {
			renamed.add(expression.renamed(this));
		}
		return renamed;
	}
}
