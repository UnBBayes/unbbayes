package unbbayes.mcp;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.AbstractAction;
import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.Args;
import unbbayes.actions.NetworkSession;
import unbbayes.actions.Schema;

/**
 * {@code bayes_update} (issue #1494): the question-shaped tool for the most common Bayesian question,
 * "a condition has this base rate, a test finds it this often and gives a false alarm this often: how
 * likely is it after a positive (or negative) result?".
 * <p>
 * Without it a model has to build a network (new_network, add_node, add_edge, set_cpt) before it can
 * query, and models that think they can do the arithmetic in their heads never start. Here the whole
 * question is one call.
 * <p>
 * <b>How the number is computed</b> (no formula of our own): the call builds a small network with
 * {@code create_network} and asks it with {@code query}, so the answer is the junction tree's.
 * <pre>
 *   Hypothesis --> Test1, Test2, ...      (every test is a child of the hypothesis only)
 *   P(Test_i = positive | H)     = sensitivity_i
 *   P(Test_i = positive | not H) = false_positive_rate_i
 * </pre>
 * The tests are therefore taken to be conditionally independent given the hypothesis; the result says
 * so, because a model that has two tests which share a cause must not read the number as exact.
 * <p>
 * Like {@code new_network} it starts a network session: the result carries the new network's id
 * (added by {@link McpTools}), and the findings are left in it, so a model can go on with
 * {@code query}, {@code evidence_impact}, {@code save_network} and so on.
 * <p>
 * <b>Validation:</b> every probability must be a number in [0, 1], and none has a default: a missing
 * prior, sensitivity or false-positive rate is an error that says which one.
 */
final class BayesUpdate extends AbstractAction {

	/** The tool's name. */
	static final String NAME = "bayes_update";

	/** The first state of every node: the hypothesis is true / the test came out positive. */
	static final String YES = "yes";
	/** The second state: false / negative. */
	static final String NO = "no";
	/** What a result may be. */
	static final String POSITIVE = "positive";
	static final String NEGATIVE = "negative";

	/** Names a network node may have (the core's rule: letters, digits and _, starting with a letter). */
	private static final String NAME_PATTERN = "[A-Za-z][A-Za-z0-9_]{0,63}";
	/**
	 * Most test results one call takes. Each result is a node and one more query, so the work grows with the
	 * square of the list; a real question has a handful of tests (#1494 review).
	 */
	static final int MAX_RESULTS = 20;
	/** Said in every result, so a client can show where the number came from. */
	static final String SOURCE = "UnBBayes exact inference (junction tree)";
	/** Said in every result: what the number assumes. */
	static final String ASSUMPTION = "Each test depends only on the hypothesis: given whether the hypothesis is true, "
			+ "the tests are independent of each other.";

	private final ActionRegistry registry;

	/** @param registry the registry whose {@code create_network}, {@code query} and {@code set_evidence} do the work */
	BayesUpdate(ActionRegistry registry) {
		super(NAME,
				"Use this for a question of the form 'a condition has base rate p; a test finds it with sensitivity s "
						+ "and gives a false alarm with rate f; the result is positive (or negative): how likely is "
						+ "the condition now?' (medical screening, spam filters, fraud alerts, any 'how likely is it "
						+ "really' after a signal). Give the prior and one entry per test result; the answer is "
						+ "P(hypothesis | results), computed by UnBBayes exact inference, with the posterior after "
						+ "each result in turn. Several results are combined as independent tests of the same "
						+ "hypothesis. Always quote the numbers it returns instead of working them out yourself. "
						+ "Needs all the numbers: ask the user for any that are missing, never guess them. Starts a "
						+ "network (returned as 'network'), so you can go on with query, set_evidence or save_network.",
				Schema.object()
						.required("prior", Schema.number("P(hypothesis) before any result, the base rate, between 0 and 1, "
								+ "e.g. 0.01 for 1 woman in 100"))
						.required("results", Schema.list("One entry per test result, in the order they came",
								resultSchema()))
						.optional("hypothesis", Schema.string("A name for the hypothesis, letters, digits and _, "
								+ "starting with a letter, e.g. Cancer (default Hypothesis)")),
				false);
		this.registry = registry;
	}

	/** The schema of one entry of {@code results}. */
	private static JSONObject resultSchema() {
		return new JSONObject().put("type", "object")
				.put("properties", new JSONObject()
						.put("sensitivity", Schema.number("P(test positive | hypothesis true), between 0 and 1, "
								+ "e.g. 0.8 for a test that finds 80% of cases"))
						.put("false_positive_rate", Schema.number("P(test positive | hypothesis false), between 0 and 1, "
								+ "e.g. 0.096 for 9.6% of healthy people testing positive"))
						.put("result", Schema.choice("What this test showed", POSITIVE, NEGATIVE))
						.put("name", Schema.string("A name for the test, letters, digits and _, starting with a "
								+ "letter, e.g. Mammogram (default Test1, Test2, ...)")))
				.put("required", new JSONArray().put("sensitivity").put("false_positive_rate").put("result"))
				.put("additionalProperties", false);
	}

