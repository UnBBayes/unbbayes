package unbbayes.actions;

import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;

import org.json.JSONObject;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * What learns from data for the learning actions (issue #1088; design
 * {@code docs/design/mcp-learning.md}, D1). The core has no learner: the Learning plug-in
 * implements this interface and names its class in
 * {@code META-INF/services/unbbayes.actions.DataLearner}. {@link ActionRegistry#standard()}
 * finds it with {@link java.util.ServiceLoader} and only then registers {@code load_data},
 * {@code learn_network} and {@code fit_cpts} (D2), so the core never imports the plug-in.
 * <p>
 * Both methods run on a worker thread of their own and must not touch the session. They
 * should stop soon after {@code cancelled} turns true or their thread is interrupted, by
 * throwing any exception; the call has failed with {@link ActionException#TIMEOUT} by then.
 * <p>
 * <b>Compatibility.</b> Once released, this interface only grows in ways that keep existing
 * learners working: a method added later is a Java 8 {@code default} method, and
 * {@link Request} and {@link Learned} grow only by added constructors or getters, never by a
 * changed one.
 */
public interface DataLearner {

	/** One structure-learning request: the algorithm and the background knowledge. */
	final class Request {
		private final String algorithm;
		private final List<String[]> requiredArcs;
		private final List<String[]> forbiddenArcs;
		private final List<String> order;
		private final double searchSeconds;

		/**
		 * @param algorithm     one of {@link DataLearner#getAlgorithms()}; null for the first
		 * @param requiredArcs  arcs {from, to} the network must have; null for none
		 * @param forbiddenArcs arcs {from, to} it must not have; null for none
		 * @param order         variables that come first, causes before effects; null for none
		 */
		public Request(String algorithm, List<String[]> requiredArcs, List<String[]> forbiddenArcs, List<String> order) {
			this(algorithm, requiredArcs, forbiddenArcs, order, 0);
		}

		/**
		 * A request with a time limit for the structure search (issue #1090).
		 *
		 * @param algorithm     one of {@link DataLearner#getAlgorithms()}; null for the first
		 * @param requiredArcs  arcs {from, to} the network must have; null for none
		 * @param forbiddenArcs arcs {from, to} it must not have; null for none
		 * @param order         variables that come first, causes before effects; null for none
		 * @param searchSeconds how long the structure search may run; when it runs out, a learner
		 *                      that supports it keeps the best structure so far and says so in its
		 *                      report ({@code "stoppedEarly": true}). 0 or less for no limit.
		 */
		public Request(String algorithm, List<String[]> requiredArcs, List<String[]> forbiddenArcs, List<String> order,
				double searchSeconds) {
			this.searchSeconds = Double.isNaN(searchSeconds) || searchSeconds < 0 ? 0 : searchSeconds;
			this.algorithm = algorithm;
			this.requiredArcs = requiredArcs == null ? Collections.<String[]>emptyList() : requiredArcs;
			this.forbiddenArcs = forbiddenArcs == null ? Collections.<String[]>emptyList() : forbiddenArcs;
			this.order = order == null ? Collections.<String>emptyList() : order;
		}

		/** The algorithm; null for the learner's default. */
		public String getAlgorithm() {
			return algorithm;
		}

		/** Arcs {from, to} the network must have. */
		public List<String[]> getRequiredArcs() {
			return requiredArcs;
		}

		/** Arcs {from, to} the network must not have. */
		public List<String[]> getForbiddenArcs() {
			return forbiddenArcs;
		}

		/** Variables that come first, causes before effects; empty for none. */
		public List<String> getOrder() {
			return order;
		}

		/** How long the structure search may run, in seconds; 0 for no limit (issue #1090). */
		public double getSearchSeconds() {
			return searchSeconds;
		}
	}

	/** What {@link DataLearner#learn} found: a network with tables, and a report for the caller. */
	final class Learned {
		private final ProbabilisticNetwork network;
		private final JSONObject report;

		/**
		 * @param network the learned network, with every table filled in
		 * @param report  facts for the caller, e.g. the algorithm and score; may be empty
		 */
		public Learned(ProbabilisticNetwork network, JSONObject report) {
			this.network = network;
			this.report = report == null ? new JSONObject() : report;
		}

		/** The learned network. */
		public ProbabilisticNetwork getNetwork() {
			return network;
		}

		/** Facts for the caller. */
		public JSONObject getReport() {
			return report;
		}
	}

	/**
	 * The algorithms {@link #learn} takes, the default first, e.g. {@code [GES, K2, HillClimbing]}.
	 */
	List<String> getAlgorithms();

	/**
	 * Learns a structure and its tables from {@code data}.
	 *
	 * @param data      the data; its states are the variables' states
	 * @param request   the algorithm and background knowledge
	 * @param cancelled turns true when the call must stop
	 * @return the network and a report
	 * @throws IllegalArgumentException for a request the data or the algorithm cannot meet
	 *                                  (an unknown variable, constraints the algorithm ignores);
	 *                                  its message is shown to the caller
	 * @throws Exception                for anything else, or when cancelled
	 */
	Learned learn(DataTable data, Request request, BooleanSupplier cancelled) throws Exception;

	/**
	 * Fits the tables of {@code network} from {@code data} in place: every chance node with a
	 * column of the same name, with EM when values are missing.
	 *
	 * @param network     a copy of the session's network, which the learner may change freely
	 * @param data        the data
	 * @param priorWeight pseudo-cases per table row, spread as the table's current numbers; 0 for none
	 * @param cancelled   turns true when the call must stop
	 * @return a report: at least {@code fitted}, the names of the nodes fitted
	 * @throws IllegalArgumentException for data the network cannot take (a state it lacks);
	 *                                  its message is shown to the caller
	 * @throws Exception                for anything else, or when cancelled
	 */
	JSONObject fit(ProbabilisticNetwork network, DataTable data, double priorWeight, BooleanSupplier cancelled)
			throws Exception;

	/**
	 * Like {@link #fit(ProbabilisticNetwork, DataTable, double, BooleanSupplier)}, with the
	 * smoothing named: when {@code priorWeight} is 0, every cell of every table gets
	 * {@code pseudocount} cases on top of its count, so a probability is
	 * {@code (n[k] + c) / (n + states * c)}. 1 is add-one smoothing, the four-argument
	 * method's; a tiny value such as {@code 1e-6} is near maximum likelihood (issue #2451). With
	 * a prior ({@code priorWeight} above 0) the prior keeps every row defined and
	 * {@code pseudocount} is not used.
	 * <p>
	 * Added in learning-1.16.0 as a {@code default} method, so a learner written before it keeps
	 * working: the default takes only 1 and refuses any other value.
	 *
	 * @param pseudocount cases per cell when {@code priorWeight} is 0; above 0
	 * @return a report as the four-argument method's
	 * @throws IllegalArgumentException for a pseudocount this learner cannot use
	 * @throws Exception                as the four-argument method
	 */
	default JSONObject fit(ProbabilisticNetwork network, DataTable data, double priorWeight, double pseudocount,
			BooleanSupplier cancelled) throws Exception {
		if (pseudocount != 1 && priorWeight == 0) {
			throw new IllegalArgumentException(
					"this learner smooths with one case per cell only; it takes no other pseudocount");
		}
		return fit(network, data, priorWeight, cancelled);
	}
}
