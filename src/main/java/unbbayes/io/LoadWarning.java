package unbbayes.io;

import java.io.Serializable;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

import unbbayes.prs.bn.numeric.NumericPartText;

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
 * <br/><br/>
 * The messages of the codes of this class are in the resource bundle {@value #MESSAGES_BUNDLE}
 * (English, and Portuguese in its "pt" variant), so that a client shows them in the language of
 * the user with {@link #getMessage(Locale)} (issue #120).
 * Instances are immutable.
 */
public class LoadWarning implements Serializable {

	private static final long serialVersionUID = 1L;

	/** {@link #getCode()}: a .dne node has "states" and "statetitles" of different sizes, the titles are ignored.
	 * Arguments: node, number of states, number of titles. */
	public static final String DNE_STATE_TITLES_MISMATCH = "dne.stateTitles.mismatch";

	/** {@link #getCode()}: the "statetitles" of a .dne node are not unique, the states keep their identifiers.
	 * Arguments: node, the titles (joined). */
	public static final String DNE_STATE_TITLES_DUPLICATE = "dne.stateTitles.duplicate";

	/** {@link #getCode()}: a block of a .dne node, such as its user-defined fields ("user"), was skipped.
	 * Arguments: first word before the block (e.g. "user"), number of nodes, the nodes (joined), 1 if the word is "user" (else 0). */
	public static final String DNE_BLOCK_IGNORED = "dne.block.ignored";

	/** {@link #getCode()}: the policy Netica computed for a solved decision node of a .dne file was ignored.
	 * Arguments: node, the attribute (e.g. "functable"). */
	public static final String DNE_DECISION_POLICY_IGNORED = "dne.decisionPolicy.ignored";

	/** {@link #getCode()}: labels of the hierarchy of an older .net file (written without escapes) were repaired.
	 * Arguments: number of labels, the first ones (joined). */
	public static final String NET_HIERARCHY_LABELS_REPAIRED = "net.hierarchyLabels.repaired";

	/** {@link #getCode()}: a quoted string of an older .net file had an unescaped quote and was cut there.
	 * Arguments: node, 0 for the explanation description or 1 for an explanation phrase, the node of the phrase (or ""), the text read, the rest of the line. */
	public static final String NET_UNESCAPED_QUOTE = "net.unescapedQuote";

	/** {@link #getCode()}: a .dne node of a kind UnBBayes does not know (e.g. ASSUME) was loaded as a chance node (#120).
	 * Arguments: node, kind. */
	public static final String DNE_KIND_READ_AS_CHANCE = "dne.kind.readAsChance";

	/** {@link #getCode()}: chance nodes of a .dne file have no table: their states got equal probabilities, as in Netica (#120, #4140).
	 * Arguments: number of nodes, the nodes (joined). */
	public static final String DNE_PROBS_MISSING = "dne.probs.missing";

	/** {@link #getCode()}: chance nodes of a .dne file have an equation and no table. Their states got equal probabilities, which isn't
	 * what Netica calculates (#4140). Arguments: number of nodes, the nodes (joined). */
	public static final String DNE_EQUATION_ONLY = "dne.equation.only";

	/** {@link #getCode()}: tables of a .dne file have cases without probabilities ({@code @undef}). The states got equal ones there
	 * (#4119). Arguments: number of nodes, the nodes (joined). */
	public static final String DNE_PROBS_UNDEFINED = "dne.probs.undefined";

	/** {@link #getCode()}: nodes of a .dne file have names for their states and also number ranges ("levels"): the names are used (#4118).
	 * Arguments: number of nodes, the nodes (joined), how many of them have another number of names than ranges, those nodes (joined). */
	public static final String DNE_RANGES_LEFT_OUT = "dne.ranges.leftOut";

	/** {@link #getCode()}: nodes of a .dne file have evidence, which the reader doesn't enter (#4118). A program can enter it with
	 * {@link BaseIO#getEvidence()}. Arguments: number of nodes, the nodes (joined). */
	public static final String DNE_EVIDENCE_LEFT_OUT = "dne.evidence.leftOut";

	/** {@link #getCode()}: in the place of {@link #DNE_EVIDENCE_LEFT_OUT} where the evidence is entered with the first calculation, see
	 * {@link FileEvidence#whenEntered(java.util.List)} (#4119). Arguments: number of nodes, the nodes (joined). */
	public static final String DNE_EVIDENCE_ENTERED = "dne.evidence.entered";

	/** {@link #getCode()}: nodes of a .dne file have evidence that can't be used, such as a number outside all ranges (#4119).
	 * Arguments: number of nodes, the nodes with their evidence (joined). */
	public static final String DNE_EVIDENCE_NOT_USED = "dne.evidence.notUsed";

	/** {@link #getCode()}: HUGIN-specific declarations (HR_...) of .net nodes were ignored (#120).
	 * Arguments: number of nodes, the nodes (joined), the names of the declarations (joined). */
	public static final String NET_HUGIN_DECLARATIONS_IGNORED = "net.huginDeclarations.ignored";

	/** {@link #getCode()}: the potential of a chance node of a .net file is empty, its table is not filled in (#120).
	 * Arguments: node. */
	public static final String NET_POTENTIAL_EMPTY = "net.potential.empty";

	/** {@link #getCode()}: an XMLBIF file was read by the reader of another version than the one it declares (#120).
	 * Arguments: the version the file declares, the version it was read as. */
	public static final String XMLBIF_VERSION_FALLBACK = "xmlbif.version.fallback";

	/** {@link #getCode()}: a node's distribution can't be read, so it is a node with states (#2803). Arguments: node, the reason. */
	public static final String NUMERIC_LEFT_OUT = "numeric.leftOut";

	/** {@link #getCode()}: a node's table wasn't the one its distribution gives, so it was calculated again (#2803).
	 * Arguments: node. */
	public static final String NUMERIC_CALCULATED_AGAIN = "numeric.calculatedAgain";

	/** {@link #getCode()}: the distributions are there, but the tables can't be calculated from them (#2803).
	 * Arguments: the reason, which names the node. */
	public static final String NUMERIC_NOT_CALCULATED = "numeric.notCalculated";

	/** {@link #getCode()}: the note of an XMLBIF file with the distributions is damaged (#2803). No arguments. */
	public static final String NUMERIC_NOT_READ = "numeric.notRead";

	/** {@link #getCode()}: the note of an XMLBIF file has a distribution for a node that the network doesn't have, such as one that was
	 * renamed outside UnBBayes (#2803). Arguments: the name in the note. */
	public static final String NUMERIC_NO_NODE = "numeric.noNode";

	/** Base name of the resource bundle with the messages of the codes (#120). */
	public static final String MESSAGES_BUNDLE = "unbbayes.io.resources.LoadWarningResources";

	private final String code;

	private final String message;

	private final String nodeName;

	private final int line;

	/** The arguments of the message of the code, or null if the warning was built with a message (#120). */
	private final Object[] arguments;

	/**
	 * Builds a warning with a message that is not translated (e.g. of a plug-in whose codes have no
	 * messages in {@link #MESSAGES_BUNDLE}). Readers of the core use {@link #create(String, String, int, Object...)}.
	 * @param code : identifies the kind of warning (e.g. {@link #DNE_BLOCK_IGNORED}), so that a client
	 * can recognize, filter or translate it. Readers of plug-ins should use their own prefix.
	 * @param message : description for the user, in English
	 * @param nodeName : name of the node the warning is about, or null if it is not about one node
	 * @param line : line of the file the warning is about (from 1), or a value below 1 if not known
	 */
	public LoadWarning(String code, String message, String nodeName, int line) {
		this(code, message, nodeName, line, null);
	}

	/**
	 * @param code : see {@link #LoadWarning(String, String, String, int)}
	 * @param message : description for the user, in English
	 */
	public LoadWarning(String code, String message) {
		this(code, message, null, 0);
	}

	private LoadWarning(String code, String message, String nodeName, int line, Object[] arguments) {
		if (code == null || message == null) {
			throw new IllegalArgumentException("code and message are required");
		}
		this.code = code;
		this.message = message;
		this.nodeName = nodeName;
		this.line = line > 0 ? line : 0;
		this.arguments = arguments;
	}

	/**
	 * Builds a warning whose message is the one of its code in {@link #MESSAGES_BUNDLE} (issue #120),
	 * a {@link MessageFormat} pattern filled in with the arguments, so that it can be shown in the
	 * language of the user with {@link #getMessage(Locale)}.
	 * @param code : one of the codes of this class (e.g. {@link #DNE_BLOCK_IGNORED}), whose message
	 * says which arguments it takes. A code without a message gets a message with the code and the
	 * arguments.
	 * @param nodeName : name of the node the warning is about, or null if it is not about one node
	 * @param line : line of the file the warning is about (from 1), or a value below 1 if not known
	 * @param arguments : the arguments of the message: strings and numbers (they must be serializable)
	 * @return the warning; {@link #getMessage()} is the English message
	 */
	public static LoadWarning create(String code, String nodeName, int line, Object... arguments) {
		Object[] args = (arguments == null) ? new Object[0] : arguments.clone();
		String english = format(code, args, Locale.ROOT);
		if (english == null) {
			english = code + " " + Arrays.toString(args);
		}
		return new LoadWarning(code, english, nodeName, line, args);
	}

	/** @return the warning about a distribution that wasn't taken over as the file has it */
	static LoadWarning of(NumericPartText.Problem problem) {
		switch (problem.getKind()) {
		case LEFT_OUT:
			return create(NUMERIC_LEFT_OUT, problem.getNode(), 0, problem.getNode(), problem.getReason());
		case CALCULATED_AGAIN:
			return create(NUMERIC_CALCULATED_AGAIN, problem.getNode(), 0, problem.getNode());
		default:
			return create(NUMERIC_NOT_CALCULATED, null, 0, problem.getReason());
		}
	}

	/**
	 * @param key : a key of {@link #MESSAGES_BUNDLE}
	 * @param args : the arguments of the message
	 * @param locale : the language (the English messages if there are none for it)
	 * @return the formatted message, or null if the bundle has no message for the key
	 */
	private static String format(String key, Object[] args, Locale locale) {
		ResourceBundle bundle;
		try {
			// no fallback to the default locale: a language without messages gets English (the base bundle)
			bundle = ResourceBundle.getBundle(MESSAGES_BUNDLE, (locale == null) ? Locale.ROOT : locale,
					LoadWarning.class.getClassLoader(),
					ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT));
		} catch (MissingResourceException e) {
			return null;
		} catch (UnsupportedOperationException e) {
			// a Control cannot be given in a named module
			bundle = ResourceBundle.getBundle(MESSAGES_BUNDLE, (locale == null) ? Locale.ROOT : locale);
		}
		if (!bundle.containsKey(key)) {
			return null;
		}
		return new MessageFormat(bundle.getString(key), bundle.getLocale()).format(args);
	}

	/** @return the arguments of the message of the code (a copy); empty if the warning was built with a message */
	public Object[] getArguments() {
		return (arguments == null) ? new Object[0] : arguments.clone();
	}

	/**
	 * @param locale : the language of the user, e.g. that of the GUI; null for English
	 * @return the message of the code in that language (issue #120), or in English if there is no
	 * message in that language, or the message the warning was built with if it was not built by
	 * {@link #create(String, String, int, Object...)} or its code has no message (e.g. of a plug-in)
	 */
	public String getMessage(Locale locale) {
		if (arguments == null) {
			return message;
		}
		String ret = format(code, arguments, locale);
		return (ret == null) ? message : ret;
	}

	/**
	 * @param locale : the language of the user; null for English
	 * @return the message in that language ({@link #getMessage(Locale)}), preceded by the line if it is
	 * known, e.g. "Line 12: ..."
	 */
	public String toString(Locale locale) {
		String text = getMessage(locale);
		if (line <= 0) {
			return text;
		}
		// the line as a string: no thousands separator
		String prefix = format("line", new Object[] {String.valueOf(line)}, locale);
		return ((prefix == null) ? "Line " + line + ": " : prefix) + text;
	}

	/** @return the kind of warning, e.g. {@link #DNE_BLOCK_IGNORED} */
	public String getCode() {
		return code;
	}

	/** @return the description for the user, in English; see {@link #getMessage(Locale)} */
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

	/** @return the English message, preceded by the line if it is known, e.g. "l.12: ..." (e.g. for logs) */
	@Override
	public String toString() {
		return (line > 0 ? "l." + line + ": " : "") + message;
	}
}
