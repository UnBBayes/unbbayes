package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.prs.mebn.exception.ScriptException;

/**
 * A question can't be answered, as a finding in its network is uncertain and the network has a number (#4151). The message is for the user; the
 * finding is here too, so that a window can show it.
 */
public class UncertainFindingWithNumberException extends ScriptException {

	private static final long serialVersionUID = 1L;

	private final String node;
	private final ArrayList<String> entities;

	UncertainFindingWithNumberException(String message, String node, List<String> entities) {
		super(message);
		this.node = node;
		this.entities = new ArrayList<String>(entities);
	}

	/** @return the name of the resident node of the finding */
	public String getNode() {
		return node;
	}

	/** @return what the finding is about: an entity for each argument of the node, in their order */
	public List<String> getEntities() {
		return Collections.unmodifiableList(entities);
	}
}
