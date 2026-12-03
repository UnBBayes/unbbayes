package unbbayes.io;

import java.io.Serializable;

/**
 * A non-fatal problem found while loading a file (issue #116): the file was loaded, but something
 * in it was ignored, repaired or read differently from what the user may expect.
 * <br/><br/>
 * A reader that finds such problems keeps them and returns them from
 * {@link BaseIO#getLoadWarnings()} after {@link BaseIO#load(java.io.File)}. Errors that prevent the
 * load are still reported with a {@link unbbayes.io.exception.LoadException}.
 * <br/><br/>
 * This class is part of the Swing-free core: the desktop GUI shows the warnings after opening a
 * file, and other clients (e.g. a server) can read them as well.
 * Instances are immutable.
 */
public class LoadWarning implements Serializable {

	private static final long serialVersionUID = 1L;

	/** {@link #getCode()}: a .dne node has "states" and "statetitles" of different sizes, the titles are ignored. */
	public static final String DNE_STATE_TITLES_MISMATCH = "dne.stateTitles.mismatch";

	/** {@link #getCode()}: the "statetitles" of a .dne node are not unique, the states keep their identifiers. */
	public static final String DNE_STATE_TITLES_DUPLICATE = "dne.stateTitles.duplicate";

	/** {@link #getCode()}: a block of a .dne node, such as its user-defined fields ("user"), was skipped. */
	public static final String DNE_BLOCK_IGNORED = "dne.block.ignored";

	/** {@link #getCode()}: the policy Netica computed for a solved decision node of a .dne file was ignored. */
	public static final String DNE_DECISION_POLICY_IGNORED = "dne.decisionPolicy.ignored";

	/** {@link #getCode()}: labels of the hierarchy of an older .net file (written without escapes) were repaired. */
	public static final String NET_HIERARCHY_LABELS_REPAIRED = "net.hierarchyLabels.repaired";

	/** {@link #getCode()}: a quoted string of an older .net file had an unescaped quote and was cut there. */
	public static final String NET_UNESCAPED_QUOTE = "net.unescapedQuote";

	/** {@link #getCode()}: a .dne node of a kind UnBBayes does not know (e.g. ASSUME) was loaded as a chance node (#120). */
	public static final String DNE_KIND_READ_AS_CHANCE = "dne.kind.readAsChance";

	/** {@link #getCode()}: a chance node of a .dne file has no "probs", its table is all zeros (#120). */
	public static final String DNE_PROBS_MISSING = "dne.probs.missing";

	/** {@link #getCode()}: HUGIN-specific declarations (HR_...) of .net nodes were ignored (#120). */
	public static final String NET_HUGIN_DECLARATIONS_IGNORED = "net.huginDeclarations.ignored";

	/** {@link #getCode()}: the potential of a chance node of a .net file is empty, its table is all zeros (#120). */
	public static final String NET_POTENTIAL_EMPTY = "net.potential.empty";

	/** {@link #getCode()}: an XMLBIF file was read by the reader of another version than the one it declares (#120). */
	public static final String XMLBIF_VERSION_FALLBACK = "xmlbif.version.fallback";

	/** Base name of the resource bundle with the messages of the codes (#120). */
	public static final String MESSAGES_BUNDLE = "unbbayes.io.resources.LoadWarningResources";

	private final String code;

	private final String message;

	private final String nodeName;

	private final int line;

	private final Object[] arguments;

	/**
	 * @param code : identifies the kind of warning (e.g. {@link #DNE_BLOCK_IGNORED}), so that a client
	 * can recognize, filter or translate it. Readers of plug-ins should use their own prefix.
	 * @param message : description for the user, in English
	 * @param nodeName : name of the node the warning is about, or null if it is not about one node
	 * @param line : line of the file the warning is about (from 1), or a value below 1 if not known
	 */
	public LoadWarning(String code, String message, String nodeName, int line) {
		if (code == null || message == null) {
			throw new IllegalArgumentException("code and message are required");
		}
		this.code = code;
		this.message = message;
		this.nodeName = nodeName;
		this.line = line > 0 ? line : 0;
		this.arguments = new Object[0];
	}

	public static LoadWarning create(String code, String nodeName, int line, Object... arguments) {
		return new LoadWarning(code, code, nodeName, line);
	}

	public Object[] getArguments() {
		return arguments.clone();
	}

	public String getMessage(java.util.Locale locale) {
		return message;
	}

	public String toString(java.util.Locale locale) {
		return toString();
	}

	/**
	 * @param code : see {@link #LoadWarning(String, String, String, int)}
	 * @param message : description for the user, in English
	 */
	public LoadWarning(String code, String message) {
		this(code, message, null, 0);
	}

	/** @return the kind of warning, e.g. {@link #DNE_BLOCK_IGNORED} */
	public String getCode() {
		return code;
	}

	/** @return the description for the user, in English */
	public String getMessage() {
		return message;
	}

	/** @return the name of the node the warning is about, or null */
	public String getNodeName() {
		return nodeName;
	}

	/** @return the line of the file the warning is about (from 1), or 0 if not known */
	public int getLine() {
		return line;
	}

	/** @return the message, preceded by the line if it is known, e.g. "l.12: ..." */
	@Override
	public String toString() {
		return (line > 0 ? "l." + line + ": " : "") + message;
	}
}
