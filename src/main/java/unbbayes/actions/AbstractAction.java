package unbbayes.actions;

import org.json.JSONObject;

/**
 * The common part of the core actions (issue #486): name, description and schema are given
 * once in the constructor, and {@link #execute} rejects unknown arguments before calling
 * {@link #run}.
 */
public abstract class AbstractAction implements Action {

	private final String name;
	private final String description;
	private final Schema schema;
	private final boolean readOnly;

	/**
	 * @param name        the action's name, snake_case
	 * @param description what it does and when to use it
	 * @param schema      its arguments
	 * @param readOnly    true if it never changes the session's network or evidence
	 */
	protected AbstractAction(String name, String description, Schema schema, boolean readOnly) {
		this.name = name;
		this.description = description;
		this.schema = schema;
		this.readOnly = readOnly;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public JSONObject getInputSchema() {
		return schema.toJSON();
	}

	public boolean isReadOnly() {
		return readOnly;
	}

	public final ActionResult execute(NetworkSession session, Args args) throws ActionException {
		checkArgumentNames(args);
		return run(session, args);
	}

	/**
	 * Refuses any argument the schema doesn't name. An action can override this to explain a
	 * mistake models make often (issue #1457: suggest_cpt refusing set_cpt's 'source') before
	 * falling back to this check.
	 *
	 * @param args the call's arguments
	 * @throws ActionException {@link ActionException#INVALID_ARGUMENTS} for an unknown name
	 */
	protected void checkArgumentNames(Args args) throws ActionException {
		args.allowOnly(schema.names());
	}

	/** Does the work, after the argument names were checked. */
	protected abstract ActionResult run(NetworkSession session, Args args) throws ActionException;

	/** A success of this action. */
	protected ActionResult ok(String summary, JSONObject data, boolean undoable) {
		return ActionResult.ok(name, summary, data, undoable);
	}
}
