package unbbayes.controller;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;

import unbbayes.actions.NumberAnswer;
import unbbayes.actions.NumericNodes;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.CalculatedNumbers;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.Debug;

/**
 * The present answer of a network window, as far as numbers need more than the probabilities in the nodes (#4031,
 * docs/design/numeric-nodes.md): what is believed about each number, and for each node whether its answer is exact. The card on the
 * canvas and the list of nodes read it from here, so they always say the same.
 * <p>
 * {@link SENController} has one, and renews it after each calculation. In between it doesn't change, also when a finding is entered
 * that isn't calculated yet. In a network without a number it is empty.
 * <p>
 * <b>Time:</b> the curve of a number with thousands of combinations of its parents' states takes seconds. Such a number is
 * calculated on another thread: its average comes first, and {@link #setListener} is told each time.
 */
public final class WindowAnswer {

	/**
	 * With more combinations of the parents' states than this, of all numbers calculated so far together, the next number is
	 * calculated outside the window's thread.
	 */
	static final int MOST_AT_ONCE = 1024;

	private CalculatedNumbers calculated;
	/** what a picture shows without evidence; it stays while evidence is added */
	private Map<Node, double[]> usual;
	private volatile Map<Node, NumberAnswer> numbers = Collections.emptyMap();
	private volatile Map<Node, Boolean> approximate = Collections.emptyMap();
	/** the numbers of the answers so far, so that a late one from another thread is recognized */
	private volatile int answer;
	private volatile Runnable listener;
	private ExecutorService thread;

	/** @param listener called on the interface thread when a number that takes longer is ready; null for none */
	void setListener(Runnable listener) {
		this.listener = listener;
	}

	/**
	 * Call it when the network was compiled, without evidence. It isn't tied to the interface thread.
	 */
	synchronized void compiled(Network network) {
		calculated = null;
		usual = Collections.synchronizedMap(new IdentityHashMap<Node, double[]>());
		if (network instanceof ProbabilisticNetwork && anyNumberIn(network)) {
			try {
				calculated = CalculatedNumbers.of((ProbabilisticNetwork) network);
			} catch (NumericModelException e) {
				Debug.println(getClass(), "Only the steps of its numbers can be shown", e);
			}
		}
		renew(network);
	}

	/** Call it after each other calculation, when the nodes have their new probabilities. */
	synchronized void renew(Network network) {
		int now = ++answer;
		Map<Node, NumberAnswer> found = Collections.synchronizedMap(new IdentityHashMap<Node, NumberAnswer>());
		Map<Node, Boolean> close = new IdentityHashMap<Node, Boolean>();
		if (anyNumberIn(network)) {
			Map<ProbabilisticNode, NumericFinding> none = Collections.emptyMap();
			boolean utilities = !AnswerPrecision.ofUtilities(network, none).isExact();
			Map<ProbabilisticNode, NumericSummary> later = new LinkedHashMap<ProbabilisticNode, NumericSummary>();
			long combinations = 0;
			for (Node node : network.getNodes()) {
				close.put(node, node instanceof UtilityNode || node instanceof DecisionNode ? utilities
						: !AnswerPrecision.of(network, node, none).isExact());
				if (NumericNodes.isNumber(node)) {
					ProbabilisticNode number = (ProbabilisticNode) node;
					NumericSummary summary = summary(number);
					if (summary == null || !summary.isKnownInside()) {
						found.put(node, steps(number, !close.get(node)));
					} else if (combinations + combinations(number) > MOST_AT_ONCE) {
						later.put(number, summary);
					} else {
						combinations += combinations(number);
						found.put(node, NumberAnswer.of(summary, number.getNumericPart().getType(), usual(usual, number,
								() -> NumberAnswer.shownBy(summary, number.getNumericPart().getType()))));
					}
				}
			}
			if (!later.isEmpty()) {
				calculateLater(now, later, found);
			}
		}
		numbers = found;
		approximate = close;
	}

