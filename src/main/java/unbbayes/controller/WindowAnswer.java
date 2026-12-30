package unbbayes.controller;

import java.text.DecimalFormatSymbols;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import javax.swing.SwingUtilities;

import unbbayes.actions.NumberAnswer;
import unbbayes.actions.NumericNodes;
import unbbayes.gui.NumberTexts;
import unbbayes.gui.option.JunctionTreeAlgorithmGUIListener;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.CalculatedNumbers;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.OptionWeights;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.Debug;
import unbbayes.util.PercentText;

/**
 * The present answer of a network window, as far as numbers need more than the probabilities in the nodes (#4031,
 * docs/design/numeric-nodes.md): what is believed about each number, and for each node whether its answer is exact. The card on the
 * canvas and the list of nodes read it from here, so they always say the same.
 * <p>
 * {@link SENController} has one, and renews it after each calculation. In between it doesn't change, also when a finding is entered
 * that isn't calculated yet. In a network without a number it is empty.
 * <p>
 * It also keeps what was observed of numbers, as it was typed: the nodes of the network can't, because a value isn't a state. With such
 * an observation, the answer comes from a copy of the network ({@link ObservedNumbers}).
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
	private Network network;
	private int renewals;
	/** what a picture shows without evidence; it stays while evidence is added */
	private Map<Node, double[]> usual;
	private volatile Map<Node, NumberAnswer> numbers = Collections.emptyMap();
	private volatile Map<Node, Boolean> approximate = Collections.emptyMap();
	/** the answer without evidence, right after the compilation */
	private volatile Map<Node, NumberAnswer> numbersBefore = Collections.emptyMap();
	private Map<Node, Boolean> approximateBefore = Collections.emptyMap();
	/** behind {@link #numbers}, for questions about one value */
	private Map<Node, NumericSummary> summaries = Collections.emptyMap();
	private Map<Node, NumericSummary> summariesBefore = Collections.emptyMap();
	/** what was observed of numbers; replaced, never changed */
	private volatile Map<ProbabilisticNode, NumericFinding> observed = Collections.emptyMap();
	/** the calculation with {@link #observed}; null without an observation, or if the shown beliefs don't count it */
	private volatile ObservedNumbers onCopy;
	private volatile Runnable listener;
	private final List<Runnable> numberListeners = new CopyOnWriteArrayList<Runnable>();
	private Executor thread;
	/** The answer to come back to; its slow numbers are still completed while another one shows. */
	private volatile Kept kept;

	/** One answer. */
	private static final class Kept {
		private Map<ProbabilisticNode, NumericFinding> observed;
		private ObservedNumbers onCopy;
		private Map<Node, NumberAnswer> numbers;
		private Map<Node, Boolean> approximate;
		private Map<Node, NumericSummary> summaries;
		private int renewals;
	}

	/** Remembers the present answer, for {@link #showKept()} after somebody else has calculated another one. */
	synchronized void keep() {
		Kept now = new Kept();
		now.observed = observed;
		now.onCopy = onCopy;
		now.numbers = numbers;
		now.approximate = approximate;
		now.summaries = summaries;
		now.renewals = renewals;
		kept = now;
	}

	/**
	 * Shows the answer of the last {@link #keep()} again, without calculating it.
	 * @return whether another one was there
	 */
	synchronized boolean showKept() {
		Kept before = kept;
		if (before == null || renewals == before.renewals && observed == before.observed) {
			return false;
		}
		observed = before.observed;
		onCopy = before.onCopy;
		numbers = before.numbers;
		approximate = before.approximate;
		summaries = before.summaries;
		renewals++; // for whoever remembers for which answer something was said
		keep();
		return true;
	}

	/** For tests that decide when the slow numbers are calculated. */
	void setThread(Executor thread) {
		this.thread = thread;
	}

	/** @param listener called on the interface thread when a number that takes longer is ready; null for none */
	void setListener(Runnable listener) {
		this.listener = listener;
	}

	/**
	 * Adds a listener for numbers that take longer: until one is ready, {@link #getNumber} is null for it. It doesn't replace
	 * the window's own, and this answer keeps it as long as it lives.
	 *
	 * @param listener called on the interface thread each time more of such a number is ready
	 * @since 5.0
	 */
	public void addNumberListener(Runnable listener) {
		numberListeners.add(listener);
	}

	/**
	 * @param listener one that {@link #addNumberListener} got; it isn't called any more
	 * @since 5.0
	 */
	public void removeNumberListener(Runnable listener) {
		numberListeners.remove(listener);
	}

	/** @return whether {@link #compiled} was called */
	synchronized boolean isCompiled() {
		return network != null;
	}

	/**
	 * Call it when the network was compiled, without evidence. It isn't tied to the interface thread.
	 */
	synchronized void compiled(Network network) {
		calculated = null;
		observe(Collections.<ProbabilisticNode, NumericFinding>emptyMap());
		usual = Collections.synchronizedMap(new IdentityHashMap<Node, double[]>());
		if (network instanceof ProbabilisticNetwork && anyNumberIn(network)) {
			try {
				calculated = CalculatedNumbers.of((ProbabilisticNetwork) network);
			} catch (NumericModelException e) {
				Debug.println(getClass(), "Only the steps of its numbers can be shown", e);
			}
		}
		renew(network, true);
		numbersBefore = numbers;
		approximateBefore = approximate;
		summariesBefore = summaries;
	}

	/** @param findings what is observed of numbers now, in the place of what was before; the answer changes with the next calculation */
	void observe(Map<ProbabilisticNode, NumericFinding> findings) {
		observed = Collections.unmodifiableMap(new LinkedHashMap<ProbabilisticNode, NumericFinding>(findings));
		onCopy = null;
	}

	/** @return the calculation behind what the nodes show, for {@link #goBack}; null if nothing was observed of a number */
	ObservedNumbers getCalculation() {
		return onCopy;
	}

	/** After a refusal: the findings and the calculation from before count again. */
	void goBack(Map<ProbabilisticNode, NumericFinding> findings, ObservedNumbers calculation) {
		observe(findings);
		onCopy = calculation;
	}

	/** @return what is observed of numbers, in the order in which it was entered */
	public Map<ProbabilisticNode, NumericFinding> getObserved() {
		return observed;
	}

	/** @return the value or the range that was observed of a number, as it was typed; null if nothing was, or for another node */
	public NumericFinding getObserved(Node node) {
		return observed.isEmpty() ? null : observed.get(node);
	}

	/**
	 * Calculates the beliefs with what was observed of numbers, and writes them into the nodes. Call it when all other evidence was
	 * propagated in the network. Without such an observation it does nothing. {@link #renew} is next.
	 */
	void calculate(Network network, JunctionTreeAlgorithm algorithm, BooleanSupplier canceled) {
		if (!observed.isEmpty()) {
			ObservedNumbers calculation = ObservedNumbers.calculate((ProbabilisticNetwork) network, algorithm, observed, canceled);
			calculation.showIn();
			onCopy = calculation;
		}
	}

	/** @return ln P(evidence) of the last {@link #calculate}; NaN if the evidence has no probability */
	double getLogProbability() {
		ObservedNumbers calculation = onCopy;
		return calculation == null ? Double.NaN : calculation.getLogProbability(observed);
	}

	/** @return the probability of all evidence, as <i>14.29%</i>, <i>\u2248 14.29%</i> or <i>1.29E-60%</i>; null if it has none */
	public String writeProbability(Locale locale) {
		double log = getLogProbability();
		if (Double.isNaN(log)) {
			return null;
		}
		double probability = Math.exp(log);
		String text = probability >= 0.0001 ? new PercentText(2, locale).format(probability)
				: JunctionTreeAlgorithmGUIListener.percentText(0, log).replace('.', DecimalFormatSymbols.getInstance(locale).getDecimalSeparator());
		return (onCopy.isProbabilityExact() ? "" : NumberTexts.CLOSE + " ") + text;
	}

	/**
	 * @return the options of open decisions that the evidence rules out, as {@link OptionWeights#impossible(Network)}, with what was
	 *         observed of numbers
	 */
	public Map<DecisionNode, Set<Integer>> getImpossibleOptions(Network network) {
		ObservedNumbers calculation = onCopy;
		if (calculation == null) {
			return OptionWeights.impossible(network);
		}
		Map<DecisionNode, Set<Integer>> found = new LinkedHashMap<DecisionNode, Set<Integer>>();
		OptionWeights.impossible(calculation.getEvidence().getNetwork())
				.forEach((twin, options) -> found.put((DecisionNode) network.getNode(twin.getName()), options));
		return found;
	}

	/**
	 * Call it after each other calculation, when the nodes have their new probabilities.
	 * @param counts false if the nodes show the probabilities without any evidence
	 */
	synchronized void renew(Network network, boolean counts) {
		this.network = network;
		renewals++;
		if (!counts) {
			onCopy = null;
			numbers = numbersBefore;
			approximate = approximateBefore;
			summaries = summariesBefore;
			return;
		}
		Map<Node, NumberAnswer> found = Collections.synchronizedMap(new IdentityHashMap<Node, NumberAnswer>());
		Map<Node, Boolean> close = new IdentityHashMap<Node, Boolean>();
		Map<Node, NumericSummary> all = new IdentityHashMap<Node, NumericSummary>();
		Map<ProbabilisticNode, NumericSummary> later = new LinkedHashMap<ProbabilisticNode, NumericSummary>();
		if (anyNumberIn(network)) {
			boolean utilities = !AnswerPrecision.ofUtilities(network, observed).isExact();
			long combinations = 0;
			for (Node node : network.getNodes()) {
				close.put(node, node instanceof UtilityNode || node instanceof DecisionNode ? utilities
						: !AnswerPrecision.of(network, node, observed).isExact());
				if (NumericNodes.isNumber(node)) {
					ProbabilisticNode number = (ProbabilisticNode) node;
					if (observed.containsKey(number) && observed.get(number).isValue()) {
						continue; // there is nothing left to believe
					}
					NumericSummary summary = summary(number);
					if (summary != null) {
						all.put(node, summary);
					}
					if (summary == null || !summary.isKnownInside()) {
						found.put(node, steps(number, !close.get(node)));
					} else if (combinations + combinations(number) > MOST_AT_ONCE) {
						later.put(number, summary);
					} else {
						combinations += combinations(number);
						found.put(node, NumberAnswer.of(summary, number.getNumericPart().getType(), usual(usual, number,
								() -> NumberAnswer.shownBy(summary, number.getNumericPart().getType())), observed.get(number)));
					}
				}
			}
		}
		numbers = found;
		approximate = close;
		summaries = all;
		if (!later.isEmpty()) {
			calculateLater(later, found); // last: the other thread takes an answer that isn't stored yet for an old one, and drops it (#4089)
		}
	}

	private NumericSummary summary(ProbabilisticNode number) {
		try {
			return onCopy != null ? onCopy.getEvidence().summary(number) : calculated == null ? null : calculated.summary(number);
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
	private void calculateLater(Map<ProbabilisticNode, NumericSummary> later, Map<Node, NumberAnswer> found) {
		Map<ProbabilisticNode, NumericFinding> ranges = observed; // it can be another one when the thread gets there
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
		later.forEach((number, summary) -> thread.execute(() -> publish(found, number,
				() -> NumberAnswer.averageOf(summary, types.get(number)))));
		Map<Node, double[]> known = usual; // of this compilation
		later.forEach((number, summary) -> thread.execute(() -> {
			NumericType type = types.get(number);
			double[] shown = usual(known, number, () -> NumberAnswer.shownBy(summary, type)); // also for an answer that is old by now: it had no evidence
			publish(found, number, () -> NumberAnswer.of(summary, type, shown, ranges.get(number)));
		}));
	}

	/** Also for the answer without evidence: the picture of a number that was observed shows it (#4089). */
	private void publish(Map<Node, NumberAnswer> found, Node number, Supplier<NumberAnswer> work) {
		if (!isShown(found)) {
			return; // there is a newer answer
		}
		found.put(number, work.get());
		SwingUtilities.invokeLater(() -> {
			Runnable told = listener;
			if (isShown(found)) {
				if (told != null) {
					told.run();
				}
				numberListeners.forEach(Runnable::run);
			}
		});
	}

	private boolean isShown(Map<Node, NumberAnswer> found) {
		Kept before = kept;
		return found == numbers || found == numbersBefore || before != null && found == before.numbers;
	}

	/** @return what is believed about a number; null for another node, and while it is calculated */
	public NumberAnswer getNumber(Node node) {
		return numbers.get(node);
	}

	/** @return what was believed about a number before any evidence; null for another node, and while it is calculated */
	public NumberAnswer getNumberBefore(Node node) {
		return numbersBefore.get(node);
	}

	/**
	 * @return the probability of this value or a larger one; NaN if it isn't known: when the number itself was observed at a value, and
	 *         inside a step that has only a probability
	 */
	public synchronized double getChanceFrom(Node number, double value) {
		NumericSummary summary = summaries.get(number);
		return summary == null ? Double.NaN : summary.chanceFrom(value);
	}

	/** @return where the step begins and ends that holds nearly all of the answer, although another node uses the value; or null */
	synchronized double[] getWideStep(ProbabilisticNode number) {
		NumericSummary summary = summaries.get(number);
		return summary == null ? null : summary.getWideStep();
	}

	/** @return another number for each answer; it stays the same while a curve of the present answer is added */
	public synchronized int getRenewals() {
		return renewals;
	}

	/** @return which node uses the value of which number, so that the belief about this one is close, not exact */
	public AnswerPrecision getPrecision(Node node) {
		return AnswerPrecision.of(network, node, observed);
	}

	/** @return whether the node's probabilities, or its expected utilities, are close and not exact */
	public boolean isApproximate(Node node) {
		return Boolean.TRUE.equals(approximate.get(node));
	}

	/** @return whether the sign ! stands before a number: nearly all of its answer is in one wide step */
	public synchronized boolean isAnyWide() {
		return summaries.values().stream().anyMatch(summary -> summary != null && summary.getWideStep() != null);
	}

	/** @return as {@link #isAnyApproximate()}, without the numbers that have the sign ! in its place */
	synchronized boolean isAnyClose() {
		Set<Node> wide = summaries.entrySet().stream().filter(each -> each.getValue() != null && each.getValue().getWideStep() != null)
				.map(Map.Entry::getKey).collect(Collectors.toSet());
		if (approximate.entrySet().stream().anyMatch(each -> each.getValue() && !wide.contains(each.getKey()))) {
			return true;
		}
		return isAnyEndClose(wide);
	}

	/** @return whether the sign for close stands somewhere: for some node, or only at an end of <i>9 of 10</i> */
	public boolean isAnyApproximate() {
		return approximate.containsValue(true) || isAnyEndClose(Collections.<Node>emptySet());
	}

	private boolean isAnyEndClose(Set<Node> without) {
		Map<Node, NumberAnswer> now = numbers;
		synchronized (now) { // another thread can add one
			return now.entrySet().stream().filter(each -> !without.contains(each.getKey())).map(each -> each.getValue().getNineOfTen()).anyMatch(ends -> ends != null && !(ends[0].isExact() && ends[1].isExact()));
		}
	}
}
