package unbbayes.actions;

import org.json.JSONObject;

/**
 * A structured error from an action: a stable machine-readable {@link #getCode() code}, a
 * message a person can read, and an optional {@link #getHint() hint} that says how to fix the
 * call (issue #486).
 * <p>
 * Clients branch on the code, never on the message. The hint is written for both people and
 * LLMs: "Use one of the states yes, no", not "bad input". Codes are the constants of this
 * class; new codes may be added, so clients should treat an unknown code like
 * {@link #INTERNAL}.
 */
public class ActionException extends Exception {

	private static final long serialVersionUID = 1L;

	/** An argument is missing, of the wrong type, or out of range. */
	public static final String INVALID_ARGUMENTS = "invalid_arguments";
	/** No action has this name. */
	public static final String UNKNOWN_ACTION = "unknown_action";
	/** The action needs a network and the session has none (call new_network or open_network). */
	public static final String NO_NETWORK = "no_network";
	/** No node has this name. */
	public static final String UNKNOWN_NODE = "unknown_node";
	/** The node has no state with this name. */
	public static final String UNKNOWN_STATE = "unknown_state";
	/** A node with this name already exists, or a state name repeats. */
	public static final String DUPLICATE_NAME = "duplicate_name";
	/** The arc is already there, or the arc asked to be removed is not. */
	public static final String ARC_EXISTS = "arc_exists";
	/** The arc asked to be removed is not in the network. */
	public static final String UNKNOWN_ARC = "unknown_arc";
	/** Adding the arc would make a directed cycle, which a Bayesian network cannot have. */
	public static final String WOULD_CREATE_CYCLE = "would_create_cycle";
	/** The node type (e.g. a decision or utility node) is not supported by this action yet. */
	public static final String UNSUPPORTED_NODE = "unsupported_node";
	/** Table values are missing, negative, or a row does not sum to 1. */
	public static final String INVALID_TABLE = "invalid_table";
	/** A finding is malformed (e.g. a likelihood of the wrong length). */
	public static final String INVALID_EVIDENCE = "invalid_evidence";
	/** The evidence has probability 0: the findings contradict each other or the tables. */
	public static final String IMPOSSIBLE_EVIDENCE = "impossible_evidence";
	/** The network could not be compiled into a junction tree. */
	public static final String COMPILE_FAILED = "compile_failed";
	/** The network is bigger than the session's limits allow. */
	public static final String TOO_LARGE = "too_large";
	/** A file could not be read or written. */
	public static final String IO_ERROR = "io_error";
	/** The file format is not supported for this action (by extension). */
	public static final String UNSUPPORTED_FORMAT = "unsupported_format";
	/** The path is outside the folders this session may read or write. */
	public static final String PATH_NOT_ALLOWED = "path_not_allowed";
	/** Undo or redo was asked for, and there is nothing to undo or redo. */
	public static final String NOTHING_TO_UNDO = "nothing_to_undo";
	/** A learning call ran past its time limit and was stopped (#1088). */
	public static final String TIMEOUT = "timeout";
	/** Another learning call is still running; try again when it ends (#1088). */
	public static final String BUSY = "busy";
	/** No data set has this name; load one with load_data first (#1088). */
	public static final String UNKNOWN_DATA = "unknown_data";
	/**
	 * The interval bounds could not be computed (#2589): the evidence may have probability 0 under some tables
	 * in the ranges, a range set is empty, or the network has a decision, utility or continuous node.
	 */
	public static final String BOUNDS_REFUSED = "bounds_refused";
	/** The bounds take only findings of the form "the node is in state S"; a soft or likelihood one is refused (#2589). */
	public static final String BOUNDS_FINDING_NOT_HARD = "bounds_finding_not_hard";
	/** A finding names a state its node no longer has (#2589). */
	public static final String BOUNDS_FINDING_STALE = "bounds_finding_stale";
	/** A bug: something that should not happen. The message has the details. */
	public static final String INTERNAL = "internal";

	private final String code;
	private final String hint;

	/**
	 * @param code    one of the code constants of this class
	 * @param message what went wrong, for a person
	 */
	public ActionException(String code, String message) {
		this(code, message, null, null);
	}

	/**
	 * @param code    one of the code constants of this class
	 * @param message what went wrong, for a person
	 * @param hint    how to fix the call; may be null
	 */
	public ActionException(String code, String message, String hint) {
		this(code, message, hint, null);
	}

	/**
	 * @param code    one of the code constants of this class
	 * @param message what went wrong, for a person
	 * @param hint    how to fix the call; may be null
	 * @param cause   the underlying exception; may be null
	 */
	public ActionException(String code, String message, String hint, Throwable cause) {
		super(message, cause);
		this.code = code;
		this.hint = hint;
	}

	/** The stable, machine-readable error code, e.g. {@value #UNKNOWN_NODE}. */
	public String getCode() {
		return code;
	}

	/** How to fix the call, or null. */
	public String getHint() {
		return hint;
	}

	/** {@code {"code": ..., "message": ..., "hint": ...}}; the hint only when there is one. */
	public JSONObject toJSON() {
		JSONObject ret = new JSONObject();
		ret.put("code", code);
		ret.put("message", getMessage());
		if (hint != null) {
			ret.put("hint", hint);
		}
		return ret;
	}
}
