package unbbayes.actions;

import org.json.JSONObject;

/**
 * One named, documented operation on a {@link NetworkSession}: add a node, set a table,
 * query, and so on (issue #486, section 3 of the LLM plan).
 * <p>
 * The name, the description and the input schema are the single source for three uses: the
 * MCP tool definition, the assistant's tool definition, and the reference page in the docs.
 * Implementations validate every argument before changing anything, so a failed action
 * leaves the session as it was.
 *
 * @see ActionRegistry
 */
public interface Action {

	/** The action's name in snake_case, e.g. {@code add_node}; unique in a registry. */
	String getName();

	/**
	 * One paragraph saying what the action does and when to use it, written so that an LLM
	 * picks the right action ("Use this when ...").
	 */
	String getDescription();

	/** The JSON Schema of the arguments: an object schema, as MCP's {@code inputSchema}. */
	JSONObject getInputSchema();

	/**
	 * True if the action only reads the session (describe, query, get_cpt). Clients may run
	 * read-only actions without asking the user; the assistant asks before any other.
	 */
	boolean isReadOnly();

	/**
	 * Runs the action.
	 *
	 * @param session the session to act on; callers synchronise on it
	 * @param args    the arguments, matching {@link #getInputSchema()}; never null
	 * @return the result; never null
	 * @throws ActionException if the arguments are invalid or the action cannot be done; the
	 *                         session is then unchanged
	 */
	ActionResult execute(NetworkSession session, Args args) throws ActionException;
}
