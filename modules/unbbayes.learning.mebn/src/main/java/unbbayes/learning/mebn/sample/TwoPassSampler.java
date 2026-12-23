package unbbayes.learning.mebn.sample;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.NodeFormulaTree;

/**
 * Samples a world when a context reads a variable that has parents and is not given (#2741, split from #2567).
 * <p>
 * A context must be decided before UnBBayes can ground the MFrag it belongs to, so the variables that contexts read are normally given as data
 * (the population's relations). StarTrek's {@code ItExists(Starship)} is read by contexts but has drawn parents ({@code ZoneEShips},
 * {@code ZoneFShips}, and {@code ZoneNature} above them). Giving it would sample do(ItExists), not the world, and {@link ForwardSampler} refuses
 * that. This sampler draws it instead, in two passes:
 * <ol>
 * <li>ground only the variables that contexts read and the population does not give ({@link Plan#getDrawnFirst()}), and their ancestors
 * ({@link Plan#getFirstPass()}); sample that network forward;</li>
 * <li>ground the whole MTheory with the first pass's draws of the context-read variables added to the population's relations, so that every
 * context is decided; sample it forward, keeping every first-pass draw.</li>
 * </ol>
 * The result is a draw from the joint distribution, not a conditional one, when (1) no context reads a descendant of a variable drawn first,
 * and (2) every context of an MFrag that holds a first-pass variable reads only relations the population gives: then the first pass grounds
 * exactly the ancestral part of the world's network and samples its marginal, and the second samples the rest given it. {@link #plan} checks
 * both and refuses a model that breaks either, by name (the exactness check of #2567's run record, section 8, which
 * {@code lback.context_check} computes for StarTrek in Python).
 * <p>
 * Both passes draw from one {@link Random}, first pass first, so a seed fixes the world. Each world grounds its own second pass, since the
 * network's shape depends on the first pass's draws (a context reading {@code ItExists} decides which MFrags apply).
 */
public final class TwoPassSampler {

	private TwoPassSampler() {
	}

	/** What the first pass grounds: the context-read variables that are drawn, and those with their ancestors. Immutable. */
	public static final class Plan {
		private final Set<String> drawnFirst;
		private final Set<String> firstPass;

		Plan(Set<String> drawnFirst, Set<String> firstPass) {
			this.drawnFirst = Collections.unmodifiableSet(new TreeSet<String>(drawnFirst));
			this.firstPass = Collections.unmodifiableSet(new TreeSet<String>(firstPass));
		}

		/** @return the resident nodes that contexts read and the population does not give, by name, sorted */
		public Set<String> getDrawnFirst() {
			return drawnFirst;
		}

		/** @return those and every ancestor of them, by name, sorted: the resident nodes the first pass grounds */
		public Set<String> getFirstPass() {
			return firstPass;
		}
	}

	/** One world of the two-pass sampler. */
	public static final class Result {
		private final GroundWorld first;
		private final GroundWorld second;
		private final Map<String, String> world;
		private final Map<String, String> given;

		Result(GroundWorld first, GroundWorld second, Map<String, String> world, Map<String, String> given) {
			this.first = first;
			this.second = second;
			this.world = Collections.unmodifiableMap(world);
			this.given = Collections.unmodifiableMap(given);
		}

		/** @return the first pass's grounded world */
		public GroundWorld getFirst() {
			return first;
		}

		/** @return the second pass's grounded world: the world's network */
		public GroundWorld getSecond() {
			return second;
		}

		/** @return node name of the second pass's network to its state: the sampled world */
		public Map<String, String> getWorld() {
			return world;
		}

		/**
		 * @return the population's given relations by node name of the second pass's network. The first pass's draws are not in it: for the
		 *         tables and the conditionals they are sampled variables like any other
		 */
		public Map<String, String> getGiven() {
			return given;
		}
	}

	/**
	 * The resident nodes that the contexts of an MFrag read, by name, through any inner term. An equality of ordinary variables reads none.
	 *
	 * @param mfrag an MFrag
	 * @return context node name to the resident nodes it reads
	 */
	static Map<String, Set<String>> contextReads(MFrag mfrag) {
		Map<String, Set<String>> out = new HashMap<String, Set<String>>();
		for (ContextNode c : mfrag.getContextNodeList()) {
			Set<String> reads = new TreeSet<String>();
			if (c.getFormulaTree() != null) {
				collect(c.getFormulaTree(), reads);
			}
			out.put(c.getName(), reads);
		}
		return out;
	}

