package unbbayes.assistant;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * What one build request still needs before its network works (#3069). A build promises a network
 * with every table filled in, compiled and shown (#1725). Small models often stop before that, so
 * {@link Assistant} asks this class, not the model, whether the build is done: it sends the model
 * back with the tables that are missing, at most {@link #MAX_TRIES} times, and arranges and shows
 * the network itself.
 * <p>
 * It is made for one user message and follows the edits that worked. A table counts as filled in
 * once a tool set it, even with equal numbers, which can be what the model meant.
 */
final class BuildProgress {

	/** Most times one message's build is sent back to the model. */
	static final int MAX_TRIES = 5;

	private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;
	/** Words of a request for a whole network, in English and Portuguese. */
	private static final Pattern NETWORK = Pattern.compile("\\b(?:networks?|from scratch|build|construct|rede|redes|do zero"
			+ "|monte|montar|construa|construir)\\b", FLAGS);
	/** A request to open a window or a file; with no word of {@link #BUILD}, nothing is to be filled in. */
	private static final Pattern OPEN = Pattern.compile("\\b(?:open|load|start|abra|abrir|carregue|carregar|inicie)\\b", FLAGS);
	private static final Pattern BUILD = Pattern.compile("\\b(?:build|create|make|construct|from scratch|crie|criar|faça|fazer"
			+ "|monte|montar|construa|construir|do zero)\\b", FLAGS);
	/** A question about networks or UnBBayes ("How do I build a network?"), not a request. */
	private static final Pattern QUESTION = Pattern.compile("^\\W*(?:how|what|why|where|when|which|who|is|are|does|do|did"
			+ "|can i|could i|should|como|o que|por que|porque|onde|quando|qual|quais|quem|existe|é possível|posso)\\b", FLAGS);
	/** A request for one part of a network ("Add a node Rain to the network"). */
	private static final Pattern ONE_PART = Pattern.compile("^\\W*(?:please\\s+|por favor,?\\s+)?(?:add|create|make|build|insert"
			+ "|adicione|acrescente|crie|faça|insira|monte)\\s+(?:(?:a|an|one|the|um|uma|o)\\s+)?(?:(?:new|novo|nova)\\s+)?"
			+ "(?:node|variable|edge|arc|arrow|nó|variável|aresta|arco|ligação)\\b", FLAGS);
	/**
	 * Words of a user who wants a say in the numbers, or to follow along: a question to them then
	 * ends the turn, as in any conversation. When in doubt it matches, because a wrong match only
	 * leaves the build to the model, as before, and a miss would take a decision from the user.
	 */
	private static final Pattern USER_DECIDES = Pattern.compile("\\b(?:step by step|step-by-step|walk me|teach|tutorial|lesson"
			+ "|explain(?:ing)? (?:as|each|every)|with me|together|ask me|check with me|my (?:own )?(?:numbers|estimates|data)"
			+ "|let me (?:choose|give|set|check|decide|review|fill|do|pick|enter|provide)"
			+ "|i(?:'ll| will|'d like to| would like to| want to| can) (?:choose|give|set|check|decide|review|fill|do|pick|enter|provide|tell)"
			+ "|before (?:you )?(?:fill|set|us)\\w*"
			+ "|passo a passo|me (?:ensine|guie|pergunte|explique|mostre como)|ensine|ensinar|tutorial|aula|lição"
			+ "|explicando|explique cada|comigo|juntos|juntas|pergunte|confirme|meus (?:próprios )?(?:números|dados)"
			+ "|minhas (?:próprias )?(?:estimativas|probabilidades)"
			+ "|(?:eu )?(?:quero|vou|gostaria de|posso) (?:escolher|dar|definir|conferir|decidir|revisar|preencher|informar|dizer|passar)"
			+ "|deixe?(?:-me| que eu| eu)|antes de (?:preencher|usar|definir))\\b", FLAGS);
	/** Words of a user who wants the structure alone. */
	private static final Pattern NO_TABLES = Pattern.compile("\\b(?:(?:only|just) the (?:structure|nodes|graph)|structure only"
			+ "|without (?:the |any )?(?:tables|numbers|probabilities)|no (?:tables|probabilities)"
			+ "|(?:don't|do not) (?:fill|set|compile|add (?:the |any )?(?:tables|numbers))"
			+ "|leave the (?:tables|numbers)|(?:só|somente|apenas) (?:a estrutura|os nós|o grafo)"
			+ "|sem (?:as |os )?(?:tabelas|números|probabilidades)|não (?:preencha|defina|compile))\\b", FLAGS);

	/** Nodes whose table a tool set since the last change to its size, in lower case. */
	private final Set<String> given = new HashSet<String>();
	private boolean arranged;
	private boolean shown;
	private boolean answerAsked;
	private int tries;

	/**
	 * Whether {@code text} asks for a whole network and leaves the numbers to the assistant. False
	 * when the user wants to go step by step, to give or check the numbers, or to have no tables.
	 */
	static boolean isRequest(String text) {
		if (text == null) {
			return false;
		}
		String t = text.replace('\u2019', '\''); // a curly apostrophe, as in "I\u2019ll"
		return NETWORK.matcher(t).find() && !QUESTION.matcher(t).find() && !ONE_PART.matcher(t).find()
				&& (BUILD.matcher(t).find() || !OPEN.matcher(t).find()) && !USER_DECIDES.matcher(t).find() && !NO_TABLES.matcher(t).find();
	}

	/** Takes note of the edits of one step that worked, in their order. */
	void edited(List<ChatClient.ToolCall> calls) {
		for (ChatClient.ToolCall call : calls) {
			String tool = call.getName();
			JSONObject args = call.getArguments();
			if (tool.equals("layout_network")) {
				arranged = true;
			} else if (tool.startsWith("set_cpt")) {
				if (!args.optBoolean("partial")) { // some rows: the network knows if any are left
					given.add(key(args.optString("node")));
				}
			} else if (tool.equals("add_edge") || tool.equals("remove_edge")) {
				given.remove(key(args.optString("to"))); // its table has a new size
				arranged = false;
			} else if (tool.equals("add_node") || tool.equals("remove_node")) {
				given.remove(key(args.optString("name")));
				arranged = false;
			} else if (tool.equals("rename_node")) {
				if (given.remove(key(args.optString("name")))) {
					given.add(key(args.optString("new_name")));
				}
			} else if (tool.equals("set_states")) {
				given.clear(); // the node's table and its children's have new sizes
			}
		}
		shown = false; // an edit takes the window back to edit mode
	}

	private static String key(String name) {
		return name.trim().toLowerCase(Locale.ROOT);
	}

	/** The conversation moved to a new, empty window. */
	void newWindow() {
		given.clear();
		arranged = false;
		shown = false;
	}

	void shown() {
		shown = true;
	}

	/** Whether the network was shown compiled after its last edit. */
	boolean isShown() {
		return shown;
	}

	/** Whether the nodes still have to be placed: there are arrows, and no layout since the last one. */
	boolean needsLayout(JSONObject network) {
		JSONArray edges = network == null ? null : network.optJSONArray("edges");
		return !arranged && edges != null && edges.length() > 0;
	}

	/**
	 * The nodes whose table nobody filled in: those {@code describe_network} lists as defaults,
	 * less the ones a tool set. The window tells a default by its values, so a table set to equal
	 * numbers on purpose is in its list.
	 */
	List<String> missing(JSONObject network) {
		List<String> ret = new ArrayList<String>();
		JSONArray defaults = network == null ? null : network.optJSONArray("defaultTables");
		for (int i = 0; defaults != null && i < defaults.length(); i++) {
			if (!given.contains(key(defaults.getString(i)))) {
				ret.add(defaults.getString(i));
			}
		}
		return ret;
	}

	/** Counts one more try; false when they are used up. */
	boolean tryAgain() {
		return tries < MAX_TRIES && ++tries > 0;
	}

	/** True the first time only: the answer is asked for once after the assistant showed the network itself. */
	boolean askForAnswer() {
		boolean first = !answerAsked;
		answerAsked = true;
		return first;
	}
}