	private NumericSummary summary(ProbabilisticNode number) {
		try {
			return calculated == null ? null : calculated.summary(number);
		} catch (NumericModelException e) {
			return null; // another way to calculate, or impossible findings: the nodes still have the probability of each step
		}
	}

	private static long combinations(Node number) {
		long count = 1;
		for (INode parent : number.getParentNodes()) {
			count *= Math.max(1, parent.getStatesSize());
		}
		return count;
	}

	/**
	 * It calculates without holding the map: else the window would wait for the other thread's slow number. No number is calculated
	 * twice, because each is asked for either on that one thread or in {@link #renew}, which is synchronized.
	 */
	static double[] usual(Map<Node, double[]> known, Node number, Supplier<double[]> work) {
		double[] shown = known.get(number);
		if (shown == null) {
			shown = work.get();
			known.put(number, shown);
		}
		return shown;
	}

	private static boolean anyNumberIn(Network network) {
		return network.getNodes().stream().anyMatch(NumericNodes::isNumber);
	}

	private static NumberAnswer steps(ProbabilisticNode number, boolean exact) {
		BinEdges bins = number.getNumericPart().getEdges();
		double[] edges = new double[bins.getBinCount() + 1];
		double[] chances = new double[bins.getBinCount()];
		for (int i = 0; i < edges.length; i++) {
			edges[i] = bins.getEdge(i);
		}
		for (int i = 0; i < chances.length; i++) {
			chances[i] = ((TreeVariable) number).getMarginalAt(i);
		}
		return NumberAnswer.ofSteps(edges, chances, number.getNumericPart().getType(), exact);
	}

	/** One after the other on one thread, so that what a picture shows without evidence is there before the first evidence. */
	private void calculateLater(int now, Map<ProbabilisticNode, NumericSummary> later, Map<Node, NumberAnswer> found) {
		if (thread == null) {
			ThreadPoolExecutor one = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(), task -> {
				Thread made = new Thread(task, "beliefs about numbers");
				made.setDaemon(true);
				return made;
			});
			one.allowCoreThreadTimeOut(true); // a closed window leaves no thread
			thread = one;
		}
		Map<Node, NumericType> types = new IdentityHashMap<Node, NumericType>(); // now: back in edit mode, a number can get states
		later.keySet().forEach(number -> types.put(number, number.getNumericPart().getType()));
		later.forEach((number, summary) -> thread.execute(() -> publish(now, found, number,
				() -> NumberAnswer.averageOf(summary, types.get(number)))));
		Map<Node, double[]> known = usual; // of this compilation
		later.forEach((number, summary) -> thread.execute(() -> {
			NumericType type = types.get(number);
			double[] shown = usual(known, number, () -> NumberAnswer.shownBy(summary, type)); // also for an answer that is old by now: it had no evidence
			publish(now, found, number, () -> NumberAnswer.of(summary, type, shown));
		}));
	}

	private void publish(int now, Map<Node, NumberAnswer> found, Node number, Supplier<NumberAnswer> work) {
		if (now != answer) {
			return; // there is a newer answer
		}
		found.put(number, work.get());
		SwingUtilities.invokeLater(() -> {
			Runnable told = listener;
			if (now == answer && told != null) {
				told.run();
			}
		});
	}

	/** @return what is believed about a number; null for another node, and while it is calculated */
	public NumberAnswer getNumber(Node node) {
		return numbers.get(node);
	}

	/** @return whether the node's probabilities, or its expected utilities, are close and not exact */
	public boolean isApproximate(Node node) {
		return Boolean.TRUE.equals(approximate.get(node));
	}

	/** @return whether the sign for close stands somewhere: for some node, or only at an end of <i>9 of 10</i> */
	public boolean isAnyApproximate() {
		if (approximate.containsValue(true)) {
			return true;
		}
		Map<Node, NumberAnswer> now = numbers;
		synchronized (now) { // another thread can add one
			return now.values().stream().map(NumberAnswer::getNineOfTen).anyMatch(ends -> ends != null && !(ends[0].isExact() && ends[1].isExact()));
		}
	}
}
