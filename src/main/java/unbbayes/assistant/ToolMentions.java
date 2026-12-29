package unbbayes.assistant;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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

	/**
	 * The bundle with the assistant's own text: per tool, its plain words ({@code toolPhrase.<tool>})
	 * and how to do the same in the desktop ({@code toolUi.<tool>}, with "%s" for the control's
	 * label), in English and Portuguese, so a whole sentence follows the user's language (#1878).
	 */
	static final String TEXT_BUNDLE = "unbbayes.gui.assistant.resources.AssistantResources";

	/** The tools with plain words in {@link #TEXT_BUNDLE}, in the order the bundle lists them. */
	static final String[] PHRASED = { "show_in_window", "compile", "junction_tree", "set_evidence",
			"clear_evidence", "evidence_impact", "query", "set_cpt", "set_cpt_noisy_or", "set_distribution", "suggest_cpt",
			"get_cpt", "describe_network", "check_network", "d_separated", "expected_utilities", "search_docs" };

	/**
	 * The desktop control that does what a tool does, as {tool, bundle key of its label}. The
	 * label comes from {@link #GUI_BUNDLE} and the sentence around it from {@link #TEXT_BUNDLE}
	 * ({@code toolUi.<tool>}), both in the user's language. Shared by the prompt
	 * ({@link #uiPaths(Locale)}) and the tests, which check every key exists in both languages.
	 */
	static final String[][] UI = {
			{ "show_in_window", "compileToolTip" },
			{ "compile", "compileToolTip" },
			{ "junction_tree", "compileToolTip" },
			{ "set_evidence", "propagateToolTip" },
			{ "clear_evidence", "resetBeliefsToolTip" },
			{ "add_edge", "arcToolTip" },
			{ "set_cpt", "CPFTableTitle" },
			{ "suggest_cpt", "CPFTableTitle" },
	};

	/**
	 * Words that expect a verb after them ("you should call ..."): a tool name there cannot become
	 * a phrase like "showing it in the window" and still read well, so the sentence is cut (#1878).
	 */
	private static final String EXPECTS_VERB = "(?:should|can|could|will|would|must|need\\s+to|have\\s+to|please|"
			+ "deve|pode|precisa|vai|por\\s+favor)";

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

	/** Plain words for what {@code tool} does, in English: see {@link #phrase(String, Locale)}. */
	static String phrase(String tool) {
		return phrase(tool, Locale.ENGLISH);
	}

	/**
	 * Plain words for what {@code tool} does in {@code locale}, from {@link #TEXT_BUNDLE}; a tool
	 * with none gets its name with spaces.
	 */
	static String phrase(String tool, Locale locale) {
		ResourceBundle bundle = ResourceBundle.getBundle(TEXT_BUNDLE, locale);
		return bundle.containsKey("toolPhrase." + tool) ? bundle.getString("toolPhrase." + tool) : tool.replace('_', ' ');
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
		return rewrite(text, tools, Locale.ENGLISH);
	}

	/**
	 * As {@link #rewrite(String, Collection)}, with the phrases in {@code locale} (#1878). A
	 * sentence where a tool name follows a word that expects a verb ("you should call
	 * show_in_window") is cut instead: a phrase spliced there would read "you should showing it
	 * in the window".
	 */
	static String rewrite(String text, Collection<String> tools, Locale locale) {
		if (text == null) {
			return null;
		}
		String ret = cutVerbSlots(text, tools);
		for (String tool : tools) {
			String name = Pattern.quote(tool);
			String phrase = Matcher.quoteReplacement(marked(phrase(tool, locale)));
			// `name(...)` and `name`, then name(...) with its balanced arguments, then the bare word
			ret = ret.replaceAll("`" + name + "(?:\\([^`]*\\))?`", phrase);
			ret = replaceCalls(ret, tool, marked(phrase(tool, locale)));
			if (tool.indexOf('_') >= 0) {
				ret = ret.replaceAll("(?<![\\w])" + name + "(?![\\w])", phrase);
			}
		}
		ret = dropJson(ret);
		// "call showing it in the window" and similar leftovers of "call/invoke/run the tool"
		ret = ret.replaceAll("(?i)\\b(call|invoke|run|chame|use|execute)\\s+(the\\s+|a\\s+|o\\s+)?(tool\\s+|ferramenta\\s+)?(?="
				+ verbsAfter(tools, locale) + ")", "");
		// contractions are Portuguese only: English "a suggested table" must not become "à ..."
		if ("pt".equals(locale.getLanguage())) {
			ret = contract(ret);
		}
		ret = ret.replace(OPEN, "").replace(CLOSE, "");
		return ret.replaceAll("[ \\t]{2,}", " ").replaceAll(" +([.,;:])", "$1").trim();
	}

	/** Marks around a phrase the rewrite inserts, so only its own insertions are contracted. */
	private static final String OPEN = "\u0001", CLOSE = "\u0002";

	/** A phrase between the marks {@link #OPEN} and {@link #CLOSE}. */
	private static String marked(String phrase) {
		return OPEN + phrase + CLOSE;
	}

	/**
	 * A Portuguese preposition right before an inserted phrase that starts with an article: "de",
	 * "em", "por" or "a", then the article (o, a, os, as). "em uma" is left as it is.
	 */
	private static final Pattern PREPOSITION = Pattern.compile(
			"(?<![\\p{L}])(de|em|por|a)\\s+" + OPEN + "(os|as|o|a)(?![\\p{L}])",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

	/**
	 * Contracts a Portuguese preposition with the article that starts an inserted phrase (#1878):
	 * "de a compilação" becomes "da compilação", "em a" "na", "por a" "pela", "a o" "ao". Only a
	 * preposition right before a marked phrase changes, so the model's own text is never touched;
	 * a capital preposition keeps its capital ("De a" becomes "Da").
	 */
	static String contract(String text) {
		Matcher m = PREPOSITION.matcher(text);
		StringBuffer ret = new StringBuffer(); // Matcher.appendReplacement takes a StringBuffer at this source level
		while (m.find()) {
			String prep = m.group(1);
			String art = m.group(2).toLowerCase(Locale.ROOT);
			String joined;
			switch (prep.toLowerCase(Locale.ROOT)) {
			case "de":
				joined = "d" + art;
				break;
			case "em":
				joined = "n" + art;
				break;
			case "por":
				joined = "pel" + art;
				break;
			default: // "a": a+o = ao, a+os = aos, a+a = à, a+as = às
				joined = art.startsWith("o") ? "a" + art : "à" + art.substring(1);
			}
			if (Character.isUpperCase(prep.charAt(0))) {
				joined = Character.toUpperCase(joined.charAt(0)) + joined.substring(1);
			}
			// the match ends after the article, so the rest of the phrase and its close mark follow
			m.appendReplacement(ret, Matcher.quoteReplacement(joined));
		}
		m.appendTail(ret);
		return ret.toString();
	}

	/**
	 * Cuts each sentence where a tool name stands where a verb should ("you should call
	 * show_in_window to see it."), keeping the rest of the text as it was.
	 */
	private static String cutVerbSlots(String text, Collection<String> tools) {
		StringBuilder names = new StringBuilder();
		for (String tool : tools) {
			names.append(names.length() == 0 ? "" : "|").append(Pattern.quote(tool));
		}
		if (names.length() == 0) {
			return text;
		}
		Pattern slot = Pattern.compile("(?i)\\b" + EXPECTS_VERB + "\\s+(?:(?:call|invoke|run|use|chamar|usar|executar)\\s+)?"
				+ "(?:the\\s+|a\\s+|o\\s+)?(?:tool\\s+|ferramenta\\s+)?`?(?:" + names + ")(?![\\w])");
		// a sentence runs to . ! ? or a line end, keeping its end mark and the space after it
		Matcher sentence = Pattern.compile("(?:[^.!?\\n]|(?<=\\d)\\.(?=\\d))*(?:[.!?]+[ \\t]*|\\n|$)").matcher(text);
		StringBuilder ret = new StringBuilder();
		while (sentence.find() && sentence.end() > sentence.start()) {
			String s = sentence.group();
			if (!slot.matcher(s).find()) {
				ret.append(s);
			} else if (s.endsWith("\n")) {
				ret.append('\n'); // keep the line break, drop the sentence
			}
		}
		return ret.toString();
	}

	/** An alternation of the phrases, to find a "call" or "run" left in front of one. */
	private static String verbsAfter(Collection<String> tools, Locale locale) {
		StringBuilder ret = new StringBuilder();
		for (String tool : tools) {
			if (ret.length() > 0) {
				ret.append('|');
			}
			ret.append(Pattern.quote(marked(phrase(tool, locale))));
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
		ResourceBundle text = ResourceBundle.getBundle(TEXT_BUNDLE, locale);
		for (String[] row : UI) {
			String how = String.format(text.getString("toolUi." + row[0]), label(row[1], locale));
			ret.append("- ").append(row[0]).append(": ").append(how).append('\n');
		}
		return ret.toString();
	}
}