	/** One validated test result. */
	private static final class TestResult {
		final String name;
		final double sensitivity;
		final double falsePositiveRate;
		final boolean positive;

		TestResult(String name, double sensitivity, double falsePositiveRate, boolean positive) {
			this.name = name;
			this.sensitivity = sensitivity;
			this.falsePositiveRate = falsePositiveRate;
			this.positive = positive;
		}

		String state() {
			return positive ? YES : NO;
		}
	}

	@Override
	protected ActionResult run(NetworkSession session, Args args) throws ActionException {
		if (session.isGroupOpen()) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, NAME + " cannot run inside a batch",
					"Call it on its own.");
		}
		// 1. validate everything before touching the session
		if (!args.has("prior")) {
			throw missing("prior", "the base rate: P(hypothesis) before any result");
		}
		double prior = probability("prior", args.optNumber("prior", Double.NaN));
		String hypothesis = args.optString("hypothesis");
		hypothesis = hypothesis == null || hypothesis.isEmpty() ? "Hypothesis" : hypothesis;
		checkName("hypothesis", hypothesis);
		JSONArray entries = args.optArray("results");
		if (entries == null || entries.length() == 0) {
			throw missing("results", "at least one test result, each with sensitivity, false_positive_rate and result");
		}
		if (entries.length() > MAX_RESULTS) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					"results has " + entries.length() + " entries; at most " + MAX_RESULTS + " are taken in one call",
					"A question with that many tests is better built with create_network, or split into several calls.");
		}
		List<TestResult> tests = parse(entries, hypothesis);

		// 2. build the network from one create_network spec: the hypothesis, then each test below it
		JSONArray nodes = new JSONArray();
		nodes.put(new JSONObject().put("name", hypothesis).put("states", new JSONArray().put(YES).put(NO))
				.put("cpt", new JSONArray().put(new JSONObject().put("probabilities",
						new JSONArray().put(prior).put(1 - prior)))));
		for (TestResult test : tests) {
			JSONArray cpt = new JSONArray()
					.put(new JSONObject().put("given", new JSONObject().put(hypothesis, YES))
							.put("probabilities", new JSONArray().put(test.sensitivity).put(1 - test.sensitivity)))
					.put(new JSONObject().put("given", new JSONObject().put(hypothesis, NO))
							.put("probabilities", new JSONArray().put(test.falsePositiveRate).put(1 - test.falsePositiveRate)));
			nodes.put(new JSONObject().put("name", test.name).put("states", new JSONArray().put(YES).put(NO))
					.put("description", test.name + " (yes = positive, no = negative)")
					.put("parents", new JSONArray().put(hypothesis)).put("cpt", cpt));
		}
		// the network's name is the hypothesis's, which passed the same name check
		unwrap(registry.run(session, "create_network",
				new JSONObject().put("name", hypothesis + "_update").put("nodes", nodes)));

		// 3. the posterior after the first result, then the first two, ... (each query's evidence is for
		// that query only), as exact inference on the network
		JSONArray steps = new JSONArray();
		JSONObject evidence = new JSONObject();
		double posterior = prior;
		double probabilityOfEvidence = 1;
		for (TestResult test : tests) {
			evidence.put(test.name, test.state());
			JSONObject data = unwrap(registry.run(session, "query", new JSONObject()
					.put("targets", new JSONArray().put(hypothesis)).put("evidence", new JSONObject(evidence.toString()))));
			posterior = hypothesisIsTrue(data, hypothesis);
			probabilityOfEvidence = data.optDouble("probabilityOfEvidence", Double.NaN);
			steps.put(new JSONObject().put("test", test.name).put("result", test.positive ? POSITIVE : NEGATIVE)
					.put("posterior", posterior).put("probabilityOfEvidence", probabilityOfEvidence));
		}

		// 4. leave all the findings in the session, so the model can go on with this network
		unwrap(registry.run(session, "set_evidence", new JSONObject().put("evidence", evidence)));

		JSONObject out = new JSONObject().put("hypothesis", hypothesis).put("prior", prior)
				.put("posterior", posterior).put("probabilityOfEvidence", probabilityOfEvidence)
				.put("steps", steps).put("source", SOURCE).put("assumption", ASSUMPTION);
		return ok(summary(hypothesis, prior, tests, steps, posterior), out, false);
	}

	/** "P(Cancer) 1% -> Mammogram positive: 7.8% -> ..., computed by UnBBayes exact inference". */
	private static String summary(String hypothesis, double prior, List<TestResult> tests, JSONArray steps,
			double posterior) {
		StringBuilder sb = new StringBuilder("P(").append(hypothesis).append(") starts at ").append(percent(prior));
		for (int i = 0; i < tests.size(); i++) {
			sb.append("; after ").append(tests.get(i).name).append(' ').append(tests.get(i).positive ? POSITIVE : NEGATIVE)
					.append(": ").append(percent(steps.getJSONObject(i).getDouble("posterior")));
		}
		return sb.append(". So P(").append(hypothesis).append(" | results) = ").append(percent(posterior))
				.append(", computed by ").append(SOURCE).append(".").toString();
	}

	/** 0.0783 as "7.83%": four significant digits, enough to quote and to check against a textbook. */
	private static String percent(double p) {
		return new java.math.BigDecimal(p * 100).round(new java.math.MathContext(4)).stripTrailingZeros()
				.toPlainString() + "%";
	}

	/** The result's data, or the action's own error passed on. */
	private static JSONObject unwrap(ActionResult result) throws ActionException {
		if (!result.isOk()) {
			throw result.getError();
		}
		return result.getData();
	}

	/** P(hypothesis = yes) from a query's data. */
	private static double hypothesisIsTrue(JSONObject data, String hypothesis) throws ActionException {
		JSONArray posteriors = data.getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			JSONObject posterior = posteriors.getJSONObject(i);
			if (hypothesis.equals(posterior.getString("node"))) {
				JSONArray states = posterior.getJSONArray("states");
				for (int s = 0; s < states.length(); s++) {
					if (YES.equals(states.getString(s))) {
						return posterior.getJSONArray("probabilities").getDouble(s);
					}
				}
			}
		}
		throw new ActionException(ActionException.INTERNAL, "the query did not report " + hypothesis);
	}

	/** Reads and checks the entries of {@code results}. */
	private static List<TestResult> parse(JSONArray entries, String hypothesis) throws ActionException {
		List<TestResult> ret = new ArrayList<TestResult>();
		Set<String> used = new HashSet<String>();
		used.add(hypothesis);
		for (int i = 0; i < entries.length(); i++) {
			String where = "results[" + i + "]";
			JSONObject entry = entries.optJSONObject(i);
			if (entry == null) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, where + " is not an object",
						"Each result is {sensitivity, false_positive_rate, result}.");
			}
			Set<String> known = new HashSet<String>(java.util.Arrays.asList("sensitivity", "false_positive_rate",
					"result", "name"));
			for (String key : entry.keySet()) {
				if (!known.contains(key)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS, where + " has an unknown field \"" + key + "\"",
							"The fields are sensitivity, false_positive_rate, result and name.");
				}
			}
			if (!entry.has("sensitivity")) {
				throw missing(where + ".sensitivity", "P(test positive | hypothesis true)");
			}
			if (!entry.has("false_positive_rate")) {
				throw missing(where + ".false_positive_rate", "P(test positive | hypothesis false)");
			}
			if (!entry.has("result")) {
				throw missing(where + ".result", "\"positive\" or \"negative\"");
			}
			double sensitivity = probability(where + ".sensitivity", Args.number(entry.get("sensitivity"), where + ".sensitivity"));
			double falsePositiveRate = probability(where + ".false_positive_rate",
					Args.number(entry.get("false_positive_rate"), where + ".false_positive_rate"));
			Object result = entry.get("result");
			String text = result instanceof String ? ((String) result).trim().toLowerCase(Locale.ROOT) : "";
			if (!POSITIVE.equals(text) && !NEGATIVE.equals(text)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						where + ".result is " + JSONObject.wrap(result) + ", not \"positive\" or \"negative\"",
						"Say which way the test came out.");
			}
			String name = entry.has("name") ? String.valueOf(entry.get("name")) : "Test" + (i + 1);
			checkName(where + ".name", name);
			if (!used.add(name)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						where + ".name \"" + name + "\" is already used by the hypothesis, an earlier test or a default name (Test1, Test2, ...)",
						"Give each test its own name, or leave the names out.");
			}
			ret.add(new TestResult(name, sensitivity, falsePositiveRate, POSITIVE.equals(text)));
		}
		return ret;
	}

	/** A probability: a number from 0 to 1 (not NaN). */
	private static double probability(String field, double value) throws ActionException {
		if (Double.isNaN(value) || value < 0 || value > 1) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					field + " is " + (Double.isNaN(value) ? "not a number" : String.valueOf(value))
							+ ", but a probability is between 0 and 1",
					"Use 0.05 for 5%.");
		}
		return value;
	}

	private static ActionException missing(String field, String what) {
		return new ActionException(ActionException.INVALID_ARGUMENTS, field + " is missing",
				"Ask the user for " + what + "; do not assume a value.");
	}

	private static void checkName(String field, String name) throws ActionException {
		if (name == null || !name.matches(NAME_PATTERN)) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, field + " \"" + name + "\" is not a valid name",
					"Use letters, digits and _ only, starting with a letter (e.g. Mammogram), at most 64 characters.");
		}
	}
}
