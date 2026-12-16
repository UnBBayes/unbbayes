package unbbayes.assistant;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps tool names and JSON out of what the user reads (issue #1728). In Rommel's alpha 2 test,
 * the assistant told him to call {@code show_in_window({...})}, {@code junction_tree} and
 * {@code evidence_impact}: names the user cannot act on. The Product designer's rule is to do
 * the action, or else name the place in the UI in bold, with the desktop's own labels.
 * <p>
 * This class holds the one table the prompt and the tests share: for each common tool, the
 * plain words for what it does ({@link #phrase}) and, where the desktop has one, the resource
 * bundle key of the control that does the same ({@link #UI}). It also finds mentions in an
 * answer ({@link #find}) and, as a last resort, rewrites them into plain words
 * ({@link #rewrite}).
 * <p>
 * Math: a mention is a tool name as a whole word that either contains an underscore, or is in
 * backticks or followed by "(" (so "query" in prose is not one); or JSON, an opening brace
 * followed by a quoted key, or "({".
 */
public final class ToolMentions {

	/** The bundle with the desktop's labels, in English and Portuguese. */
	static final String GUI_BUNDLE = "unbbayes.gui.resources.GuiResources";

	/** What each common tool does, in plain words, for the rewrite: tool name to phrase. */
	static final Map<String, String> PHRASES = new LinkedHashMap<String, String>();

	/**
	 * The desktop control that does what a tool does, as {tool, bundle key, how to use it}. The
	 * label comes from {@link #GUI_BUNDLE} in the user's language; "%s" in the last column is
	 * where it goes. Shared by the prompt ({@link #uiPaths(Locale)}) and the tests, which check
	 * every key exists in both languages.
	 */
	static final String[][] UI = {
			{ "show_in_window", "compileToolTip", "click **%s** in the toolbar" },
			{ "compile", "compileToolTip", "click **%s** in the toolbar" },
			{ "junction_tree", "compileToolTip", "click **%s** in the toolbar" },
			{ "set_evidence", "propagateToolTip",
					"double-click a state in the evidence tree on the left, then click **%s**" },
			{ "clear_evidence", "resetBeliefsToolTip", "click **%s** in the toolbar" },
			{ "add_edge", "arcToolTip", "click **%s**, then drag from the parent to the child" },
			{ "set_cpt", "CPFTableTitle", "select the node to show its table in the **%s** tab, and edit it there" },
			{ "suggest_cpt", "CPFTableTitle",
					"select the node to show its table in the **%s** tab, and edit it there" },
	};

	static {
		PHRASES.put("show_in_window", "showing it in the window");
		PHRASES.put("compile", "compiling the network");
		PHRASES.put("junction_tree", "compiling the network");
		PHRASES.put("set_evidence", "setting the evidence");
		PHRASES.put("clear_evidence", "clearing the evidence");
		PHRASES.put("evidence_impact", "the evidence's impact");
		PHRASES.put("query", "the probabilities");
		PHRASES.put("set_cpt", "filling in the table");
		PHRASES.put("set_cpt_noisy_or", "filling in the table");
		PHRASES.put("suggest_cpt", "a suggested table");
		PHRASES.put("get_cpt", "the table");
		PHRASES.put("describe_network", "the network");
		PHRASES.put("check_network", "checking the network");
		PHRASES.put("d_separated", "whether the nodes are independent");
		PHRASES.put("expected_utilities", "the expected utilities");
		PHRASES.put("search_docs", "the user guide");
	}

	/**
	 * A question about the tools themselves (#1872): the MCP server, or the action layer whose
	 * actions the tools are, in English or Portuguese. Its answer is meant to name tools.
	 */
	private static final Pattern ABOUT_TOOLS = Pattern.compile(
			"\\bmcp\\b|\\baction\\s+layer\\b|\\bcamada\\s+de\\s+a[cç][oõ]es\\b",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

	/** JSON in prose: "({", or "{" followed by a quoted key. */
	private static final Pattern JSON = Pattern.compile("\\(\\s*\\{|\\{\\s*\"[^\"]*\"\\s*:");

	private ToolMentions() {
	}

	/** Plain words for what {@code tool} does: from {@link #PHRASES}, else its name with spaces. */
	static String phrase(String tool) {
		String ret = PHRASES.get(tool);
		return ret != null ? ret : tool.replace('_', ' ');
	}

	/**
	 * The tool names and JSON in {@code text}, in the order found, without repeats ("JSON" for
	 * any JSON); empty if there are none.
	 *
	 * @param text  the answer, may be null
	 * @param tools every tool name the model was offered
	 */
	static List<String> find(String text, Collection<String> tools) {
		Set<String> ret = new LinkedHashSet<String>();
		if (text == null) {
			return new ArrayList<String>();
		}
		for (String tool : tools) {
			if (mention(tool).matcher(text).find()) {
				ret.add(tool);
			}
		}
		if (JSON.matcher(text).find()) {
			ret.add("JSON");
		}
		return new ArrayList<String>(ret);
	}

	/**
	 * The tool names an answer to {@code question} may use (#1872): every one when the question is
	 * about the MCP server or the action layer ({@link #ABOUT_TOOLS}), else those the question
	 * names itself, as a whole word ("what does set_evidence do?"). The check of #1728 skips them,
	 * so the answer is neither sent back nor rewritten for naming them.
	 *
	 * @param question the user's message, may be null
	 * @param tools    every tool name the model was offered
	 * @return the names that are allowed, empty if none
	 */
	static Set<String> asked(String question, Collection<String> tools) {
		Set<String> ret = new LinkedHashSet<String>();
		if (question == null) {
			return ret;
		}
		if (ABOUT_TOOLS.matcher(question).find()) {
			ret.addAll(tools);
			return ret;
		}
		for (String tool : tools) {
			if (Pattern.compile("(?<![\\w])" + Pattern.quote(tool) + "(?![\\w])").matcher(question).find()) {
				ret.add(tool);
			}
		}
		return ret;
	}

	/**
	 * A mention of {@code tool}: a code span or call with it ({@code `name`}, {@code `name(...)`},
	 * {@code name(...)}), or, for a name with an underscore, the bare word.
	 */
	private static Pattern mention(String tool) {
		String name = Pattern.quote(tool);
		String bare = tool.indexOf('_') >= 0 ? "|(?<![\\w])" + name + "(?![\\w])" : "";
		return Pattern.compile("`" + name + "(?:\\([^`]*\\))?`|(?<![\\w])" + name + "\\s*\\(" + bare);
	}

	/**
	 * Rewrites every mention into plain words (the last resort, after one send-back): a call or
	 * code span with a tool becomes {@link #phrase}, its arguments are dropped, and any other JSON
	 * object is removed. Text without mentions comes back unchanged.
	 */
	static String rewrite(String text, Collection<String> tools) {
		if (text == null) {
			return null;
		}
		String ret = text;
		for (String tool : tools) {
			String name = Pattern.quote(tool);
			String phrase = Matcher.quoteReplacement(phrase(tool));
			// `name(...)` and `name`, then name(...) with its balanced arguments, then the bare word
			ret = ret.replaceAll("`" + name + "(?:\\([^`]*\\))?`", phrase);
			ret = replaceCalls(ret, tool, phrase(tool));
			if (tool.indexOf('_') >= 0) {
				ret = ret.replaceAll("(?<![\\w])" + name + "(?![\\w])", phrase);
			}
		}
		ret = dropJson(ret);
		// "call showing it in the window" and similar leftovers of "call/invoke/run the tool"
		ret = ret.replaceAll("(?i)\\b(call|invoke|run)\\s+(the\\s+)?(tool\\s+)?(?=" + verbsAfter(tools) + ")", "");
		return ret.replaceAll("[ \\t]{2,}", " ").replaceAll(" +([.,;:])", "$1");
	}

	/** An alternation of the phrases, to find a "call" or "run" left in front of one. */
	private static String verbsAfter(Collection<String> tools) {
		StringBuilder ret = new StringBuilder();
		for (String tool : tools) {
			if (ret.length() > 0) {
				ret.append('|');
			}
			ret.append(Pattern.quote(phrase(tool)));
		}
		return ret.length() == 0 ? "(?!)" : ret.toString();
	}

	/** Replaces each {@code tool(...)} with {@code phrase}, dropping the balanced arguments. */
	private static String replaceCalls(String text, String tool, String phrase) {
		Matcher m = Pattern.compile("(?<![\\w])" + Pattern.quote(tool) + "\\s*\\(").matcher(text);
		StringBuilder ret = new StringBuilder();
		int from = 0;
		while (m.find(from)) {
			int end = closing(text, m.end() - 1, '(', ')');
			ret.append(text, from, m.start()).append(phrase);
			from = end < 0 ? m.end() : end + 1;
		}
		return ret.append(text.substring(from)).toString();
	}

	/** Removes each JSON object, a balanced {...} that starts with a quoted key. */
	private static String dropJson(String text) {
		StringBuilder ret = new StringBuilder();
		int from = 0;
		Matcher m = Pattern.compile("\\{\\s*\"").matcher(text);
		while (m.find(from)) {
			int end = closing(text, m.start(), '{', '}');
			if (end < 0) {
				break;
			}
			ret.append(text, from, m.start());
			from = end + 1;
		}
		return ret.append(text.substring(from)).toString().replace("()", "");
	}

	/** The index of the bracket that closes the one at {@code open}, or -1. */
	private static int closing(String text, int open, char opening, char closing) {
		int depth = 0;
		boolean quoted = false;
		for (int i = open; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '"' && (i == 0 || text.charAt(i - 1) != '\\')) {
				quoted = !quoted;
			} else if (!quoted && c == opening) {
				depth++;
			} else if (!quoted && c == closing && --depth == 0) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * The desktop's label for a bundle key, in {@code locale}.
	 *
	 * @throws MissingResourceException if the key is not in the bundle
	 */
	static String label(String key, Locale locale) {
		return ResourceBundle.getBundle(GUI_BUNDLE, locale).getString(key);
	}

	/**
	 * The prompt's lines on where each action is in the desktop, with the labels in the user's
	 * language: "- show_in_window: click **Compile Bayesian Network** in the toolbar".
	 */
	static String uiPaths(Locale locale) {
		StringBuilder ret = new StringBuilder();
		for (String[] row : UI) {
			String how = row[1] == null ? row[2] : String.format(row[2], label(row[1], locale));
			ret.append("- ").append(row[0]).append(": ").append(how).append('\n');
		}
		return ret.toString();
	}
}
