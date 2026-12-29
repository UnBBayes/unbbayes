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
	/** A request for parts of a network ("Add nodes Rain and Snow to the network"). */
	private static final Pattern PARTS = Pattern.compile("^\\W*(?:please\\s+|por favor,?\\s+)?(?:add|create|make|build|insert|connect"
			+ "|link|adicione|acrescente|crie|faça|insira|monte|conecte|ligue)\\s+(?:(?:an?|the|one|two|three|some|more|another|new|\\d+"
			+ "|uma?|o|os|as|dois|duas|três|mais|outr[oa]s?|nov[oa]s?|alguns|algumas)\\s+)*"
			+ "(?:nodes?|variables?|edges?|arcs?|arrows?|nó|nós|variável|variáveis|arestas?|arcos?|setas?|ligação|ligações)\\b", FLAGS);
	/**
	 * Any mention of numbers or tables. The user may want to give, guard or skip them, in more ways
	 * than a list can hold, so the numbers are theirs unless {@link #HANDED_OVER} says otherwise.
	 */
	private static final Pattern NUMBERS = Pattern.compile("%|\\b0[.,]\\d|\\b\\d+ (?:in|of|out of|em|de|a)(?: cada)? \\d"
			+ "|\\b(?:numbers?|rates?|taxas?|odds|numeric\\w*|figures|values?|probabilit\\w+|estimat\\w+|tables?"
			+ "|likelihoods?|chances?|prevalence|incidence|frequenc\\w+|statistics|parameters?|distributions?"
			+ "|how (?:common|likely|often)|\\d+/\\d+|one (?:in|out of) \\w+"
			+ "|prevalência|incidência|frequências?|estatísticas?|parâmetros?|distribuiç\\w+|(?:quão|qu[ea]) (?:comum|provável|frequente)"
			+ "|uma? (?:em|a) (?:cada )?(?:\\d+|dois|duas|três|quatro|cinco|dez|vinte|cem|mil)"
			+ "|cpts?|percent\\w*|priors?|números?|valor(?:es)?|probabilidades?|estimativas?|estim[ae]\\w*|tabelas?|porcentage\\w+"
			+ "|percentua\\w+|my data|have (?:the |some |real )?data|tenho (?:os |alguns )?dados|meus dados)\\b", FLAGS);
	private static final String EN_NUMBERS = "(?:numbers?|probabilit(?:y|ies)|estimates?|tables?|data)";
	private static final String PT_NUMBERS = "(?:números?|probabilidades?|estimativas?|tabelas?|dados)";
	/**
	 * A cause, not a number: "smoking raises the chance of lung cancer". Only with such a verb: "the
	 * chance of flu is in the paper" is about a number. So is an amount later in the sentence ("by
	 * half", "to one in ten").
	 */
	private static final Pattern CAUSE = Pattern.compile("\\b(?:rais\\w+|increas\\w+|reduc\\w+|lower(?:s|ed|ing)?"
			+ "|aument\\w+|elev\\w+|reduz\\w*|diminu\\w+) (?:the |a |as )?"
			+ "(?:chances?|likelihood|probability|probabilidade) (?:of|de|d[aeo]s?)\\b"
			+ "(?![^.!;\\n]*(?:\\d|\\b(?:by|to|half|twice|double|times|fold|twofold|por|para|metade|dobro|vezes|em)\\b))", FLAGS);
	/** The user has no numbers. Alone it hands nothing over: "I don't have the numbers, my colleague does". */
	private static final Pattern LACKS = Pattern.compile("\\b(?:(?:(?:don't|do not) have|have no) (?:any |the |real )?" + EN_NUMBERS
			+ "|não tenho (?:os |as |nenhum |nenhuma )?" + PT_NUMBERS + ")\\b", FLAGS);
	/**
	 * The numbers are named as what is handed over: "use your best judgment", "you choose the
	 * numbers". "You choose the nodes" is about something else, and "show me your estimates" hands
	 * nothing over. The sentence has to end there, since anything after it may be a limit ("that are
	 * missing from the paper", "unless I say otherwise"), and "when" or "if" before it is one too.
	 */
	private static final Pattern HANDED_OVER = Pattern.compile("(?<!\\b(?:when|if|once|should|quando|se) )\\b(?:"
			+ "(?:use|using|with) your (?:own )?(?:best |realistic )?(?:judge?ment|guess(?:es)?|" + EN_NUMBERS + ")"
			+ "|you (?:can |should )?(?:choose|pick|decide|estimate|set|fill in) (?:all )?(?:the |any )?(?:other )?" + EN_NUMBERS
			+ "|(?:use|usando|com) (?:o |as |os )?(?:seu|teu|suas|tuas|seus|teus) (?:próprio |próprias |próprios |melhor |melhores )?"
			+ "(?:julgamento|critério|bom senso|" + PT_NUMBERS + ")"
			+ "|(?:so|please) (?:estimate|fill in) (?:all )?(?:the )?" + EN_NUMBERS
			+ "|você (?:pode )?(?:escolh\\w+|decid\\w+|defin\\w+|estim\\w+|preench\\w+) (?:todos |todas )?(?:os |as )?(?:outros |outras )?"
			+ PT_NUMBERS + ")\\b(?: (?:for|in) (?:all )?(?:the )?" + EN_NUMBERS + "\\b| (?:para|em|n[ao]s) (?:todas )?(?:as |os )?"
			+ PT_NUMBERS + "\\b)?+(?=\\s*(?:[.!;]|\\R|$))", FLAGS);
	/**
	 * Words of a user who wants a say, sets the pace or wants to learn: a question to them then ends
	 * the turn, as in any conversation. They win over {@link #HANDED_OVER}. The list is broad on
	 * purpose: a wrong match only leaves the build to the model, as before #3069, and a miss would
	 * take a decision from the user.
	 */
	private static final Pattern USER_DECIDES = Pattern.compile("\\b(?:"
			// a say in it
			+ "ask|asking|wait (?:for|until|before)|confirm\\w*|approv\\w+|check (?:with|them|it|the|each|before)|review|from me|you need"
			// a claim to the numbers, or a delay
			+ "|mine|ours|i(?: have(?! no\\b)|'ve| provide| give| bring| supply| set| choose| fill)|we (?:have|provide|give)|our|come from|not? yet|yet|empty|before"
			+ "|let me|let us|let's|i'll|i will|i'm going to|i am going to|we'll|we will|i can|my own"
			+ "|i(?: want|'d like| would like) to (?!build|create|make|have|see|get)"
			+ "|(?:don't|do not|never|not|without) (?:\\w+ ){0,2}(?:invent\\w*|mak(?:e|ing)|guess\\w*|assum\\w+|estimat\\w+|us(?:e|ing)|choos\\w+)"
			+ "|pergunt\\w+|confirme\\w*|aprov\\w+|confer\\w+|revis\\w+|de mim|você precisa|espere|deix[ae]\\w*|vou|vamos|eu mesm[oa]|posso"
			+ "|minhas?|meus?|noss[oa]s?|(?<!não )tenho|eu (?:te |lhe )?(?:passo|dou|forneço|informo|escolho|defino|preencho|trago)|vêm d\\w+"
			+ "|ainda não|ainda|vazi[oa]s?|antes de"
			+ "|quero (?!uma|criar|montar|construir|fazer|ver|que você)|gostaria de (?!uma|criar|montar|construir|ter|ver)"
			+ "|(?:não|sem|nunca) (?:\\w+ ){0,2}(?:invent\\w+|chut\\w+|adivinh\\w+|estim\\w+|us[ea]\\w*|suponh\\w+|escolh\\w+)"
			// the pace
			+ "|step by step|step-by-step|at a time|one by one|slowly|first|primeiro|with me|together|passo a passo|(?:de cada|por) vez|uma? (?:a|por) uma?"
			+ "|devagar|comigo|junt[oa]s"
			// to learn
			+ "|learn|teach\\w*|tutorial|lesson|guide|walk me|show me how|explain\\w*|understand|aprend\\w+|ensin\\w+|gui[ae]|guiar|aula|lição"
			+ "|expli\\w+|entender|mostr\\w+ como"
			+ ")\\b", FLAGS);
	/** Words of a user who wants the structure alone. */
	private static final Pattern STRUCTURE_ONLY = Pattern.compile("\\b(?:(?:only|just)(?: the)? (?:structure|nodes|graph|arrows|arcs|skeleton)"
			+ "|structure only|(?:don't|do not) (?:fill|set|compile)|later|(?:só|somente|apenas) (?:a |os |as |o )?(?:estrutura|nós|grafo|setas)"
			+ "|não (?:preencha|defina|compile)|mais tarde)\\b", FLAGS);

	/** Nodes whose table a tool set since the last change to its size, in lower case. */
	private final Set<String> given = new HashSet<String>();
	private boolean arranged;
	private boolean shown;
	private boolean answerAsked;
	private int tries;

	/**
	 * Whether {@code text} asks for a whole network and leaves the numbers to the assistant. False
	 * when it mentions numbers without handing them over, or when the user wants a say, to go at
	 * their own pace, to learn, or to have no tables.
	 */
	static boolean isRequest(String text) {
		if (text == null) {
			return false;
		}
		String t = text.replace('\u2019', '\''); // a curly apostrophe, as in "I\u2019ll"
		return NETWORK.matcher(t).find() && (BUILD.matcher(t).find() || !OPEN.matcher(t).find())
				&& !QUESTION.matcher(t).find() && !PARTS.matcher(t).find()
				&& leavesNumbers(t)
				&& !USER_DECIDES.matcher(t).find() && !STRUCTURE_ONLY.matcher(t).find();
	}

	/** Whether {@code text} says nothing of numbers, or every mention of them is part of handing them over. */
	private static boolean leavesNumbers(String text) {
		String told = CAUSE.matcher(text).replaceAll(" ");
		String rest = HANDED_OVER.matcher(told).replaceAll(" ");
		boolean lacks = LACKS.matcher(rest).find();
		return (!lacks || !rest.equals(told)) && !NUMBERS.matcher(LACKS.matcher(rest).replaceAll(" ")).find();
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
