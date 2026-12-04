package unbbayes.mcp;

/**
 * A failure that is reported to the client as a tool error ({@code isError: true}) with a
 * stable code, rather than as a JSON-RPC protocol error. The message is for the user and the model.
 */
public class ToolException extends Exception {

	private static final long serialVersionUID = 1L;

	/** The path is outside every --root folder. */
	public static final String PATH_NOT_ALLOWED = "path_not_allowed";
	public static final String FILE_NOT_FOUND = "file_not_found";
	public static final String UNSUPPORTED_FORMAT = "unsupported_format";
	public static final String TOO_LARGE = "too_large";
	public static final String LOAD_FAILED = "load_failed";
	public static final String COMPILE_FAILED = "compile_failed";
	public static final String TIMEOUT = "timeout";
	public static final String UNKNOWN_NETWORK = "unknown_network";
	public static final String UNKNOWN_NODE = "unknown_node";
	public static final String UNKNOWN_STATE = "unknown_state";
	public static final String INVALID_EVIDENCE = "invalid_evidence";
	public static final String IMPOSSIBLE_EVIDENCE = "impossible_evidence";
	public static final String UNSUPPORTED_NODE = "unsupported_node";
	/** expected_utilities on a network without decision nodes. */
	public static final String NOT_AN_INFLUENCE_DIAGRAM = "not_an_influence_diagram";
	public static final String INVALID_ARGUMENTS = "invalid_arguments";
	public static final String INTERNAL = "internal_error";

	private final String code;

	public ToolException(String code, String message) {
		super(message);
		this.code = code;
	}

	public ToolException(String code, String message, Throwable cause) {
		super(message, cause);
		this.code = code;
	}

	public String getCode() {
		return code;
	}
}
