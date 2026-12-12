package unbbayes.docs;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tuffy.mln.Clause;
import tuffy.mln.Literal;
import tuffy.mln.MarkovLogicNetwork;
import tuffy.mln.Predicate;
import tuffy.mln.Term;
import tuffy.util.UIMan;

/**
 * Exact answers for a small Markov logic network, by enumerating every possible world (issue #511): the check of
 * Tuffy's answers on the MLN tutorial's smoke example, independent of Tuffy's sampling and of any database.
 * <p>
 * The program is read with Tuffy's parser (the formulas, their weights, the closed-world predicates); the evidence
 * is read here (one ground atom per line, {@code !} for false). The people are the constants of the evidence. Each
 * ground atom of a closed-world predicate that the evidence doesn't make true is false; the other atoms without
 * evidence are free. A world's weight is {@code exp(sum of the weights of the ground clauses it satisfies)}; the
 * probability of an atom is the weight of the worlds where it holds over the weight of all worlds. Only unary and
 * binary predicates, and only constants in the evidence: enough for {@code samples/smoke}, which has 10 free atoms
 * (Smokes of the four people in question, Cancer of all six), so 1,024 worlds.
 */
final class SmokeWorlds {

	private static final Pattern ATOM = Pattern.compile("(!?)\\s*(\\w+)\\(([^)]*)\\)");

	private final List<String> people = new ArrayList<String>();
	private final Map<String, Boolean> evidence = new HashMap<String, Boolean>();
	private final double[] probability;
	private final boolean[] mostLikely;
	private final List<String> free = new ArrayList<String>();

	/**
	 * @param program the {@code .mln} file
	 * @param evidenceFile the {@code .db} evidence file
	 * @throws IOException if a file can't be read
	 */
	SmokeWorlds(File program, File evidenceFile) throws IOException {
		UIMan.setSilent(true);
		MarkovLogicNetwork mln = new MarkovLogicNetwork();
		mln.loadProgramsButNotNormalizeClauses(new String[] { program.getPath() });
		Set<String> constants = new LinkedHashSet<String>();
		for (String line : Files.readAllLines(evidenceFile.toPath(), StandardCharsets.UTF_8)) {
			Matcher m = ATOM.matcher(line.trim());
			if (m.matches()) {
				List<String> args = new ArrayList<String>();
				for (String a : m.group(3).split(",")) {
					args.add(a.trim());
					constants.add(a.trim());
				}
				evidence.put(atom(m.group(2), args), m.group(1).isEmpty());
			}
		}
		people.addAll(constants);
		// the free atoms: every ground atom of an open-world predicate without evidence
		for (Predicate p : mln.getAllPred()) {
			for (List<String> args : groundings(p.arity())) {
				String a = atom(p.getName(), args);
				if (!evidence.containsKey(a) && !p.isClosedWorld()) {
					free.add(a);
				}
			}
		}
		List<Clause> clauses = mln.getAllUnnormalizedClauses();
		double total = 0;
		double[] holds = new double[free.size()];
		double best = Double.NEGATIVE_INFINITY;
		boolean[] bestWorld = null;
		Map<String, Boolean> world = new HashMap<String, Boolean>();
		for (long w = 0; w < (1L << free.size()); w++) {
			for (int i = 0; i < free.size(); i++) {
				world.put(free.get(i), ((w >> i) & 1) == 1);
			}
			double logWeight = 0;
			for (Clause clause : clauses) {
				logWeight += clause.getWeight() * satisfiedGroundings(clause, world, mln);
			}
			double weight = Math.exp(logWeight);
			total += weight;
			for (int i = 0; i < free.size(); i++) {
				if (world.get(free.get(i))) {
					holds[i] += weight;
				}
			}
			if (logWeight > best + 1e-12) {
				best = logWeight;
				bestWorld = new boolean[free.size()];
				for (int i = 0; i < free.size(); i++) {
					bestWorld[i] = world.get(free.get(i));
				}
			}
		}
		probability = new double[free.size()];
		for (int i = 0; i < free.size(); i++) {
			probability[i] = holds[i] / total;
		}
		mostLikely = bestWorld;
	}

	/** @return the people (constants), in the order the evidence names them first */
	List<String> people() {
		return people;
	}

	/** @return true if the evidence says whether this person smokes */
	boolean isEvidence(String person) {
		return evidence.containsKey(smokes(person));
	}

	/** @return the exact probability that this person smokes */
	double probabilityOfSmoking(String person) {
		if (isEvidence(person)) {
			return evidence.get(smokes(person)) ? 1 : 0;
		}
		return probability[free.indexOf(smokes(person))];
	}

	/**
	 * @return whether this person smokes in the most likely world (the first found if several tie; in the smoke
	 *         example, ties are only between Cancer values of people who don't smoke)
	 */
	boolean mostLikely(String person) {
		if (isEvidence(person)) {
			return evidence.get(smokes(person));
		}
		return mostLikely[free.indexOf(smokes(person))];
	}

	private static String smokes(String person) {
		List<String> args = new ArrayList<String>();
		args.add(person);
		return atom("Smokes", args);
	}

	private static String atom(String predicate, List<String> args) {
		return predicate + "(" + String.join(",", args) + ")";
	}

	/** @return every list of {@code arity} people */
	private List<List<String>> groundings(int arity) {
		List<List<String>> result = new ArrayList<List<String>>();
		result.add(new ArrayList<String>());
		for (int i = 0; i < arity; i++) {
			List<List<String>> next = new ArrayList<List<String>>();
			for (List<String> prefix : result) {
				for (String c : people) {
					List<String> longer = new ArrayList<String>(prefix);
					longer.add(c);
					next.add(longer);
				}
			}
			result = next;
		}
		return result;
	}

	/** @return how many groundings of the clause (its variables replaced by people) the world satisfies */
	private int satisfiedGroundings(Clause clause, Map<String, Boolean> world, MarkovLogicNetwork mln) {
		List<String> variables = new ArrayList<String>();
		for (Literal literal : clause.getRegLiterals()) {
			for (Term term : literal.getTerms()) {
				if (!variables.contains(term.toString())) {
					variables.add(term.toString());
				}
			}
		}
		int satisfied = 0;
		for (List<String> values : groundings(variables.size())) {
			for (Literal literal : clause.getRegLiterals()) {
				List<String> args = new ArrayList<String>();
				for (Term term : literal.getTerms()) {
					args.add(values.get(variables.indexOf(term.toString())));
				}
				String a = atom(literal.getPred().getName(), args);
				Boolean value = evidence.containsKey(a) ? evidence.get(a) : world.get(a);
				if (value == null) {
					value = Boolean.FALSE; // a closed-world atom the evidence doesn't make true
				}
				if (value.booleanValue() == literal.getSense()) {
					satisfied++;
					break;
				}
			}
		}
		return satisfied;
	}
}
