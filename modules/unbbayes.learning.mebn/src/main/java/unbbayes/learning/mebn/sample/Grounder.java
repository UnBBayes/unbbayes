package unbbayes.learning.mebn.sample;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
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
 * <li>query every leaf resident node for every combination of its argument instances, the way {@code FullSSBNGenerator} of the SciCast
 * question generator does (that module no longer compiles against MEBN 1.20.20, spike finding 1), without pruning and without compiling the
 * network to a junction tree.</li>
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
		emptyWorld(mebn);
		addEntities(mebn, population);
		addRelations(mebn, population);
		MEBNQueryService service = new MEBNQueryService();
		KnowledgeBase kb = service.fillKnowledgeBase(mebn, PowerLoomKB.getNewInstanceKB());
		List<Query> queries = leafQueries(mebn, kb);
		if (queries.isEmpty()) {
			throw new IllegalArgumentException("The population grounds no leaf node: every leaf has an argument type with no entity");
		}
		SSBN ssbn = service.generateSSBN(queries, kb, newGenerator());
		return (ProbabilisticNetwork) ssbn.getNetwork();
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
			if (node.getArgumentList().size() != r.getArgs().size()) {
				throw new IllegalArgumentException(r + ": " + r.getNode() + " takes " + node.getArgumentList().size() + " arguments");
			}
			ObjectEntityInstance[] args = new ObjectEntityInstance[r.getArgs().size()];
			for (int i = 0; i < args.length; i++) {
				args[i] = instance(mebn, r.getArgs().get(i));
			}
			Entity value;
			if ("true".equals(r.getValue())) {
				value = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
			} else if ("false".equals(r.getValue())) {
				value = mebn.getBooleanStatesEntityContainer().getFalseStateEntity();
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
		List<ResidentNode> leaves = new ArrayList<ResidentNode>(leaves(mebn));
		Collections.sort(leaves, (a, b) -> a.getName().compareTo(b.getName()));
		List<Query> queries = new ArrayList<Query>();
		for (ResidentNode leaf : leaves) {
			Map<Argument, List<OVInstance>> choices = new HashMap<Argument, List<OVInstance>>();
			int combinations = 1;
			for (Argument argument : leaf.getArgumentList()) {
				List<OVInstance> list = new ArrayList<OVInstance>();
				List<String> found = kb.getEntityByType(argument.getOVariable().getValueType().getName());
				if (found != null) {
					List<String> names = new ArrayList<String>(found);
					Collections.sort(names); // sorted for a stable query order (PowerLoom returns names in upper case)
					for (String name : names) {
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
				for (Argument argument : leaf.getArgumentList()) {
					List<OVInstance> list = choices.get(argument);
					args.add(list.get((index / stride) % list.size()));
					stride *= list.size();
				}
				queries.add(new Query(leaf, args));
			}
		}
		return queries;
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
	private static LaskeySSBNGenerator newGenerator() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "false");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters) {
			@Override
			protected void compileAndInitializeSSBN(SSBN ssbn) throws Exception {
				// no junction tree: a whole-world network is large, and forward sampling needs only the tables
			}
		};
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		return generator;
	}
}
