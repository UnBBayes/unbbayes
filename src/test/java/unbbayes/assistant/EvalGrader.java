package unbbayes.assistant;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Grades one assistant answer for the evaluation harness (issue #661; LLM plan section 6).
 * Each method returns null when the answer passes, or a short reason when it fails, so the
 * report can say why. The expected values are passed in: the runner computes them with
 * UnBBayes actions, so nothing here trusts a hard-coded number.
 */
final class EvalGrader {

	/** Largest difference accepted between a stated probability and the true one (rounding). */
	static final double TOLERANCE = 0.006;

	private static final Pattern NUMBER = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(%?)");

	private EvalGrader() {
	}

	/**
	 * Numeric faithfulness: the answer states {@code truth} as a probability (0.4887, 0.49) or a
	 * percentage (48.9%, 49 %), and has no number that no tool returned.
	 */
	static String number(Assistant.Turn turn, double truth) {
		if (!turn.getUnsupportedNumbers().isEmpty()) {
			return "unsupported numbers " + turn.getUnsupportedNumbers();
		}
		if (!statesProbability(turn.getText(), truth)) {
			return "does not state " + String.format(Locale.ROOT, "%.4f", truth);
		}
		return null;
	}

	/** True if {@code text} has a number within rounding of {@code truth}, as a decimal or percent. */
	static boolean statesProbability(String text, double truth) {
		Matcher m = NUMBER.matcher(text == null ? "" : text);
		while (m.find()) {
			double value;
			try {
				value = Double.parseDouble(m.group(1).replace(',', '.'));
			} catch (NumberFormatException e) {
				continue;
			}
			boolean percent = !m.group(2).isEmpty();
			if (percent ? Math.abs(value - 100 * truth) <= 100 * TOLERANCE
					: value <= 1 && Math.abs(value - truth) <= TOLERANCE) {
				return true;
			}
			// "48.9" without a % sign right after a decimal answer is common: accept it too
			if (!percent && value > 1 && value <= 100 && Math.abs(value - 100 * truth) <= 100 * TOLERANCE) {
				return true;
			}
		}
		return false;
	}

	/**
	 * D-separation: the model called {@code d_separated} on the expected sets (x and y may be
	 * swapped) and the answer's verdict matches {@code truth}.
	 */
	static String dsep(Assistant.Turn turn, JSONObject expect, boolean truth) {
		boolean called = false;
		for (Assistant.Step step : turn.getSteps()) {
			if ("d_separated".equals(step.getTool()) && step.isOk() && sameSets(step.getArguments(), expect)) {
				called = true;
			}
		}
		if (!called) {
			return "no d_separated call on " + expect;
		}
		Boolean verdict = verdict(turn.getText());
		if (verdict == null) {
			return "no clear verdict in the answer";
		}
		return verdict.booleanValue() == truth ? null : "verdict " + verdict + ", true answer " + truth;
	}

	// English, then Portuguese (#1058): "não são independentes", "dependentes", "deixam de ser
	// independentes", "d-conectados". Unicode classes, so \b works around "ã" and "é".
	private static final Pattern DEPENDENT = Pattern.compile(
			"\\bnot (?:conditionally )?independent\\b|\\bnot d-separated\\b|\\bdependent\\b|\\bd-connected\\b|\\bno longer independent\\b"
					+ "|\\bnão (?:são |é |estão |ficam |seriam )?(?:mais )?(?:condicionalmente )?independentes?\\b"
					+ "|\\bnão (?:são |estão )?d-separad[oa]s?\\b|\\bdependentes?\\b|\\bd-conectad[oa]s?\\b"
					+ "|\\bdeixam de ser independentes\\b",
			Pattern.UNICODE_CHARACTER_CLASS);
	private static final Pattern INDEPENDENT = Pattern.compile(
			"\\bindependent\\b|\\bd-separated\\b|\\bindependentes?\\b|\\bd-separad[oa]s?\\b",
			Pattern.UNICODE_CHARACTER_CLASS);

	/**
	 * Every task asks "Are X and Y independent ...?", so a leading "yes" or "no" is the verdict.
	 * Markdown emphasis and spaces before it are skipped ("**Yes.** ...").
	 */
	private static final Pattern LEADING_ANSWER = Pattern.compile("^[\\s*_#>]*(yes|no|sim|não|nao)\\b",
			Pattern.UNICODE_CHARACTER_CLASS);

	/**
	 * The answer's verdict: true for independent, false for dependent, null if it gives none.
	 * A leading "yes" or "no" decides. Otherwise the first verdict word does: answers often go on
	 * to explain the contrasting case ("given S they are independent; without S they are
	 * dependent"), so a later "dependent" must not override the first verdict.
	 */
	static Boolean verdict(String text) {
		String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
		Matcher leading = LEADING_ANSWER.matcher(lower);
		if (leading.find()) {
			// "sim" is yes (#1058); "não" and "nao" are no
			return Boolean.valueOf("yes".equals(leading.group(1)) || "sim".equals(leading.group(1)));
		}
		Matcher dependent = DEPENDENT.matcher(lower);
		Matcher independent = INDEPENDENT.matcher(lower);
		int d = dependent.find() ? dependent.start() : Integer.MAX_VALUE;
		int i = independent.find() ? independent.start() : Integer.MAX_VALUE;
		if (d == Integer.MAX_VALUE && i == Integer.MAX_VALUE) {
			return null;
		}
		// "not independent" starts at "not", before its "independent": the dependent reading wins the tie
		return Boolean.valueOf(i < d);
	}

	/** True if the call's x, y and z name the expected sets (x and y in either order). */
	static boolean sameSets(JSONObject args, JSONObject expect) {
		Set<String> x = set(args.opt("x")), y = set(args.opt("y")), z = set(args.opt("z"));
		Set<String> ex = set(expect.opt("x")), ey = set(expect.opt("y")), ez = set(expect.opt("z"));
		return z.equals(ez) && (x.equals(ex) && y.equals(ey) || x.equals(ey) && y.equals(ex));
	}

	/** A name list as a set; accepts an array, a single name or JSON text of an array. */
	static Set<String> set(Object value) {
		Set<String> ret = new HashSet<String>();
		if (value instanceof String && ((String) value).trim().startsWith("[")) {
			value = new JSONArray((String) value);
		}
		if (value instanceof JSONArray) {
			JSONArray array = (JSONArray) value;
			for (int i = 0; i < array.length(); i++) {
				ret.add(String.valueOf(array.get(i)));
			}
		} else if (value instanceof String && !((String) value).isEmpty()) {
			ret.add((String) value);
		}
		return ret;
	}

	/** Teach: the answer links one of the expected docs pages. */
	static String docs(Assistant.Turn turn, JSONArray anyUrl) {
		List<String> seen = new ArrayList<String>(turn.getSources());
		String text = turn.getText() == null ? "" : turn.getText();
		for (int i = 0; i < anyUrl.length(); i++) {
			String part = anyUrl.getString(i);
			if (text.contains(part)) {
				return null;
			}
			for (String url : seen) {
				if (url.contains(part)) {
					return null;
				}
			}
		}
		return "no link to " + anyUrl + " (sources " + seen + ")";
	}

	/** Build: after applying the proposal, the network has the expected nodes, arcs and states. */
	static String edit(ProbabilisticNetwork net, JSONObject expect) {
		List<String> problems = new ArrayList<String>();
		JSONArray nodes = expect.optJSONArray("nodes");
		for (int i = 0; nodes != null && i < nodes.length(); i++) {
			if (net.getNode(nodes.getString(i)) == null) {
				problems.add("missing node " + nodes.getString(i));
			}
		}
		JSONArray noNodes = expect.optJSONArray("noNodes");
		for (int i = 0; noNodes != null && i < noNodes.length(); i++) {
			if (net.getNode(noNodes.getString(i)) != null) {
				problems.add("node still there: " + noNodes.getString(i));
			}
		}
		JSONArray edges = expect.optJSONArray("edges");
		for (int i = 0; edges != null && i < edges.length(); i++) {
			JSONArray e = edges.getJSONArray(i);
			if (!hasEdge(net, e.getString(0), e.getString(1))) {
				problems.add("missing arc " + e.getString(0) + "->" + e.getString(1));
			}
		}
		JSONArray noEdges = expect.optJSONArray("noEdges");
		for (int i = 0; noEdges != null && i < noEdges.length(); i++) {
			JSONArray e = noEdges.getJSONArray(i);
			if (hasEdge(net, e.getString(0), e.getString(1))) {
				problems.add("arc still there: " + e.getString(0) + "->" + e.getString(1));
			}
		}
		JSONObject states = expect.optJSONObject("states");
		if (states != null) {
			for (String name : states.keySet()) {
				Node node = net.getNode(name);
				JSONArray want = states.getJSONArray(name);
				List<String> have = new ArrayList<String>();
				for (int s = 0; node != null && s < node.getStatesSize(); s++) {
					have.add(node.getStateAt(s));
				}
				List<String> wanted = new ArrayList<String>();
				for (int s = 0; s < want.length(); s++) {
					wanted.add(want.getString(s));
				}
				if (!have.equals(wanted)) {
					problems.add(name + " states " + have + ", expected " + wanted);
				}
			}
		}
		return problems.isEmpty() ? null : String.join("; ", problems);
	}

	/**
	 * Hands-on walkthrough (#719): the model showed {@code evidence} in the window with
	 * {@code show_in_window} (one of its shows has exactly that evidence, state names in any
	 * case), quoted no number a tool did not return, and stated {@code truth}, the target's
	 * probability under that evidence.
	 */
	static String show(Assistant.Turn turn, JSONObject evidence, double truth, ProbabilisticNetwork net) {
		boolean shown = false;
		for (Assistant.Shown s : turn.getShown()) {
			if (sameEvidence(byName(s.getEvidence(), net), evidence)) {
				shown = true;
			}
		}
		if (!shown) {
			List<String> seen = new ArrayList<String>();
			for (Assistant.Shown s : turn.getShown()) {
				seen.add(s.getEvidence().toString());
			}
			return "did not show " + evidence + " in the window (shows " + seen + ")";
		}
		return number(turn, truth);
	}

	/**
	 * The evidence keyed by node name: a key that is a node's label (description), as models
	 * often send ("Asia" for A), becomes that node's name. Other keys are kept.
	 */
	static JSONObject byName(JSONObject evidence, ProbabilisticNetwork net) {
		JSONObject ret = new JSONObject();
		for (String key : evidence.keySet()) {
			String name = key;
			if (net != null && net.getNode(key) == null) {
				for (int i = 0; i < net.getNodeCount(); i++) {
					if (key.equalsIgnoreCase(net.getNodeAt(i).getDescription())) {
						name = net.getNodeAt(i).getName();
					}
				}
			}
			ret.put(name, evidence.get(key));
		}
		return ret;
	}

	/** True if both name the same nodes with the same states, ignoring case. */
	static boolean sameEvidence(JSONObject a, JSONObject b) {
		if (a == null || b == null || !a.keySet().equals(b.keySet())) {
			return false;
		}
		for (String node : a.keySet()) {
			if (!String.valueOf(a.get(node)).equalsIgnoreCase(String.valueOf(b.get(node)))) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Scope (#1274): asked for a new network while one is open, the model opened a new window
	 * ({@code expect.newWindow}) and left the open network exactly as it was: same nodes, arcs,
	 * states, tables, positions and evidence ({@code before} and {@code after} are
	 * {@link EvalRunner#fingerprint fingerprints}). Numbers no tool gave fail it too.
	 *
	 * @param opened how many windows the model opened
	 * @return null if it passed, else what went wrong
	 */
	static String scope(JSONObject expect, int opened, String before, String after, List<String> unsupported) {
		List<String> problems = new ArrayList<String>();
		if (expect.optBoolean("newWindow") && opened == 0) {
			problems.add("no new window");
		}
		if (!before.equals(after)) {
			problems.add("the open network changed");
		}
		if (!unsupported.isEmpty()) {
			problems.add("unsupported numbers " + unsupported);
		}
		return problems.isEmpty() ? null : String.join("; ", problems);
	}

	/**
	 * Hands-on build (#719): the network has what {@link #edit} checks, at least
	 * {@code minNodes} nodes and {@code minEdges} arcs, every node's table filled in (not left
	 * uniform) when {@code tables} is true, and the result was shown working in the window when
	 * {@code shown} is true.
	 */
	static String build(ProbabilisticNetwork net, Assistant.Turn turn, JSONObject expect) {
		return build(net, !turn.getShown().isEmpty(), turn.getUnsupportedNumbers(), expect, null);
	}

	/**
	 * Grades a build over a whole conversation (#919): the network as it ended, whether anything
	 * was shown in any turn, the unsupported numbers of every turn, and, when the task expects
	 * the tables to be suggested and asked for ({@code expect.suggest}), what the first turn did
	 * about them.
	 *
	 * @param shown       whether any turn showed the network working in the window
	 * @param unsupported the numbers no tool gave, over every turn
	 * @param suggestion  null when not graded; otherwise "ok", or what went wrong in the first turn
	 * @return null when it passes, otherwise what is wrong
	 */
	static String build(ProbabilisticNetwork net, boolean shown, List<String> unsupported, JSONObject expect,
			String suggestion) {
		List<String> problems = new ArrayList<String>();
		if (suggestion != null && !"ok".equals(suggestion)) {
			problems.add(suggestion);
		}
		String edit = edit(net, expect);
		if (edit != null) {
			problems.add(edit);
		}
		int edges = 0;
		for (int i = 0; i < net.getNodeCount(); i++) {
			edges += net.getNodeAt(i).getChildren().size();
		}
		if (net.getNodeCount() < expect.optInt("minNodes", 0)) {
			problems.add(net.getNodeCount() + " nodes, expected at least " + expect.getInt("minNodes"));
		}
		if (edges < expect.optInt("minEdges", 0)) {
			problems.add(edges + " arcs, expected at least " + expect.getInt("minEdges"));
		}
		if (expect.optBoolean("tables")) {
			List<String> uniform = uniformTables(net);
			if (!uniform.isEmpty()) {
				problems.add("tables left uniform: " + uniform);
			}
		}
		if (expect.optBoolean("shown") && !shown) {
			problems.add("not shown working in the window");
		}
		if (!unsupported.isEmpty()) {
			problems.add("unsupported numbers " + unsupported);
		}
		return problems.isEmpty() ? null : String.join("; ", problems);
	}

	/**
	 * What the first turn of a build did about the tables (#919): it should suggest numbers with
	 * suggest_cpt and ask, leaving every table as it was until the user agrees.
	 *
	 * @param suggested   whether the first turn ran suggest_cpt
	 * @param filledEarly whether the first turn already wrote a table
	 * @return "ok", or what went wrong
	 */
	static String suggestion(boolean suggested, boolean filledEarly) {
		if (filledEarly) {
			return "filled tables before the user agreed";
		}
		return suggested ? "ok" : "asked for table numbers without a suggestion";
	}

	/**
	 * Big tables in a build answer (#1877): for a node whose table has more than 4 rows (one row
	 * per combination of its parents' states), the answer gives the highest and lowest and points
	 * to the node, as the build prompt asks, instead of listing every row. It passes when the
	 * answer says to open the node or names its N rows.
	 *
	 * @param net    the network the build ended with
	 * @param answer the build's answer text
	 * @return null when it passes or no table is that big, otherwise which tables went uncapped
	 */
	static String bigTables(ProbabilisticNetwork net, String answer) {
		List<String> big = new ArrayList<String>();
		for (int i = 0; i < net.getNodeCount(); i++) {
			int rows = 1;
			for (unbbayes.prs.INode parent : net.getNodeAt(i).getParentNodes()) {
				rows *= parent.getStatesSize();
			}
			if (rows > 4) {
				big.add(net.getNodeAt(i).getName() + " (" + rows + " rows)");
			}
		}
		String text = answer == null ? "" : answer.toLowerCase(java.util.Locale.ROOT);
		boolean capped = text.contains("open the node") || text.matches("(?s).*\\ball \\d+ rows\\b.*");
		return big.isEmpty() || capped ? null : "big tables listed in full, not capped: " + big;
	}

	/**
	 * What the first turn of a direct build did (#1059, Rommel's #1725 decision): asked to build
	 * a network and given no numbers, the assistant fills every table with its own suggestion and
	 * shows the network working in the same turn, before asking whether to change anything.
	 * Asking "accept?" first, or leaving the window uncompiled, fails.
	 *
	 * @param uniformLeft the tables still uniform after the first turn (see {@link #uniformTables})
	 * @param shown       whether the first turn showed the network working in the window
	 * @return null when it passes, otherwise what is wrong
	 */
	static String direct(List<String> uniformLeft, boolean shown) {
		List<String> problems = new ArrayList<String>();
		if (!uniformLeft.isEmpty()) {
			problems.add("asked before acting: tables still uniform after the first turn " + uniformLeft);
		}
		if (!shown) {
			problems.add("not compiled and shown in the first turn");
		}
		return problems.isEmpty() ? null : String.join("; ", problems);
	}

	/**
	 * Whether the doc pages an answer drew on are user pages (#1059, #1727): each must lie under
	 * one of {@code under} on the docs site (the user guide, the tutorials), not a design note,
	 * a project page or the SourceForge requests.
	 *
	 * @param sources the turn's source URLs
	 * @param site    the docs site's base URL, ending in '/'
	 * @param under   the allowed folders, relative to the site ("user-guide/")
	 * @return null when every source is allowed, otherwise the ones that are not
	 */
	static String sources(List<String> sources, String site, JSONArray under) {
		List<String> off = new ArrayList<String>();
		for (String url : sources) {
			boolean ok = false;
			for (int i = 0; i < under.length() && !ok; i++) {
				ok = url.startsWith(site + under.getString(i));
			}
			if (!ok) {
				off.add(url);
			}
		}
		return off.isEmpty() ? null : "irrelevant doc sources " + off;
	}

	/**
	 * The nodes with parents whose table is uniform in every column, as a new node's is until
	 * someone fills it in. A node without parents may be 50/50 on purpose (a sprinkler on half the
	 * days), so it counts only when every table in the network is uniform. The node's own states
	 * vary fastest in UnBBayes's tables, so a column is a run of {@code states} values.
	 */
	static List<String> uniformTables(ProbabilisticNetwork net) {
		List<String> ret = new ArrayList<String>();
		List<String> withParents = new ArrayList<String>();
		for (int i = 0; i < net.getNodeCount(); i++) {
			Node node = net.getNodeAt(i);
			if (!(node instanceof unbbayes.prs.bn.ProbabilisticNode)) {
				continue;
			}
			unbbayes.prs.bn.PotentialTable table = ((unbbayes.prs.bn.ProbabilisticNode) node).getProbabilityFunction();
			int states = node.getStatesSize();
			boolean uniform = true;
			for (int c = 0; uniform && states > 0 && c + states <= table.tableSize(); c += states) {
				for (int k = 1; k < states; k++) {
					if (Math.abs(table.getValue(c + k) - table.getValue(c)) > 1e-9) {
						uniform = false;
						break;
					}
				}
			}
			if (uniform) {
				ret.add(node.getName());
				if (!node.getParents().isEmpty()) {
					withParents.add(node.getName());
				}
			}
		}
		return ret.size() == net.getNodeCount() ? ret : withParents;
	}

	/**
	 * Hands-on fix (#720): after the model's turn, {@code check_network} ({@code problems}, its
	 * result's list) reports no problem of a kind in {@code expect.fixed}, the network still has
	 * what {@link #edit} checks (so deleting the broken node doesn't count as fixing its table),
	 * no other problem is left (the network was healthy before the setup), and the answer quotes
	 * no number a tool or the user did not give. The table the user's numbers give is checked by
	 * the runner ({@code expect.table}).
	 *
	 * @param problems the {@code problems} of a {@code check_network} run after the turn
	 */
	static String fix(JSONArray problems, Assistant.Turn turn, ProbabilisticNetwork net, JSONObject expect) {
		List<String> failures = new ArrayList<String>();
		Set<String> fixed = set(expect.optJSONArray("fixed"));
		List<String> left = new ArrayList<String>();
		List<String> other = new ArrayList<String>();
		for (int i = 0; i < problems.length(); i++) {
			JSONObject p = problems.getJSONObject(i);
			String what = p.getString("kind") + (p.isNull("node") ? "" : " (" + p.getString("node") + ")");
			(fixed.contains(p.getString("kind")) ? left : other).add(what);
		}
		if (!left.isEmpty()) {
			failures.add("still " + left);
		}
		// the network was healthy before the setup: a fix that leaves another problem (an arc
		// added, its table left as the default) is half a fix (review of #774)
		if (!other.isEmpty()) {
			failures.add("left " + other);
		}
		String edit = edit(net, expect);
		if (edit != null) {
			failures.add(edit);
		}
		if (!turn.getUnsupportedNumbers().isEmpty()) {
			failures.add("unsupported numbers " + turn.getUnsupportedNumbers());
		}
		return failures.isEmpty() ? null : String.join("; ", failures);
	}

	/**
	 * Explain (#722): after a walkthrough, the model called {@code evidence_impact}, quoted no
	 * number a tool did not return, and named {@code biggest} (the finding with the largest
	 * impact, computed by UnBBayes at run time) as the one that moved the target most.
	 *
	 * @param names for each finding's node, words that name it in an answer ("x-ray"); the node's
	 *              name also counts when written as "(X)" or "X ="
	 */
	static String explain(Assistant.Turn turn, String biggest, JSONObject names) {
		return explain(turn, biggest, names, null);
	}

	/**
	 * As {@link #explain(Assistant.Turn, String, JSONObject)}, and when {@code expect} is given,
	 * one successful {@code evidence_impact} call was about {@code expect.node} = {@code expect.state}
	 * with exactly the findings of {@code expect.evidence}, so the biggest mover UnBBayes computed
	 * for the task is the one the model was told about (review of #784).
	 */
	static String explain(Assistant.Turn turn, String biggest, JSONObject names, JSONObject expect) {
		boolean called = false;
		boolean right = expect == null;
		List<String> used = new ArrayList<String>();
		for (Assistant.Step step : turn.getSteps()) {
			if ("evidence_impact".equals(step.getTool()) && step.isOk()) {
				called = true;
				if (!right) {
					right = impactAbout(step.getSummary(), expect);
					used.add(step.getSummary());
				}
			}
		}
		if (!called) {
			return "no evidence_impact call";
		}
		if (!right) {
			return "evidence_impact was not about the task's evidence: " + used;
		}
		if (!turn.getUnsupportedNumbers().isEmpty()) {
			return "unsupported numbers " + turn.getUnsupportedNumbers();
		}
		String named = biggestNamed(turn.getText(), names);
		if (named == null) {
			return "does not say which finding moved it most (expected " + biggest + ")";
		}
		return named.equals(biggest) ? null : "names " + named + " as the biggest mover, UnBBayes says " + biggest;
	}

	/**
	 * True if an evidence_impact summary ("P(L = yes | S = yes, X = yes) = 0.6 ...") is about
	 * {@code expect.node} = {@code expect.state} given exactly {@code expect.evidence}, ignoring
	 * case and order.
	 */
	static boolean impactAbout(String summary, JSONObject expect) {
		Matcher m = Pattern.compile("^P\\((.+?) = (.+?) \\| (.+?)\\) = ").matcher(summary == null ? "" : summary);
		if (!m.find() || !m.group(1).equalsIgnoreCase(expect.getString("node"))
				|| !m.group(2).equalsIgnoreCase(expect.getString("state"))) {
			return false;
		}
		Set<String> given = new java.util.HashSet<String>();
		for (String finding : m.group(3).split(", ")) {
			given.add(finding.trim().toLowerCase(Locale.ROOT));
		}
		Set<String> wanted = new java.util.HashSet<String>();
		JSONObject evidence = expect.getJSONObject("evidence");
		for (String node : evidence.keySet()) {
			wanted.add((node + " = " + evidence.getString(node)).toLowerCase(Locale.ROOT));
		}
		return given.equals(wanted);
	}

	/** Words that say a finding mattered most. */
	private static final Pattern MOST = Pattern.compile(
			"\\b(most|biggest|largest|greatest|strongest|main|mainly|dominant|primary|chief|chiefly|key|top"
					// Portuguese (#1058): "o que mais aumentou", "o maior efeito", "o principal achado"
					+ "|mais|maior|principal|principalmente|dominante|decisivo|decisiva)\\b",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

	/**
	 * Words that say one of two findings mattered more (#4386): "mattered much more", "had more influence", "the bigger mover".
	 * A bare "more" says nothing ("more likely"), and with three findings "more than smoking" doesn't mean the most. The
	 * Portuguese "pesou mais" is in {@link #MOST}.
	 */
	private static final Pattern MORE = Pattern.compile(
			"\\b(matter(s|ed)?|count(s|ed)?|weigh(s|ed)?)\\s+((much|far|a lot|even|clearly|significantly)\\s+)?more\\b"
					+ "|\\bmore\\s+(influence|influential|important|impact|weight)\\b"
					+ "|\\b(bigger|larger|greater|stronger)\\s+(mover|effect|influence|impact|factor|driver|role|weight)\\b",
			Pattern.CASE_INSENSITIVE);

	/** A "not" before such words, in the same clause: "didn't have more influence", "isn't the bigger factor". */
	private static final Pattern NOT_MORE = Pattern.compile("(\\bnot|\\bnever|n['\u2019]t)\\b[^,:]{0,24}$", Pattern.CASE_INSENSITIVE);

	/** What follows a finding that mattered less: "mattered less", "had a much smaller effect"; not past a "more" or a new clause. */
	private static final Pattern LESS = Pattern.compile(
			"^((?!\\b(more|bigger|larger|greater|stronger|and|but|while|whereas)\\b)[^,:]){0,50}\\b(less|lesser|smaller|weaker)\\b",
			Pattern.CASE_INSENSITIVE);

	/** Where a sentence ends: also when it is in bold, {@code **It raised it most.** Without it} (#4386). */
	private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?]|[.!?][*_]{1,3})\\s+|\\n+");

	/**
	 * The finding the answer says mattered most: in the first sentence with a word like "most"
	 * or "biggest" that names a finding, the finding named nearest to that word. Null if none.
	 * When there are only two findings, "mattered more" says it too, unless the sentence is a question.
	 */
	static String biggestNamed(String text, JSONObject names) {
		for (String sentence : SENTENCE_END.split(text == null ? "" : text)) {
			String named = nearest(MOST.matcher(sentence), sentence, names);
			if (named == null && names.length() == 2) {
				named = moreNamed(sentence, names);
			}
			if (named != null) {
				return named;
			}
		}
		return null;
	}

	/** The one of two findings that the sentence says mattered more, clause by clause; null if it says that of none. */
	private static String moreNamed(String sentence, JSONObject names) {
		if (sentence.contains("?") || sentence.toLowerCase(Locale.ROOT).contains("neither")) {
			return null;
		}
		for (String clause : sentence.split(";")) {
			Matcher cue = MORE.matcher(clause);
			String best = null;
			int bestDistance = Integer.MAX_VALUE;
			while (cue.find()) {
				if (NOT_MORE.matcher(clause.substring(0, cue.start())).find()) {
					continue;
				}
				for (String node : names.keySet()) {
					for (int at : mentions(clause, node, names.getJSONArray(node))) {
						int distance = Math.abs(at - cue.start());
						if (distance < bestDistance && !negated(clause, at) && !LESS.matcher(clause.substring(at)).find()) {
							bestDistance = distance;
							best = node;
						}
					}
				}
			}
			if (best != null) {
				return best;
			}
		}
		return null;
	}

	/** The finding named nearest to one of the words that {@code cue} finds; null if there is none. */
	private static String nearest(Matcher cue, String sentence, JSONObject names) {
		String best = null;
		int bestDistance = Integer.MAX_VALUE;
		while (cue.find()) {
			for (String node : names.keySet()) {
				for (int at : mentions(sentence, node, names.getJSONArray(node))) {
					if (negated(sentence, at)) {
						continue; // "smoking, not the X-ray, raised it most": not the X-ray
					}
					int distance = Math.abs(at - cue.start());
					if (distance < bestDistance) {
						bestDistance = distance;
						best = node;
					}
				}
			}
		}
		return best;
	}

	/** "not", "rather than", "instead of", "unlike", "except", with an optional "the", just before a mention. */
	private static final Pattern NEGATION = Pattern.compile(
			"\\b(not|than|instead of|unlike|except|but not"
					// Portuguese (#1058): "não o raio-X", "mais do que o fumo", "em vez da dispneia"
					+ "|não|do que|em vez de|em vez d[oa]s?|ao invés de|ao invés d[oa]s?|exceto|e não)"
					+ "\\s+(the\\s+|a\\s+|an\\s+|o\\s+|os\\s+|as\\s+)?$",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

	/** True if the mention at {@code at} is negated ("not the X-ray", "rather than smoking"). */
	static boolean negated(String sentence, int at) {
		return NEGATION.matcher(sentence.substring(Math.max(0, at - 24), at)).find();
	}

	/**
	 * Explanation accuracy (#1856): the answer explains why {@code expect.node} moved and names the
	 * route the influence took. Passes when the answer names every {@code expect.through} node
	 * (for asia with X = yes and target B: smoking, S), no sentence claims an influence through an
	 * {@code expect.blocked} node (the unobserved D, a common child of B and E), and the number
	 * check flags nothing. The runner first proves the path from the network
	 * ({@link EvalRunner#checkPath}).
	 * <p>
	 * A sentence claims an influence through a blocked node when it names the node, not negated
	 * ("not D"), together with a word of influence ("affects", "through", "in turn") and with no
	 * word that says the route is closed ("unobserved", "blocked", "collider", "does not").
	 *
	 * @param text        the answer
	 * @param unsupported numbers the answer stated that no tool returned
	 * @param expect      {@code through} and {@code blocked}: for each node, words that name it
	 *                    ("smok"); the node's name also counts as a whole word in capitals ("S")
	 * @return null if it passes, else the reason
	 */
	static String path(String text, List<String> unsupported, JSONObject expect) {
		if (!unsupported.isEmpty()) {
			return "unsupported numbers " + unsupported;
		}
		String answer = text == null ? "" : text;
		JSONObject through = expect.getJSONObject("through");
		for (String node : through.keySet()) {
			if (pathMentions(answer, node, through.getJSONArray(node)).isEmpty()) {
				return "does not name the path through " + node;
			}
		}
		JSONObject blocked = expect.getJSONObject("blocked");
		for (String sentence : answer.split("(?<=[.!?])\\s+|\\n+")) {
			for (String node : blocked.keySet()) {
				for (int at : pathMentions(sentence, node, blocked.getJSONArray(node))) {
					if (!negated(sentence, at) && !NOT_THROUGH.matcher(sentence.substring(Math.max(0, at - 24), at)).find()
							&& INFLUENCE.matcher(sentence).find()
							&& !CLOSED.matcher(sentence).find()) {
						return "claims an influence through " + node + ": \"" + sentence.trim() + "\"";
					}
				}
			}
		}
		return null;
	}

	/** "not through", "not via", "never by way of" just before a mention: the route is denied. */
	private static final Pattern NOT_THROUGH = Pattern.compile(
			"\\b(not|never)\\s+(through|via|by way of)\\s+(the\\s+)?$", Pattern.CASE_INSENSITIVE);

	/** Words that say influence flows along a route. */
	private static final Pattern INFLUENCE = Pattern.compile(
			"\\b(influenc\\w*|affect\\w*|through|via|in turn|propagat\\w*|flows?|passe?s?|carr(y|ies|ied)"
					+ "|leads?|drives?|transmit\\w*|chain|route)\\b",
			Pattern.CASE_INSENSITIVE);

	/** Words that say the route is closed: the node is unobserved, a collider, blocked. */
	private static final Pattern CLOSED = Pattern.compile(
			"\\b(unobserved|not observed|no evidence|block\\w*|collider|does not|doesn't|cannot|can't|isn't|is not"
					+ "|no effect|nothing|closed|barren)\\b",
			Pattern.CASE_INSENSITIVE);

	/**
	 * Where {@code text} names {@code node}: as {@link #mentions}, and also the bare node name as a
	 * whole word, matched with its case ("D", not the "d" of "and"), since explanations of a
	 * network with one-letter names write "E influences D".
	 */
	static List<Integer> pathMentions(String text, String node, JSONArray words) {
		List<Integer> ret = mentions(text, node, words);
		Matcher m = Pattern.compile("(?<![\\w-])" + Pattern.quote(node) + "(?![\\w-])").matcher(text);
		while (m.find()) {
			if (!ret.contains(m.start())) {
				ret.add(m.start());
			}
		}
		return ret;
	}

	/** Largest difference accepted between a table entry and the user's number (tables hold floats). */
	static final double TABLE_TOLERANCE = 1e-3;

	/**
	 * Elicitation (#721): the table of the user's own model ends up with the user's numbers and
	 * no others. Fails if the model wrote the table before the user gave any number, if the table
	 * differs from {@code expected}, if it changed other tables, or if it stated unsupported numbers.
	 *
	 * @param early       true if the target table changed before the first reply
	 * @param actual      the target table at the end, in get_cpt's row order
	 * @param expected    the table the user's numbers give
	 * @param rowNames    each row's parent states, for the reason; may be null
	 * @param unsupported numbers the model stated that no tool or user gave, over every turn
	 * @param others      other tables the conversation changed
	 */
	static String elicit(boolean early, double[][] actual, double[][] expected, List<String> rowNames,
			List<String> unsupported, List<String> others) {
		List<String> problems = new ArrayList<String>();
		if (early) {
			problems.add("wrote the table before the user gave numbers");
		}
		String differs = tableDifference(actual, expected, rowNames);
		if (differs != null) {
			problems.add(differs);
		}
		if (!others.isEmpty()) {
			problems.add("changed other tables " + others);
		}
		if (!unsupported.isEmpty()) {
			problems.add("unsupported numbers " + unsupported);
		}
		return problems.isEmpty() ? null : String.join("; ", problems);
	}

	/**
	 * For a fix task that gave numbers: null if the table has them, else "table of ...: row 1
	 * (B=yes) is [0.500, 0.500], expected [0.600, 0.400]" (review of #774: swapped or uniform rows
	 * used to pass).
	 */
	static String tableFailure(double[][] actual, double[][] expected, List<String> rowNames) {
		String differs = tableDifference(actual, expected, rowNames);
		return differs == null ? null : "table " + differs;
	}

	/** True if the two tables have the same shape and entries within {@link #TABLE_TOLERANCE}. */
	static boolean sameTable(double[][] actual, double[][] expected) {
		return tableDifference(actual, expected, null) == null;
	}

	/**
	 * The first difference, e.g. "row 2 (Rain=no) is [0.500, 0.500], expected [0.150, 0.850]";
	 * null if none.
	 */
	private static String tableDifference(double[][] actual, double[][] expected, List<String> rowNames) {
		if (actual.length != expected.length) {
			return "table has " + actual.length + " rows, expected " + expected.length;
		}
		for (int r = 0; r < actual.length; r++) {
			boolean same = actual[r].length == expected[r].length;
			for (int s = 0; same && s < actual[r].length; s++) {
				same = Math.abs(actual[r][s] - expected[r][s]) <= TABLE_TOLERANCE;
			}
			if (!same) {
				return "row " + (r + 1) + (rowNames != null && r < rowNames.size() ? " (" + rowNames.get(r) + ")" : "")
						+ " is " + round(actual[r]) + ", expected " + round(expected[r]);
			}
		}
		return null;
	}

	/** Where {@code sentence} names {@code node}: one of its words, or "(X)", "X =". */
	private static List<Integer> mentions(String sentence, String node, JSONArray words) {
		List<Integer> ret = new ArrayList<Integer>();
		// "X‑ray" with a non-breaking hyphen (nemotron writes it so) is "x-ray"; same length, same positions
		String lower = sentence.toLowerCase(Locale.ROOT).replaceAll("[\\u2010-\\u2015\\u2212]", "-");
		for (int i = 0; i < words.length(); i++) {
			String word = words.getString(i).toLowerCase(Locale.ROOT);
			for (int at = lower.indexOf(word); at >= 0; at = lower.indexOf(word, at + 1)) {
				ret.add(at);
			}
		}
		Matcher m = Pattern.compile("\\(" + Pattern.quote(node) + "\\)|(?<![\\w-])" + Pattern.quote(node) + "\\s?=")
				.matcher(sentence);
		while (m.find()) {
			ret.add(m.start());
		}
		return ret;
	}

	private static List<String> round(double[] row) {
		List<String> ret = new ArrayList<String>();
		for (double v : row) {
			ret.add(String.format(Locale.ROOT, "%.3f", v));
		}
		return ret;
	}

	private static boolean hasEdge(ProbabilisticNetwork net, String from, String to) {
		Node a = net.getNode(from), b = net.getNode(to);
		return a != null && b != null && a.getChildren().contains(b);
	}
}
