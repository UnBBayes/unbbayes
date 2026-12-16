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

		/**
		 * @param algorithm     one of {@link DataLearner#getAlgorithms()}; null for the first
		 * @param requiredArcs  arcs {from, to} the network must have; null for none
		 * @param forbiddenArcs arcs {from, to} it must not have; null for none
		 * @param order         variables that come first, causes before effects; null for none
		 */
		public Request(String algorithm, List<String[]> requiredArcs, List<String[]> forbiddenArcs, List<String> order) {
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
}
