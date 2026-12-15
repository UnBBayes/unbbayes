package unbbayes.learning.mebn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * Queries an exported MTheory in this JVM (PowerLoom knowledge base, Laskey SSBN generator, no window) and warns about
 * what UnBBayes would otherwise do silently (#1756).
 */
public final class RoundTrip {

	/** The marginals of the queried node and the warnings. */
	public static final class Result {
		public final double[] marginals;
		public final List<String> warnings;

		Result(double[] marginals, List<String> warnings) {
			this.marginals = marginals;
			this.warnings = warnings;
		}
	}

	private RoundTrip() {
	}

	/**
	 * Runs a query for {@code resident(arguments...)}; the findings are the ones already in the MTheory.
	 *
	 * @param exporter the exporter that wrote the MTheory (for the gates it wrote as context nodes)
	 */
	public static Result query(MultiEntityBayesianNetwork mebn, TheoryExporter exporter, String resident,
			String... arguments) throws Exception {
		List<String> warnings = unobservedGates(mebn, exporter);
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		MEBNQueryService service = new MEBNQueryService();
		Query query = service.createQuery(mebn, resident, arguments);
		SSBN ssbn = service.executeQuery(mebn, PowerLoomKB.getNewInstanceKB(), generator,
				Collections.singletonList(query));
		Network net = ssbn.getNetwork();
		StringBuilder name = new StringBuilder(resident).append("_");
		for (int i = 0; i < arguments.length; i++) {
			name.append(i == 0 ? "_" : "_").append(arguments[i]);
		}
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(name.toString());
		if (node == null) {
			throw new IllegalStateException("The SSBN has no node " + name);
		}
		double[] marginals = new double[node.getStatesSize()];
		for (int i = 0; i < marginals.length; i++) {
			marginals[i] = node.getMarginalAt(i);
		}
		return new Result(marginals, warnings);
	}

	/**
	 * For every family whose gate was written as a context node: each entity of the subclass's type for which the
	 * subclass has no finding. For such an entity UnBBayes cannot prove the context and silently uses the gate-false row.
	 */
	static List<String> unobservedGates(MultiEntityBayesianNetwork mebn, TheoryExporter exporter) {
		List<String> warnings = new ArrayList<String>();
		for (Map.Entry<String, String> e : exporter.getGateAs().entrySet()) {
			if (!TheoryExporter.GATE_AS_CONTEXT_NODE.equals(e.getValue())) {
				continue;
			}
			String sub = exporter.getGateSubclass().get(e.getKey());
			ResidentNode node = mebn.getDomainResidentNode(sub);
			for (ObjectEntityInstance instance : mebn.getObjectEntityContainer().getListEntityInstances()) {
				if (!instance.getInstanceOf().getType().equals(node.getOrdinaryVariableList().get(0).getValueType())) {
					continue;
				}
				boolean seen = false;
				for (RandomVariableFinding f : node.getRandomVariableFindingList()) {
					for (ObjectEntityInstance a : f.getArguments()) {
						seen |= a.getName().equals(instance.getName());
					}
				}
				if (!seen) {
					warnings.add(sub + "(" + instance.getName() + ") is not observed: " + e.getKey() + "(" + instance.getName()
							+ ") silently uses the gate-false row (gate_as: context_node)");
				}
			}
		}
		return warnings;
	}
}
