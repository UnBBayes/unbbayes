package unbbayes.learning.mebn.sample;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.learning.mebn.EngineUse;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.ILiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNode;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * Grounds a whole MTheory for one population: the ground Bayesian network whose forward samples are a sampled world (#1911).
 * <p>
 * UnBBayes does the grounding, so the data's meaning comes from the engine and not from code the learner shares (the TL's choice on #1911).
 * The steps are:
 * <ol>
 * <li>empty the world: every instance and finding the MTheory file ships with is removed, since a stray instance turns the population's
 * relations into unknown references (spike on #1911, finding 2);</li>
 * <li>add the population's entities; an ordered type (such as {@code TimeStep}) is chained in the population's order, since UnBBayes does not
 * order new instances by itself (spike finding 4);</li>
 * <li>add the given relations as findings, so that every context node is decided;</li>
 * <li>query every resident node that the population does not give, for every combination of its argument instances, without pruning and
 * without compiling the network to a junction tree. {@code FullSSBNGenerator} of the SciCast question generator queries only the leaves (that
 * module no longer compiles against MEBN 1.20.20, spike finding 1); that leaves inner variables of unreached entities out of the world.</li>
 * </ol>
 * The MTheory object is changed in place (its instances and findings): load a fresh copy for each world.
 */
public final class Grounder {

	private Grounder() {
	}

	/**
	 * Builds the ground network of {@code mebn} for {@code population}.
	 *
	 * @param mebn       the MTheory; its instances and findings are replaced by the population's
	 * @param population the entities and the relations given as data
	 * @return the ground network, with every node's table filled in and no junction tree
	 * @throws IllegalArgumentException when the population names an unknown type, node or entity
	 * @throws Exception                when UnBBayes cannot build the network
	 */
	public static ProbabilisticNetwork ground(MultiEntityBayesianNetwork mebn, Population population) throws Exception {
		return groundWorld(mebn, population).getNetwork();
	}

	/**
	 * Like {@link #ground}, and also says which variable and which entities each ground node stands for, read from the SSBN's own nodes rather
	 * than parsed from node names (a name such as {@code A__x_y} cannot tell the entity {@code x_y} from the pair {@code x}, {@code y}).
	 *
	 * @param mebn       the MTheory; its instances and findings are replaced by the population's
	 * @param population the entities and the relations given as data
	 * @return the ground network and, per node, its resident node and argument instances
	 * @throws IllegalArgumentException when the population names an unknown type, node or entity
	 * @throws Exception                when UnBBayes cannot build the network
	 */
	public static GroundWorld groundWorld(MultiEntityBayesianNetwork mebn, Population population) throws Exception {
		return groundWorld(mebn, population, null);
	}

	/**
	 * Like {@link #groundWorld(MultiEntityBayesianNetwork, Population)}, but queries only the resident nodes named in {@code only}; the network
	 * then holds them and their ancestors. The first pass of {@link TwoPassSampler} grounds a variable that contexts read, and its ancestors, this
	 * way (#2741).
	 *
	 * @param mebn       the MTheory; its instances and findings are replaced by the population's
	 * @param population the entities and the relations given as data
	 * @param only       the resident nodes to query (those the population gives are still left out); {@code null} for every one
	 * @return the ground network and, per node, its resident node and argument instances
	 * @throws IllegalArgumentException when the population names an unknown type, node or entity
	 * @throws Exception                when UnBBayes cannot build the network
	 */
	public static GroundWorld groundWorld(MultiEntityBayesianNetwork mebn, Population population, Set<String> only) throws Exception {
		emptyWorld(mebn);
		addEntities(mebn, population);
		addRelations(mebn, population);
		MEBNQueryService service = new MEBNQueryService();
		// waits for the engine if an editor's window has it (#2959)
		try (EngineUse engine = EngineUse.begin("MEBN Learning")) {
			// from here on the knowledge base is in the PowerLoom engine: everything that can throw is inside the try, so the
			// finally takes it out again whichever step fails (filling it, building the queries, or the SSBN)
			KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
			try {
				service.fillKnowledgeBase(mebn, kb);
				Set<String> given = new java.util.HashSet<String>();
				for (Population.Relation r : population.getRelations()) {
					given.add(r.getNode());
				}
				if (only != null) {
					for (ResidentNode r : mebn.getDomainResidentNodes()) {
						if (!only.contains(r.getName())) {
							given.add(r.getName()); // not queried in this pass
						}
					}
				}
				List<Query> queries = worldQueries(mebn, kb, given);
				if (queries.isEmpty()) {
					throw new IllegalArgumentException("The population grounds no variable: every variable is given or has an argument type with no entity");
				}
				SSBN ssbn;
				try {
					ssbn = service.generateSSBN(queries, kb, newGenerator());
				} catch (NullPointerException e) {
					// MFragContextNodeAvaliator2 dereferences an undecided context's result: a variable that a context reads is not given
					throw new IllegalArgumentException("UnBBayes could not decide a context node: give every variable that a context reads in the "
							+ "population's relations (" + e.getMessage() + ")", e);
				}
				ProbabilisticNetwork net = (ProbabilisticNetwork) ssbn.getNetwork();
				return new GroundWorld(net, variables(ssbn));
			} finally {
				// this world's knowledge base is done, however the call ended: out of the PowerLoom engine with its modules (#2617)
				unbbayes.learning.mebn.RoundTrip.destroyQuietly(kb);
			}
		}
	}

	/**
	 * Ground node name to the variable it grounds. Laskey's generator keeps its nodes in the SSBN's node list; the simple-node list is read too,
	 * for a generator that fills only that one.
	 */
	private static Map<String, GroundWorld.Variable> variables(SSBN ssbn) {
		Map<String, GroundWorld.Variable> out = new HashMap<String, GroundWorld.Variable>();
		if (ssbn.getSsbnNodeList() != null) {
			for (SSBNNode n : ssbn.getSsbnNodeList()) {
				if (n.getProbNode() != null) {
					out.put(n.getProbNode().getName(), new GroundWorld.Variable(n.getResident().getName(), arguments(n)));
				}
			}
		}
		if (ssbn.getSimpleSsbnNodeList() != null) {
			for (SimpleSSBNNode n : ssbn.getSimpleSsbnNodeList()) {
				if (n.getProbNode() == null || out.containsKey(n.getProbNode().getName())) {
					continue;
				}
				List<String> args = new ArrayList<String>();
				for (ILiteralEntityInstance e : n.getEntityArray()) {
					args.add(e.getInstanceName());
				}
				out.put(n.getProbNode().getName(), new GroundWorld.Variable(n.getResidentNode().getName(), args));
			}
		}
		return out;
	}

	/**
	 * A resident node's arguments in argument-number order: the order of its ground nodes' names and of the population's {@code args}.
	 * {@link ResidentNode#getArgumentList()} is not always in that order (Fraud in Public Procurement v04 lists {@code isMemberOfCommittee}'s
	 * procurement first though the person is argument 1).
	 *
	 * @param resident a resident node
	 * @return its arguments, argument 1 first
	 */
	static List<Argument> orderedArguments(ResidentNode resident) {
		List<Argument> args = new ArrayList<Argument>(resident.getArgumentList());
		Collections.sort(args, (a, b) -> Integer.compare(a.getArgNumber(), b.getArgNumber()));
		return args;
	}

	/**
	 * The argument instances of an SSBN node, in argument-number order. A node reached as a parent carries the ordinary variables of the input
	 * node it was reached through ({@code Speed(obj, tPrev)} for the resident {@code Speed(obj, t)}), so an argument cannot always be matched by
	 * its ordinary variable. The instances are matched by ordinary variable where possible; otherwise every assignment of the node's instances
	 * to the arguments that respects their types is tried, and the one that spells the engine's own node name
	 * ({@code <resident>__<arg1>_<arg2>...}) is taken. The name only checks a candidate, so an entity name with {@code _} in it cannot mislead.
	 *
	 * @param n an SSBN node
	 * @return its argument instances, argument 1 first
	 * @throws IllegalStateException when no assignment, or more than one, spells the node's name
	 */
	static List<String> arguments(SSBNNode n) {
		List<Argument> wanted = orderedArguments(n.getResident());
		List<OVInstance> have = n.getArgumentsAsList();
		String name = n.getProbNode().getName();
		if (have.size() != wanted.size()) {
			throw new IllegalStateException(name + " has " + have.size() + " argument instances for " + wanted.size() + " arguments");
		}
		List<String> byVariable = new ArrayList<String>();
		for (Argument a : wanted) {
			OVInstance ov = SSBNNode.getArgumentByOrdinaryVariable(have, a.getOVariable());
			if (ov == null) {
				byVariable = null;
				break;
			}
			byVariable.add(ov.getEntity().getInstanceName());
		}
		if (byVariable != null && spells(name, n.getResident().getName(), byVariable)) {
			return byVariable;
		}
		List<List<String>> found = new ArrayList<List<String>>();
		permute(wanted, have, new ArrayList<OVInstance>(), n.getResident().getName(), name, found);
		if (found.size() != 1) {
			throw new IllegalStateException(name + ": " + found.size() + " ways to read its arguments " + have + " as " + wanted);
		}
		return found.get(0);
	}

	/** Every type-respecting assignment of {@code have} to {@code wanted} that spells {@code name}, added to {@code found}. */
	private static void permute(List<Argument> wanted, List<OVInstance> have, List<OVInstance> chosen, String resident, String name,
			List<List<String>> found) {
		if (chosen.size() == wanted.size()) {
			List<String> args = new ArrayList<String>();
			for (OVInstance ov : chosen) {
				args.add(ov.getEntity().getInstanceName());
			}
			if (spells(name, resident, args)) {
				found.add(args);
			}
			return;
		}
		String type = wanted.get(chosen.size()).getOVariable().getValueType().getName();
		for (OVInstance ov : have) {
			if (!chosen.contains(ov) && ov.getOv().getValueType().getName().equals(type)) {
				chosen.add(ov);
				permute(wanted, have, chosen, resident, name, found);
				chosen.remove(chosen.size() - 1);
			}
		}
	}

	/** Whether {@code name} is UnBBayes's name for {@code resident} of {@code args}, without case. */
	private static boolean spells(String name, String resident, List<String> args) {
		return name.equalsIgnoreCase(resident + "__" + String.join("_", args));
	}

	/**
	 * The given relations by ground node name, for {@link ForwardSampler}: {@code Location(o1) = r1} gives {@code Location__o1 -> r1}. The
	 * grounding adds a node for each given relation that a context reads, but does not enter its value as evidence (no junction tree is compiled),
	 * so the sampler keeps these values itself. UnBBayes names a ground node {@code <node>__<arg1>_<arg2>...}; names are compared without case.
	 *
	 * @param population the population whose relations are given
	 * @return ground node name to the given state's name
	 */
	public static Map<String, String> givenStates(Population population) {
		Map<String, String> given = new HashMap<String, String>();
		for (Population.Relation r : population.getRelations()) {
			given.put(r.getNode() + "__" + String.join("_", r.getArgs()), r.getValue());
		}
		return given;
	}

	/**
	 * The given relations by the name of the ground node that holds each, matched on the node's variable (resident and argument instances, as
	 * the SSBN gives them, without case) rather than on a name built from the population: the engine can name a node that a finding made and one
	 * that a query made differently. Use this for sampling; {@link #givenStates(Population)} is only the names the population implies.
	 *
	 * @param world      the grounded world
	 * @param population its population
	 * @return ground node name to the given state's name; a relation with no ground node is left out (see {@link #ungrounded})
	 */
	public static Map<String, String> givenStates(GroundWorld world, Population population) {
		Map<String, String> byVariable = new HashMap<String, String>();
		for (Population.Relation r : population.getRelations()) {
			byVariable.put(key(r.getNode(), r.getArgs()), r.getValue());
		}
		Map<String, String> given = new HashMap<String, String>();
		for (unbbayes.prs.Node n : world.getNetwork().getNodes()) {
			GroundWorld.Variable v = world.variable(n.getName());
			String value = v == null ? null : byVariable.get(key(v.getResident(), v.getArgs()));
			if (value != null) {
				given.put(n.getName(), value);
			}
		}
		return given;
	}

	/**
	 * The given relations that no ground node holds, as {@code Node(arg1, arg2)}, sorted. A relation that no context reads is not grounded, which
	 * is harmless; the run record lists them so that a miss for another reason is seen (reviewer, #2608).
	 *
	 * @param world      the grounded world
	 * @param population its population
	 * @return the relations without a node
	 */
	public static List<String> ungrounded(GroundWorld world, Population population) {
		Set<String> grounded = new java.util.HashSet<String>();
		for (unbbayes.prs.Node n : world.getNetwork().getNodes()) {
			GroundWorld.Variable v = world.variable(n.getName());
			if (v != null) {
				grounded.add(key(v.getResident(), v.getArgs()));
			}
		}
		List<String> out = new ArrayList<String>();
		for (Population.Relation r : population.getRelations()) {
			if (!grounded.contains(key(r.getNode(), r.getArgs()))) {
				out.add(r.getNode() + "(" + String.join(", ", r.getArgs()) + ")");
			}
		}
		Collections.sort(out);
		return out;
	}

	/** A variable's key for matching: resident and arguments, upper case, separated by a character no name has. */
	private static String key(String resident, List<String> args) {
		StringBuilder b = new StringBuilder(resident.toUpperCase());
		for (String a : args) {
			b.append('\u0000').append(a.toUpperCase());
		}
		return b.toString();
	}

	/** Removes every finding and every entity instance the MTheory carries. */
	static void emptyWorld(MultiEntityBayesianNetwork mebn) {
		for (ResidentNode r : mebn.getDomainResidentNodes()) {
			r.cleanRandomVariableFindingList();
		}
		for (ObjectEntity e : new ArrayList<ObjectEntity>(mebn.getObjectEntityContainer().getListEntity())) {
			mebn.getObjectEntityContainer().clearAllInstances(e);
		}
	}

	private static void addEntities(MultiEntityBayesianNetwork mebn, Population population) throws Exception {
		for (Map.Entry<String, List<String>> e : population.getEntities().entrySet()) {
			ObjectEntity type = mebn.getObjectEntityContainer().getObjectEntityByName(e.getKey());
			if (type == null) {
				throw new IllegalArgumentException("The MTheory has no entity type " + e.getKey());
			}
			ObjectEntityInstanceOrdereable previous = null;
			for (String name : e.getValue()) {
				ObjectEntityInstance instance = type.addInstance(name);
				mebn.getObjectEntityContainer().addEntityInstance(instance);
				if (instance instanceof ObjectEntityInstanceOrdereable) {
					// chain the ordered type in the population's order: previous <-> instance
					ObjectEntityInstanceOrdereable ordered = (ObjectEntityInstanceOrdereable) instance;
					ordered.setPrev(previous);
					if (previous != null) {
						previous.setProc(ordered);
					}
					previous = ordered;
				}
			}
		}
	}

	private static void addRelations(MultiEntityBayesianNetwork mebn, Population population) {
		for (Population.Relation r : population.getRelations()) {
			ResidentNode node = mebn.getDomainResidentNode(r.getNode());
			if (node == null) {
				throw new IllegalArgumentException("The MTheory has no resident node " + r.getNode());
			}
			List<Argument> arguments = orderedArguments(node);
			if (arguments.size() != r.getArgs().size()) {
				throw new IllegalArgumentException(r + ": " + r.getNode() + " takes " + arguments.size() + " arguments");
			}
			ObjectEntityInstance[] args = new ObjectEntityInstance[r.getArgs().size()];
			for (int i = 0; i < args.length; i++) {
				args[i] = instance(mebn, r.getArgs().get(i));
				// a wrongly typed argument does not fail in UnBBayes: PowerLoom types the entity by the finding, and the contexts then fail
				String expected = arguments.get(i).getOVariable().getValueType().getName();
				if (!args[i].getType().getName().equals(expected)) {
					throw new IllegalArgumentException(r + ": argument " + (i + 1) + " of " + r.getNode() + " is " + expected + ", not "
							+ args[i].getType().getName() + " (arguments go in the resident node's argument order)");
				}
			}
			Entity value;
			if ("true".equals(r.getValue())) {
				value = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
			} else if ("false".equals(r.getValue())) {
				value = mebn.getBooleanStatesEntityContainer().getFalseStateEntity();
			} else if (mebn.getObjectEntityContainer().getEntityInstanceByName(r.getValue()) == null
					&& node.getPossibleValueByName(r.getValue()) != null) {
				// a categorical state, such as a value drawn in the first pass of the two-pass sampler (#2741)
				value = node.getPossibleValueByName(r.getValue()).getState();
			} else {
				value = instance(mebn, r.getValue());
			}
			node.addRandomVariableFinding(new RandomVariableFinding(node, args, value, mebn));
		}
	}

	private static ObjectEntityInstance instance(MultiEntityBayesianNetwork mebn, String name) {
		ObjectEntityInstance found = mebn.getObjectEntityContainer().getEntityInstanceByName(name);
		if (found == null) {
			throw new IllegalArgumentException("The population has no entity " + name);
		}
		return found;
	}

	/**
	 * One query per leaf resident node and per combination of its argument instances: A(x,y) with x = {a,b} and y = {c} gives A(a,c), A(b,c).
	 * A leaf is a resident node with no child, in its own MFrag or through an input node elsewhere. Ported from {@code FullSSBNGenerator}
	 * (module {@code edu.gmu.scicast.mebn.questionGenerator}).
	 *
	 * @param mebn the MTheory
	 * @param kb   the knowledge base filled from it: the instances of each type are read from it, as the SSBN generator reads them
	 * @return the queries, in a stable order (leaves by name, then combinations with the first argument varying fastest)
	 */
	static List<Query> leafQueries(MultiEntityBayesianNetwork mebn, KnowledgeBase kb) {
		return queries(new ArrayList<ResidentNode>(leaves(mebn)), mebn, kb);
	}

	/**
	 * One query per resident node that the population does not give, and per combination of its argument instances. Querying only the leaves
	 * grounds an inner variable just for the entities that some leaf's context reaches ({@code hasAnnualIncome} of one person in four in Fraud in
	 * Public Procurement v04), so the rest of the world would have no value; every variable is therefore queried. A variable whose context fails
	 * for a combination gets its default distribution, as the MTheory says.
	 *
	 * @param mebn  the MTheory
	 * @param kb    the knowledge base filled from it
	 * @param given the names of the resident nodes the population gives (they are data, so they are not queried)
	 * @return the queries, in a stable order (nodes by name, then combinations with argument 1 varying fastest)
	 */
	static List<Query> worldQueries(MultiEntityBayesianNetwork mebn, KnowledgeBase kb, Set<String> given) {
		List<ResidentNode> residents = new ArrayList<ResidentNode>();
		for (ResidentNode r : mebn.getDomainResidentNodes()) {
			if (!given.contains(r.getName())) {
				residents.add(r);
			}
		}
		return queries(residents, mebn, kb);
	}

	/** The queries of {@link #leafQueries} for any list of resident nodes. */
	private static List<Query> queries(List<ResidentNode> residents, MultiEntityBayesianNetwork mebn, KnowledgeBase kb) {
		Map<String, Set<String>> declared = declaredInstances(mebn);
		List<ResidentNode> leaves = new ArrayList<ResidentNode>(residents);
		Collections.sort(leaves, (a, b) -> a.getName().compareTo(b.getName()));
		List<Query> queries = new ArrayList<Query>();
		for (ResidentNode leaf : leaves) {
			Map<Argument, List<OVInstance>> choices = new HashMap<Argument, List<OVInstance>>();
			int combinations = 1;
			for (Argument argument : orderedArguments(leaf)) {
				List<OVInstance> list = new ArrayList<OVInstance>();
				String type = argument.getOVariable().getValueType().getName();
				List<String> found = kb.getEntityByType(type);
				if (found != null) {
					List<String> names = new ArrayList<String>(found);
					Collections.sort(names); // sorted for a stable query order (PowerLoom returns names in upper case)
					Set<String> ofType = declared.get(type);
					for (String name : names) {
						if (ofType == null || !ofType.contains(name.toUpperCase())) {
							// PowerLoom can return entities of other types here (it does for Fraud in Public Procurement v04, whose relations
							// are typed in the knowledge base by their first finding); a query with a wrongly typed argument grounds a
							// variable the population does not have, so only the MTheory's own instances of the type are kept
							continue;
						}
						list.add(OVInstance.getInstance(argument.getOVariable(),
								LiteralEntityInstance.getInstance(name, argument.getOVariable().getValueType())));
					}
				}
				choices.put(argument, list);
				combinations *= list.size();
			}
			// linear index -> one instance per argument; the first argument varies fastest
			for (int index = 0; index < combinations; index++) {
				List<OVInstance> args = new ArrayList<OVInstance>();
				int stride = 1;
				for (Argument argument : orderedArguments(leaf)) {
					List<OVInstance> list = choices.get(argument);
					args.add(list.get((index / stride) % list.size()));
					stride *= list.size();
				}
				queries.add(new Query(leaf, args));
			}
		}
		return queries;
	}

	/** Entity type name (the ordinary variables' value type, such as {@code Person_label}) to the upper-cased names of its instances. */
	private static Map<String, Set<String>> declaredInstances(MultiEntityBayesianNetwork mebn) {
		Map<String, Set<String>> out = new HashMap<String, Set<String>>();
		for (ObjectEntity e : mebn.getObjectEntityContainer().getListEntity()) {
			Set<String> names = new java.util.HashSet<String>();
			for (ObjectEntityInstance i : e.getInstanceList()) {
				names.add(i.getName().toUpperCase());
			}
			out.put(e.getType().getName(), names);
		}
		return out;
	}

	/** Resident nodes without children, in their own MFrag or through any of their input instances. */
	private static Set<ResidentNode> leaves(MultiEntityBayesianNetwork mebn) {
		Set<ResidentNode> leaves = new LinkedHashSet<ResidentNode>();
		for (ResidentNode r : mebn.getDomainResidentNodes()) {
			if (r.getResidentNodeChildList() != null && !r.getResidentNodeChildList().isEmpty()) {
				continue;
			}
			boolean inputChild = false;
			if (r.getInputInstanceFromList() != null) {
				for (InputNode in : r.getInputInstanceFromList()) {
					inputChild |= in.getResidentNodeChildList() != null && !in.getResidentNodeChildList().isEmpty();
				}
			}
			if (!inputChild) {
				leaves.add(r);
			}
		}
		return leaves;
	}

	/** Laskey's generator with every step but pruning, and no junction-tree compile: sampling reads the tables, not the cliques. */
	static LaskeySSBNGenerator newGenerator() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "false");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		// a world is grounded whatever its number of nodes: nothing here could raise the limit (#3281)
		parameters.setParameterValue(LaskeyAlgorithmParameters.NUMBER_NODES_LIMIT, String.valueOf(Long.MAX_VALUE));
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters) {
			@Override
			public boolean isAnsweringNumbers() {
				return false; // a sample would have the steps of a number, not its value
			}

			@Override
			protected void compileAndInitializeSSBN(SSBN ssbn) throws Exception {
				// no junction tree: a whole-world network is large, and forward sampling needs only the tables
			}
		};
		// a world is grounded and sampled whatever its size, as before the MEBN plug-in's cell budgets (#2592): its sampling does not depend on the heap
		unbbayes.learning.mebn.RoundTrip.noEngineBudgets(generator);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		return generator;
	}
}
