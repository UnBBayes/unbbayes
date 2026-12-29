import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Compares a way to calculate in UnBBayes with the sum over all combinations, on small random networks (#4275). See README.md.
 * <p>
 * Usage: {@code WrongAnswers [--methods a,b] [--situations STATE,NOT] [--networks 300] [--first-seed 1] [--samples 50000] [--nodes 12]}
 */
public final class WrongAnswers {

	/** An exact method may be this far away: its tables are floats. */
	private static final double EXACT = 1e-4;
	/** Standard errors that no number may be away. As rare as 5 for a normal error: 6 in 10 million. */
	private static final double LARGEST = 5;
	/** The same with the error of {@link SamplerMethods#RUNS} runs. */
	private static final double LARGEST_OF_RUNS = 7.35;
	/** The average of 300 squared distances leaves these once in 5,000 times, if the method is right. */
	private static final double[] AVERAGE = { 0.72, 1.34 };
	private static final double[] AVERAGE_OF_RUNS = { 0.79, 1.57 };
	private static final int EXAMPLES = 3;
	/** More nodes take too long to add up. */
	private static final int MOST_NODES = 12;
	/** A method may say of so many networks that its numbers aren't reliable. */
	private static final double MOST_UNSURE = 0.1;

	/** The result of one method in one situation. */
	private static final class Result {
		int right;
		int wrong;
		/** Networks with a message where there is an answer. */
		int refused;
		/** Networks where the method gave numbers and said itself that they aren't reliable. */
		int unsure;
		/** Networks that were asked for, but not found. */
		int missing;
		/** Networks where the message was right. */
		int rightlyRefused;
		int failed;
		/** Numbers that were compared, so that a method where nothing is compared can't look right. */
		long numbers;
		/** Numbers that UnBBayes doesn't show here. */
		long leftOut;
		double largest;
		double squares;
		int squared;
		boolean isOfRuns;
		final Map<String, Integer> messages = new TreeMap<>();
		final List<String> examples = new ArrayList<>();
	}

	/** A number that is too far away. */
	private static final class Wrong extends Exception {
		private static final long serialVersionUID = 1L;

		Wrong(String text) {
			super(text);
		}
	}

	/** One network on its way through one situation. */
	private static final class Walk {
		private final Method method;
		private final Random random;
		private final Result result;
		private final long samples;
		private final int nodes;
		private final StringBuilder steps = new StringBuilder();
		private RandomCase now;
		private RandomCase.Evidence[] evidence;
		/** The squared distance of one number of the last answer; NaN if no number has enough samples. */
		private double square = Double.NaN;

		private Walk(Method method, Random random, Result result, long samples, int nodes) {
			this.method = method;
			this.random = random;
			this.result = result;
			this.samples = samples;
			this.nodes = nodes;
		}

		private void open(RandomCase of) throws Exception {
			now = of;
			evidence = new RandomCase.Evidence[of.states.length];
			method.open(of, random);
			look();
		}

		/** Enters something that is possible together with the rest. @return the node; -1 if nothing fits */
		private int find(Method.Kind kind) throws Exception {
			if (kind == null) {
				return -1; // the method has no findings
			}
			for (int attempt = 0; attempt < 200; attempt++) {
				int node = random.nextInt(now.states.length);
				if (evidence[node] != null) {
					continue;
				}
				RandomCase.Evidence each = evidence(kind, node, random.nextInt(now.states[node]));
				evidence[node] = each;
				if (!method.allows(now, evidence)) {
					evidence[node] = null;
					continue;
				}
				RandomCase.Answer right = method.right(now, evidence);
				if (right.total > 0 && right.probabilities != null && right.samplesForOne < method.rarest()) {
					enter(node, kind, each);
					return node;
				}
				evidence[node] = null;
			}
			return -1;
		}

		private RandomCase.Evidence evidence(Method.Kind kind, int node, int state) {
			double[] numbers = new double[now.states[node]];
			double sum = 0;
			for (int s = 0; s < numbers.length; s++) {
				numbers[s] = kind == Method.Kind.STATE ? s == state ? 1 : 0 : kind == Method.Kind.NOT ? s == state ? 0 : 1 : (float) (0.05 + 0.95 * random.nextDouble());
				sum += numbers[s];
			}
			if (kind == Method.Kind.UNCERTAIN && random.nextInt(4) == 0) {
				numbers[state] = 0;
			}
			for (int s = 0; kind == Method.Kind.NEW_PROBABILITIES && s < numbers.length; s++) {
				numbers[s] = numbers[s] / sum;
			}
			return new RandomCase.Evidence(numbers, kind == Method.Kind.NEW_PROBABILITIES);
		}

		private void enter(int node, Method.Kind kind, RandomCase.Evidence each) throws Exception {
			evidence[node] = each;
			float[] numbers = new float[each.numbers.length];
			int state = 0;
			for (int s = 0; s < numbers.length; s++) {
				numbers[s] = (float) each.numbers[s];
				state = kind == Method.Kind.STATE && numbers[s] == 1 || kind == Method.Kind.NOT && numbers[s] == 0 ? s : state;
			}
			steps.append(" | N").append(node).append(' ').append(kind).append(' ').append(Arrays.toString(numbers));
			method.enter(node, kind, state, numbers);
		}

		/** A state or "not this state": beside new probabilities, the window takes every number for each state as new probabilities. */
		private Method.Kind stateOrNot() {
			return method.takes(Method.Kind.NOT) && random.nextInt(3) == 0 ? Method.Kind.NOT : Method.Kind.STATE;
		}

		private Method.Kind anyKind() {
			List<Method.Kind> kinds = new ArrayList<>();
			for (Method.Kind each : Method.Kind.values()) {
				if (method.takes(each) && each != Method.Kind.NEW_PROBABILITIES) {
					kinds.add(each);
				}
			}
			return kinds.isEmpty() ? null : kinds.get(random.nextInt(kinds.size()));
		}

		private void clear() throws Exception {
			steps.append(" | clear");
			Arrays.fill(evidence, null);
			method.clear();
			look();
		}

		/** Calculates and compares every number. */
		private void check() throws Exception {
			check(samples);
		}

		private void check(long wanted) throws Exception {
			steps.append(" | =");
			RandomCase.Answer right = method.right(now, evidence);
			// rare findings need more samples: this many are worth 5,000 without weights
			long needed = right.probabilities == null ? wanted : (long) Math.min(2e7, Math.max(wanted, 5000 * right.samplesForOne));
			compare(right, method.calculate(needed));
		}

		/** Compares what is shown already, right after compiling or <i>Clear evidence</i>. */
		private void look() throws Exception {
			RandomCase.Answer right = method.right(now, evidence); // first, as in check(): it can say what may be missing
			Method.Shown shown = method.shown();
			if (shown != null) {
				steps.append(" | look");
				compare(right, shown);
			}
		}

		private void compare(RandomCase.Answer right, Method.Shown shown) throws Wrong {
			if (right.probabilities == null) {
				throw new Wrong("numbers for findings that can't all be true: " + Arrays.deepToString(shown.probabilities));
			}
			square = Double.NaN;
			result.isOfRuns = shown.standardErrors != null;
			List<Double> squares = new ArrayList<>();
			for (int i = 0; i < right.probabilities.length; i++) {
				boolean isKnown = i < evidence.length && evidence[i] != null && Arrays.stream(evidence[i].numbers).filter(n -> n > 0).count() == 1;
				for (int s = 0; s < right.probabilities[i].length; s++) {
					double expected = right.probabilities[i][s];
					if (expected == Method.NOT_JUDGED || shown.probabilities[i][s] == Method.NOT_JUDGED) {
						continue;
					}
					if (shown.probabilities[i][s] == Method.LEFT_OUT) {
						result.leftOut++;
						continue;
					}
					result.numbers++;
					double distance = shown.probabilities[i][s] - expected;
					double error = 0;
					double limit = EXACT;
					if (shown.standardErrors != null) {
						error = shown.standardErrors[i][s];
						limit = LARGEST_OF_RUNS * error + EXACT;
						if (error > 1e-5) {
							squares.add(distance * distance / (error * error));
						}
					} else if (shown.samples > 0) {
						error = Math.sqrt(right.variance[i][s] / shown.samples);
						limit = isKnown ? EXACT : LARGEST * error + 10 * right.largestWeight / shown.samples + EXACT / 10;
						if (!isKnown && shown.samples * Math.min(expected, 1 - expected) / right.largestWeight >= 25) {
							squares.add(distance * distance / (error * error));
						}
					}
					if (error > 0) {
						result.largest = Math.max(result.largest, Math.abs(distance) / Math.max(error, 1e-5));
					} else {
						result.largest = Math.max(result.largest, Math.abs(distance));
					}
					if (!(Math.abs(distance) <= limit)) { // also true for NaN
						throw new Wrong(String.format("line %d number %d shows %.6f, right is %.6f (limit %.6f)", i, s, shown.probabilities[i][s], expected, limit));
					}
				}
			}
			if (!squares.isEmpty()) {
				square = squares.get(random.nextInt(squares.size()));
			}
		}

		/** @return false if this network doesn't have the situation, so that another one is needed */
		private boolean go(Situation situation) throws Exception {
			open(method.suited(RandomCase.random(random, nodes), random));
			switch (situation) {
			case NOTHING:
				check();
				return true;
			case STATE:
				return findAndCheck(Method.Kind.STATE);
			case NOT:
				return findAndCheck(Method.Kind.NOT);
			case UNCERTAIN:
				return findAndCheck(Method.Kind.UNCERTAIN);
			case NEW_PROBABILITIES:
				if (random.nextBoolean() && find(stateOrNot()) < 0 || find(Method.Kind.NEW_PROBABILITIES) < 0) {
					return false;
				}
				check();
				if (random.nextBoolean() && find(random.nextBoolean() ? Method.Kind.NEW_PROBABILITIES : stateOrNot()) >= 0) {
					check();
				}
				return true;
			case SEVERAL:
				for (int i = 2 + random.nextInt(2); i > 0; i--) {
					if (find(anyKind()) < 0) {
						return false;
					}
					check();
				}
				return true;
			case TAKEN_BACK: {
				int first = find(anyKind());
				check();
				if (find(anyKind()) < 0) {
					return false;
				}
				check();
				steps.append(" | N").append(first).append(" back");
				evidence[first] = null;
				method.takeBack(first);
				check();
				return true;
			}
			case CLEARED:
				find(anyKind());
				if (find(anyKind()) < 0) {
					return false;
				}
				check();
				clear();
				check();
				find(anyKind());
				check();
				return true;
			case CONTRADICTION:
				return contradict();
			case TABLE:
			case ARC: {
				find(anyKind());
				check();
				clear();
				String before = now + method.describe();
				RandomCase next = method.another(situation, now, random);
				if (next == null) {
					return false;
				}
				steps.append(" | ").append(situation.text).append(", compiled again; before it was\n").append(before).append("  and then");
				now = next;
				method.change(next);
				look();
				if (random.nextBoolean()) {
					clear(); // directly after compiling
				}
				check();
				find(anyKind());
				check();
				clear();
				check();
				return true;
			}
			case EARLY: {
				if (random.nextBoolean()) {
					find(anyKind());
				}
				long end = method.earlyEnd(method.right(now, evidence).samplesForOne, random);
				steps.append(" | ends after ").append(end);
				method.stopAfter(end);
				check(10 * end);
				return true;
			}
			case SAVED:
				steps.append(" | saved and opened");
				method.saveAndOpen();
				look();
				check();
				find(anyKind());
				check();
				return true;
			default:
				throw new AssertionError(situation);
			}
		}

		private boolean findAndCheck(Method.Kind kind) throws Exception {
			if (find(kind) < 0) {
				return false;
			}
			long before = result.numbers + result.leftOut;
			check();
			return result.numbers + result.leftOut > before; // a network where nothing can be judged doesn't count as right
		}

		/** States that no combination allows: there has to be a message. After one is taken back, there has to be an answer again. */
		private boolean contradict() throws Exception {
			for (int attempt = 0; attempt < 300; attempt++) {
				RandomCase.Evidence[] all = new RandomCase.Evidence[now.states.length];
				Method.Kind[] kinds = new Method.Kind[all.length];
				int last = -1;
				List<Integer> order = new ArrayList<>();
				for (int count = 2 + random.nextInt(3); count > 0; count--) {
					int node = random.nextInt(all.length);
					if (all[node] == null) {
						kinds[node] = stateOrNot();
						all[node] = evidence(kinds[node], node, random.nextInt(now.states[node]));
						order.add(node);
						last = node;
					}
				}
				RandomCase expected = method.expected(now);
				if (!method.allows(now, all) || expected.answer(all).total > 0) {
					continue;
				}
				RandomCase.Evidence[] less = all.clone();
				less[last] = null;
				RandomCase.Answer before = expected.answer(less);
				if (before.total == 0 || before.samplesForOne > method.rarest()) {
					continue;
				}
				for (int node : order) {
					enter(node, kinds[node], all[node]);
				}
				try {
					check();
				} catch (Method.Refused e) {
					result.rightlyRefused++;
					count(e);
					steps.append(" refused | N").append(last).append(" back");
					evidence[last] = null;
					method.takeBack(last);
					check();
					return true;
				}
				throw new AssertionError("check() found nothing to refuse");
			}
			return false;
		}

		private void count(Exception e) {
			String message = String.valueOf(e.getMessage()).replaceAll("\\s+", " ");
			result.messages.merge(message.substring(0, Math.min(110, message.length())), 1, Integer::sum);
		}
	}

	private static Result search(Method method, Situation situation, int networks, long firstSeed, long samples, int nodes) {
		Result ret = new Result();
		int done = 0;
		for (long seed = firstSeed; done < networks && seed < firstSeed + 100L * networks; seed++) {
			Random random = new Random((seed * 31 + situation.ordinal()) * 0x9E3779B97F4A7C15L);
			Walk walk = new Walk(method, random, ret, samples, nodes);
			String problem = null;
			try {
				if (!walk.go(situation)) {
					continue;
				}
				ret.right++;
				if (!Double.isNaN(walk.square)) {
					ret.squares += walk.square;
					ret.squared++;
				}
			} catch (Wrong e) {
				ret.wrong++;
				problem = "WRONG " + e.getMessage();
			} catch (Method.Unsure e) {
				ret.unsure++;
				walk.count(e);
			} catch (Method.Refused e) {
				ret.refused++;
				walk.count(e);
				problem = "REFUSED " + e.getMessage();
			} catch (Exception | StackOverflowError | AssertionError e) {
				ret.failed++;
				problem = "FAILED " + e;
				if (ret.failed == 1) {
					e.printStackTrace();
				}
			}
			done++;
			if (problem != null && ret.examples.size() < EXAMPLES) {
				ret.examples.add("  seed " + seed + ": " + problem + "\n  steps:" + walk.steps + "\n" + walk.now + method.describe());
			}
		}
		ret.missing = networks - done;
		return ret;
	}

	private static final List<String> OPTIONS = List.of("--methods", "--situations", "--networks", "--first-seed", "--samples", "--nodes");

	/** @throws IllegalArgumentException for anything unknown: a typing mistake must not look like a round without faults */
	private static Map<String, String> options(String[] args) {
		Map<String, String> ret = new TreeMap<>();
		for (int i = 0; i < args.length; i += 2) {
			if (!OPTIONS.contains(args[i])) {
				throw new IllegalArgumentException("unknown option " + args[i] + "; there are " + OPTIONS + ", and --jars, which has to come first");
			}
			if (i + 1 == args.length) {
				throw new IllegalArgumentException(args[i] + " needs a value");
			}
			ret.put(args[i], args[i + 1]);
		}
		return ret;
	}

	/** @return the names in this option; null if it isn't there */
	private static List<String> names(String option, String value, List<String> known) {
		if (value == null) {
			return null;
		}
		List<String> ret = Arrays.asList(value.split(","));
		for (String each : ret) {
			if (!known.contains(each)) {
				throw new IllegalArgumentException(option + ": unknown " + each + "; there are " + known);
			}
		}
		return ret;
	}

	public static void main(String[] args) throws Exception {
		try {
			run(options(args));
		} catch (IllegalArgumentException e) {
			System.err.println(e.getMessage());
			System.exit(2);
		}
	}

	private static void run(Map<String, String> options) {
		int networks = Integer.parseInt(options.getOrDefault("--networks", "300"));
		long firstSeed = Long.parseLong(options.getOrDefault("--first-seed", "1"));
		long samples = Long.parseLong(options.getOrDefault("--samples", "50000"));
		if (networks < 1 || samples < 1000) {
			throw new IllegalArgumentException("at least 1 network and 1000 samples");
		}
		int nodes = Integer.parseInt(options.getOrDefault("--nodes", "0"));
		if (options.containsKey("--nodes") && (nodes < 5 || nodes > MOST_NODES)) {
			throw new IllegalArgumentException("--nodes from 5 to " + MOST_NODES);
		}
		SamplerMethods.gibbsSamples = (int) (samples * 2 / 5);
		List<String> only = names("--methods", options.get("--methods"), Methods.all().stream().map(Method::name).toList());
		List<String> situations = names("--situations", options.get("--situations"), Arrays.stream(Situation.values()).map(Enum::name).toList());
		PrintStream out = System.out;
		System.setOut(new PrintStream(java.io.OutputStream.nullOutputStream())); // some methods print their time
		out.println("first seed " + firstSeed + ", " + networks + " networks for each situation, " + samples + " samples or more" + (nodes == 0 ? "" : ", " + (nodes - 2) + " to " + nodes + " nodes"));
		boolean isAnyWrong = false;
		int rounds = 0;
		for (Method method : Methods.all()) {
			if (only != null && !only.contains(method.name())) {
				continue;
			}
			out.println("\n## " + method.name());
			for (Situation situation : Situation.values()) {
				if (situations != null && !situations.contains(situation.name())) {
					continue;
				}
				if (!method.has(situation)) {
					out.printf("%-28s doesn't exist here%n", situation.text);
					continue;
				}
				long start = System.currentTimeMillis();
				Result result = search(method, situation, networks, firstSeed, samples, nodes);
				double average = result.squares / result.squared;
				double[] range = result.isOfRuns ? AVERAGE_OF_RUNS : AVERAGE;
				boolean isOff = result.squared >= 200 && (average < range[0] || average > range[1]);
				boolean isToLookAt = isOff || result.wrong + result.failed + result.refused + result.missing > 0 || result.numbers == 0 || result.unsure > networks * MOST_UNSURE;
				isAnyWrong |= isToLookAt;
				rounds++;
				out.printf("%-28s %s right %d, wrong %d, failed %d, message instead of an answer %d, rightly refused %d, says itself it isn't sure %d%s; %d numbers%s; largest %.3g%s; %.1f s%n",
						situation.text, isToLookAt ? "LOOK " : "ok   ", result.right, result.wrong, result.failed, result.refused, result.rightlyRefused, result.unsure,
						result.missing == 0 ? "" : ", NOT FOUND " + result.missing,
						result.numbers, result.leftOut == 0 ? "" : " and " + result.leftOut + " not shown",
						result.largest, result.squared == 0 ? "" : String.format(" errors, average square %.3f of %d%s", average, result.squared, isOff ? " OUTSIDE" : ""),
						(System.currentTimeMillis() - start) / 1000.);
				result.messages.forEach((message, count) -> out.println("  " + count + " x " + message));
				result.examples.forEach(out::println);
			}
		}
		if (rounds == 0) {
			throw new IllegalArgumentException("nothing was tested: none of these methods has one of these situations");
		}
		System.exit(isAnyWrong ? 1 : 0);
	}
}
