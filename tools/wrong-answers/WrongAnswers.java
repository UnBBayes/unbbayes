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
 * Usage: {@code WrongAnswers [--methods a,b] [--situations STATE,NOT] [--networks 300] [--first-seed 1] [--samples 50000]}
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

	/** The result of one method in one situation. */
	private static final class Result {
		int right;
		int wrong;
		/** Networks with a message where there is an answer. */
		int refused;
		/** Networks where the message was right. */
		int rightlyRefused;
		int failed;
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
		private final StringBuilder steps = new StringBuilder();
		private RandomCase now;
		private RandomCase.Evidence[] evidence;
		/** The squared distance of one number of the last answer; NaN if no number has enough samples. */
		private double square = Double.NaN;

		private Walk(Method method, Random random, Result result, long samples) {
			this.method = method;
			this.random = random;
			this.result = result;
			this.samples = samples;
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
				RandomCase.Answer right = method.expected(now).answer(evidence);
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
			RandomCase.Answer right = method.expected(now).answer(evidence);
			// rare findings need more samples: this many are worth 5,000 without weights
			long needed = right.probabilities == null ? wanted : (long) Math.min(2e7, Math.max(wanted, 5000 * right.samplesForOne));
			compare(right, method.calculate(needed));
		}

		/** Compares what is shown already, right after compiling or <i>Clear evidence</i>. */
		private void look() throws Exception {
			Method.Shown shown = method.shown();
			if (shown != null) {
				steps.append(" | look");
				compare(method.expected(now).answer(evidence), shown);
			}
		}

		private void compare(RandomCase.Answer right, Method.Shown shown) throws Wrong {
			if (right.probabilities == null) {
				throw new Wrong("numbers for findings that can't all be true: " + Arrays.deepToString(shown.probabilities));
			}
			square = Double.NaN;
			result.isOfRuns = shown.standardErrors != null;
			List<Double> squares = new ArrayList<>();
			for (int i = 0; i < now.states.length; i++) {
				boolean isKnown = evidence[i] != null && Arrays.stream(evidence[i].numbers).filter(n -> n > 0).count() == 1;
				for (int s = 0; s < now.states[i]; s++) {
					double expected = right.probabilities[i][s];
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
						throw new Wrong(String.format("N%d state %d shows %.6f, right is %.6f (limit %.6f)", i, s, shown.probabilities[i][s], expected, limit));
					}
				}
			}
			if (!squares.isEmpty()) {
				square = squares.get(random.nextInt(squares.size()));
			}
		}

		/** @return false if this network doesn't have the situation, so that another one is needed */
		private boolean go(Situation situation) throws Exception {
			open(RandomCase.random(random));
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
				RandomCase next = situation == Situation.TABLE ? now.withAnotherTable(random) : now.withAnotherArc(random);
				steps.append(" | ").append(situation.text).append(", compiled again: \n").append(next);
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
				double forOne = method.expected(now).answer(evidence).samplesForOne;
				long end = (long) (5000 * forOne) + random.nextInt(20000);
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
			check();
			return true;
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
				if (expected.answer(all).total > 0) {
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

		private void count(Method.Refused e) {
			String message = String.valueOf(e.getMessage()).replaceAll("\\s+", " ");
			result.messages.merge(message.substring(0, Math.min(110, message.length())), 1, Integer::sum);
		}
	}

	private static Result search(Method method, Situation situation, int networks, long firstSeed, long samples) {
		Result ret = new Result();
		int done = 0;
		for (long seed = firstSeed; done < networks && seed < firstSeed + 100L * networks; seed++) {
			Random random = new Random((seed * 31 + situation.ordinal()) * 0x9E3779B97F4A7C15L);
			Walk walk = new Walk(method, random, ret, samples);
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
			} catch (Method.Refused e) {
				ret.refused++;
				walk.count(e);
			} catch (Exception | StackOverflowError | AssertionError e) {
				ret.failed++;
				problem = "FAILED " + e;
				if (ret.failed == 1) {
					e.printStackTrace();
				}
			}
			done++;
			if (problem != null && ret.examples.size() < EXAMPLES) {
				ret.examples.add("  seed " + seed + ": " + problem + "\n  steps:" + walk.steps + "\n" + walk.now);
			}
		}
		return ret;
	}

	public static void main(String[] args) throws Exception {
		Map<String, String> options = new TreeMap<>();
		for (int i = 0; i + 1 < args.length; i += 2) {
			options.put(args[i], args[i + 1]);
		}
		int networks = Integer.parseInt(options.getOrDefault("--networks", "300"));
		long firstSeed = Long.parseLong(options.getOrDefault("--first-seed", "1"));
		long samples = Long.parseLong(options.getOrDefault("--samples", "50000"));
		SamplerMethods.gibbsSamples = (int) (samples * 2 / 5);
		List<String> only = options.containsKey("--methods") ? Arrays.asList(options.get("--methods").split(",")) : null;
		List<String> situations = options.containsKey("--situations") ? Arrays.asList(options.get("--situations").split(",")) : null;
		PrintStream out = System.out;
		out.println("first seed " + firstSeed + ", " + networks + " networks for each situation, " + samples + " samples or more");
		boolean isAnyWrong = false;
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
				Result result = search(method, situation, networks, firstSeed, samples);
				double average = result.squares / result.squared;
				double[] range = result.isOfRuns ? AVERAGE_OF_RUNS : AVERAGE;
				boolean isOff = result.squared >= 200 && (average < range[0] || average > range[1]);
				isAnyWrong |= isOff || result.wrong + result.failed > 0;
				out.printf("%-28s %s right %d, wrong %d, failed %d, message instead of an answer %d, rightly refused %d; largest %.3g%s; %.1f s%n", situation.text,
						isOff || result.wrong + result.failed > 0 ? "LOOK " : "ok   ", result.right, result.wrong, result.failed, result.refused, result.rightlyRefused,
						result.largest, result.squared == 0 ? "" : String.format(" errors, average square %.3f of %d%s", average, result.squared, isOff ? " OUTSIDE" : ""),
						(System.currentTimeMillis() - start) / 1000.);
				result.messages.forEach((message, count) -> out.println("  " + count + " x " + message));
				result.examples.forEach(out::println);
			}
		}
		System.exit(isAnyWrong ? 1 : 0);
	}
}