	private static void collect(NodeFormulaTree tree, Set<String> reads) {
		Object v = tree.getNodeVariable();
		if (v instanceof ResidentNodePointer && ((ResidentNodePointer) v).getResidentNode() != null) {
			reads.add(((ResidentNodePointer) v).getResidentNode().getName());
		}
		for (NodeFormulaTree child : tree.getChildren()) {
			collect(child, reads);
		}
	}

	/**
	 * The parents of each resident node, in its own MFrag and through input nodes, by name.
	 *
	 * @param mebn the MTheory
	 * @return resident name to its parents' names
	 */
	static Map<String, Set<String>> parents(MultiEntityBayesianNetwork mebn) {
		Map<String, Set<String>> out = new HashMap<String, Set<String>>();
		for (ResidentNode r : mebn.getDomainResidentNodes()) {
			Set<String> ps = new TreeSet<String>();
			for (ResidentNode p : r.getResidentNodeFatherList()) {
				ps.add(p.getName());
			}
			for (InputNode i : r.getParentInputNodesList()) {
				ResidentNodePointer pointer = i.getResidentNodePointer();
				if (pointer != null && pointer.getResidentNode() != null) {
					ps.add(pointer.getResidentNode().getName());
				}
			}
			out.put(r.getName(), ps);
		}
		return out;
	}

	/**
	 * Decides whether a world of {@code mebn} for {@code population} needs two passes, and checks that two passes are exact.
	 *
	 * @param mebn       the MTheory
	 * @param population the population; its relations are the given variables
	 * @return the plan, or {@code null} when every variable that a context reads is given (one pass, {@link ForwardSampler} alone)
	 * @throws IllegalArgumentException when a context reads a descendant of a variable drawn first, or when an MFrag of a first-pass variable has
	 *                                  a context that reads a variable the population does not give: two passes would not be exact
	 */
	public static Plan plan(MultiEntityBayesianNetwork mebn, Population population) {
		Set<String> given = new HashSet<String>();
		for (Population.Relation r : population.getRelations()) {
			given.add(r.getNode());
		}
		Map<String, Map<String, Set<String>>> contexts = new HashMap<String, Map<String, Set<String>>>(); // MFrag -> context -> reads
		Map<String, String> home = new HashMap<String, String>(); // resident -> its MFrag
		for (MFrag f : mebn.getDomainMFragList()) {
			contexts.put(f.getName(), contextReads(f));
			for (ResidentNode r : f.getResidentNodeList()) {
				home.put(r.getName(), f.getName());
			}
		}
		return plan(parents(mebn), contexts, home, given);
	}

	/**
	 * {@link #plan(MultiEntityBayesianNetwork, Population)} on the MTheory's graph, so that the checks can be tested on any shape.
	 *
	 * @param parents  resident name to its parents' names
	 * @param contexts MFrag name to context name to the resident nodes it reads
	 * @param home     resident name to the name of its MFrag
	 * @param given    the residents the population gives
	 * @return the plan, or {@code null} when no context reads a variable that is drawn
	 * @throws IllegalArgumentException as {@link #plan(MultiEntityBayesianNetwork, Population)} says
	 */
	static Plan plan(Map<String, Set<String>> parents, Map<String, Map<String, Set<String>>> contexts, Map<String, String> home, Set<String> given) {
		Set<String> drawnFirst = new TreeSet<String>();
		for (Map<String, Set<String>> byContext : contexts.values()) {
			for (Set<String> reads : byContext.values()) {
				for (String r : reads) {
					if (!given.contains(r)) {
						drawnFirst.add(r);
					}
				}
			}
		}
		if (drawnFirst.isEmpty()) {
			return null;
		}
		Map<String, Set<String>> children = new HashMap<String, Set<String>>();
		for (Map.Entry<String, Set<String>> e : parents.entrySet()) {
			for (String p : e.getValue()) {
				if (!children.containsKey(p)) {
					children.put(p, new TreeSet<String>());
				}
				children.get(p).add(e.getKey());
			}
		}
		// (1) no context reads a descendant of a variable drawn first: the first pass could not draw it
		for (String d : drawnFirst) {
			Set<String> below = closure(d, children);
			for (String mfrag : new TreeSet<String>(contexts.keySet())) {
				for (Map.Entry<String, Set<String>> c : new java.util.TreeMap<String, Set<String>>(contexts.get(mfrag)).entrySet()) {
					for (String r : c.getValue()) {
						if (below.contains(r)) {
							throw new IllegalArgumentException("Context " + c.getKey() + " of " + mfrag + " reads " + r + ", a descendant of " + d
									+ ", which a context also reads and the population does not give. The two-pass sampler draws " + d
									+ " before the rest, so it cannot give " + r + " to that context: sampling this model exactly needs more "
									+ "than two passes, and it is refused (#2741)");
						}
					}
				}
			}
		}
		Set<String> firstPass = new TreeSet<String>();
		for (String d : drawnFirst) {
			firstPass.add(d);
			firstPass.addAll(closure(d, parents));
		}
		// (2) the first pass's MFrags read only given relations in their contexts, so the first pass decides them all
		for (String r : firstPass) {
			String mfrag = home.get(r);
			Map<String, Set<String>> byContext = mfrag == null ? null : contexts.get(mfrag);
			if (byContext == null) {
				continue;
			}
			for (Map.Entry<String, Set<String>> c : new java.util.TreeMap<String, Set<String>>(byContext).entrySet()) {
				for (String read : c.getValue()) {
					if (!given.contains(read)) {
						throw new IllegalArgumentException(r + " is grounded in the first pass (it is " + (drawnFirst.contains(r) ? "" : "an ancestor of ")
								+ "a variable that a context reads), but context " + c.getKey() + " of its MFrag " + mfrag + " reads " + read
								+ ", which the population does not give: the first pass could not decide it, so two passes would not be exact, "
								+ "and the model is refused (#2741)");
					}
				}
			}
		}
		return new Plan(drawnFirst, firstPass);
	}

	/** Every node reachable from {@code start} by {@code step}, without {@code start} unless it lies on a cycle. */
	private static Set<String> closure(String start, Map<String, Set<String>> step) {
		Set<String> seen = new TreeSet<String>();
		List<String> todo = new ArrayList<String>();
		todo.add(start);
		while (!todo.isEmpty()) {
			Set<String> next = step.get(todo.remove(todo.size() - 1));
			if (next == null) {
				continue;
			}
			for (String x : next) {
				if (seen.add(x)) {
					todo.add(x);
				}
			}
		}
		return seen;
	}

	/**
	 * Samples one world in two passes.
	 *
	 * @param load       loads a fresh copy of the MTheory (each pass changes its instances and findings)
	 * @param population the population
	 * @param plan       the plan from {@link #plan}
	 * @param rng        the source of randomness, used by the first pass, then by the second
	 * @return both grounded worlds, the world (second pass's node names) and the population's given relations by those names
	 * @throws IllegalArgumentException as {@link Grounder} and {@link ForwardSampler} say
	 * @throws Exception                when UnBBayes cannot build a network or the MTheory cannot be loaded
	 */
	public static Result sample(Callable<MultiEntityBayesianNetwork> load, Population population, Plan plan, Random rng) throws Exception {
		GroundWorld first = firstPass(load, population, plan);
		Map<String, String> drawn = ForwardSampler.sample(first.getNetwork(), Grounder.givenStates(first, population), rng);
		Second second = secondPass(load, population, plan, first, drawn);
		Map<String, String> world = ForwardSampler.sample(second.world.getNetwork(), second.kept, rng);
		return new Result(first, second.world, world, Grounder.givenStates(second.world, population));
	}

	/**
	 * The first pass's grounded world: the first-pass variables and the given relations their contexts read.
	 *
	 * @param load       loads a fresh copy of the MTheory
	 * @param population the population
	 * @param plan       the plan
	 * @return the first pass's network, not yet sampled
	 * @throws Exception when UnBBayes cannot build it
	 */
	static GroundWorld firstPass(Callable<MultiEntityBayesianNetwork> load, Population population, Plan plan) throws Exception {
		return Grounder.groundWorld(load.call(), population, plan.getFirstPass());
	}

	/** The second pass before sampling: its grounded world, and every node that keeps a state (given relations and first-pass draws). */
	static final class Second {
		final GroundWorld world;
		final Map<String, String> kept;

		Second(GroundWorld world, Map<String, String> kept) {
			this.world = world;
			this.kept = kept;
		}
	}

	/**
	 * Grounds the whole MTheory given the first pass's draws.
	 *
	 * @param load       loads a fresh copy of the MTheory
	 * @param population the population
	 * @param plan       the plan
	 * @param first      the first pass's grounded world
	 * @param drawn      a world of the first pass's network (node name to state)
	 * @return the second pass's world and the states its nodes keep
	 * @throws Exception when UnBBayes cannot build it
	 */
	static Second secondPass(Callable<MultiEntityBayesianNetwork> load, Population population, Plan plan, GroundWorld first,
			Map<String, String> drawn) throws Exception {
		Names names = new Names(population);
		List<Population.Relation> relations = new ArrayList<Population.Relation>(population.getRelations());
		for (Node n : first.getNetwork().getNodes()) {
			GroundWorld.Variable v = first.variable(n.getName());
			if (v == null || !plan.getDrawnFirst().contains(v.getResident())) {
				continue;
			}
			List<String> args = names.canonical(v.getArgs());
			relations.add(new Population.Relation(v.getResident(), args, drawn.get(n.getName()))); // decides the contexts that read it
		}
		Population withDraws = new Population(population.getEntities(), relations);
		GroundWorld second = Grounder.groundWorld(load.call(), withDraws);
		return new Second(second, kept(second, population, plan, first, drawn));
	}

	/**
	 * The states the second pass's nodes keep: the population's given relations, and every first-pass draw (the context-read variables, given
	 * as relations in the second pass, and their ancestors). The second pass's network depends on the draws of the context-read variables only,
	 * so one grounding serves every first-pass draw that agrees on them: this gives the kept states of any such draw (#2786).
	 *
	 * @param second     a second pass's grounded world
	 * @param population the population
	 * @param plan       the plan
	 * @param first      the first pass's grounded world
	 * @param drawn      a world of the first pass's network, agreeing with the one {@code second} was grounded for on the context-read variables
	 * @return node name of {@code second} to the state it keeps
	 */
	static Map<String, String> kept(GroundWorld second, Population population, Plan plan, GroundWorld first, Map<String, String> drawn) {
		Names names = new Names(population);
		Map<String, String> firstByVariable = new HashMap<String, String>();
		for (Node n : first.getNetwork().getNodes()) {
			GroundWorld.Variable v = first.variable(n.getName());
			if (v != null && plan.getFirstPass().contains(v.getResident())) {
				firstByVariable.put(key(v.getResident(), names.canonical(v.getArgs())), drawn.get(n.getName()));
			}
		}
		Map<String, String> kept = Grounder.givenStates(second, population);
		for (Node n : second.getNetwork().getNodes()) {
			GroundWorld.Variable v = second.variable(n.getName());
			String state = v == null ? null : firstByVariable.get(key(v.getResident(), names.canonical(v.getArgs())));
			if (state != null) {
				kept.put(n.getName(), state); // a first-pass draw keeps its state
			}
		}
		return kept;
	}

	private static String key(String resident, List<String> args) {
		return resident + "\u0000" + String.join("\u0000", args);
	}

	/** Entity names as the population spells them: PowerLoom upper-cases some names. */
	private static final class Names {
		private final Map<String, String> canonical = new HashMap<String, String>();

		Names(Population population) {
			for (List<String> list : population.getEntities().values()) {
				for (String name : list) {
					canonical.put(name.toUpperCase(), name);
				}
			}
		}

		List<String> canonical(List<String> args) {
			List<String> out = new ArrayList<String>();
			for (String a : args) {
				String c = canonical.get(a.toUpperCase());
				out.add(c == null ? a : c);
			}
			return out;
		}
	}
}
