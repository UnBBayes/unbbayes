package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.util.Debug;
import java.util.function.BooleanSupplier;

/**
 * Runs MEBN queries without a GUI (issue #346): fills a knowledge base from an MTheory and its
 * findings, then generates the situation-specific Bayesian network (SSBN) for a list of queries.
 * <p>
 * {@link unbbayes.controller.mebn.MEBNController#executeQuery(List)} uses this class and only adds
 * the status bar, the wait cursor and the display of the SSBN. {@link unbbayes.TextModeRunner} uses
 * {@link #generateSSBN(List, KnowledgeBase, ISSBNGenerator)}.
 * <p>
 * This class does not depend on Swing or AWT.
 */
public class MEBNQueryService {

	private boolean polymorphismEnabled = false;

	private boolean useSimpleSoftEvidenceInKB = false;

	public MEBNQueryService() {
	}

	/**
	 * Clears the knowledge base, then loads the generative MTheory (entities and random variables),
	 * the entity instances and the findings of the given MTheory into it.
	 * Soft evidence is only inserted when {@link #isUseSimpleSoftEvidenceInKB()} is true.
	 *
	 * @return the same knowledge base, for chaining
	 */
	public KnowledgeBase fillKnowledgeBase(MultiEntityBayesianNetwork mebn, KnowledgeBase knowledgeBase) {
		if (mebn == null || knowledgeBase == null) {
			throw new IllegalArgumentException("The MTheory and the knowledge base must not be null");
		}
		// must remove unwanted findings entered previously
		knowledgeBase.clearKnowledgeBase();
		knowledgeBase.createGenerativeKnowledgeBase(mebn);

		for (ObjectEntityInstance instance : mebn.getObjectEntityContainer().getListEntityInstances()) {
			knowledgeBase.insertEntityInstance(instance);
		}
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (IResidentNode residentNode : mfrag.getResidentNodeList()) {
				for (RandomVariableFinding finding : residentNode.getRandomVariableFindingList()) {
					if (isUseSimpleSoftEvidenceInKB() || !(finding.getState() instanceof SoftEvidenceEntity)) {
						knowledgeBase.insertRandomVariableFinding(finding);
					}
				}
			}
		}
		return knowledgeBase;
	}

	/**
	 * Generates the SSBN for the queries with the given generator and knowledge base.
	 * When {@link #isPolymorphismEnabled()} is true and the generator is a
	 * {@link LaskeySSBNGenerator}, its builder structure is replaced by
	 * {@link AliasNodeBuilderStructure} for this call and restored afterwards.
	 *
	 * @return the SSBN returned by the generator (may be null if the generator returns null)
	 * @throws Exception whatever the generator throws
	 */
	public SSBN generateSSBN(List<Query> queries, KnowledgeBase knowledgeBase, ISSBNGenerator generator)
			throws Exception {
		return generateSSBN(queries, knowledgeBase, generator, null);
	}

	/**
	 * Like {@link #generateSSBN(List, KnowledgeBase, ISSBNGenerator)}, for a query that can be stopped (#2960).
	 *
	 * @param cancelled says whether to stop; null for never. An algorithm that can't be cancelled
	 *                  ({@link CancellableSSBNGenerator#isCancellable()}) never looks at it and runs to its end.
	 * @throws unbbayes.prs.mebn.ssbn.exception.QueryCancelledException if it stopped
	 */
	public SSBN generateSSBN(List<Query> queries, KnowledgeBase knowledgeBase, ISSBNGenerator generator,
			BooleanSupplier cancelled) throws Exception {
		if (generator == null) {
			throw new IllegalArgumentException("No SSBN generator was given");
		}
		// asked before the builder for polymorphism goes in: that one checks the signal like the default one it extends
		boolean stoppable = cancelled != null && generator instanceof CancellableSSBNGenerator
				&& ((CancellableSSBNGenerator) generator).isCancellable();
		IBuilderStructure backup = null;
		try {
			if (isPolymorphismEnabled() && (generator instanceof LaskeySSBNGenerator)) {
				backup = ((LaskeySSBNGenerator) generator).getBuilderStructure();
				((LaskeySSBNGenerator) generator).setBuilderStructure(AliasNodeBuilderStructure.newInstance());
				Debug.println(getClass(), "Enabled simple polymorphism in builder structure.");
			}
			return stoppable ? ((CancellableSSBNGenerator) generator).generateSSBN(queries, knowledgeBase, cancelled)
					: generator.generateSSBN(queries, knowledgeBase);
		} finally {
			if (backup != null) {
				((LaskeySSBNGenerator) generator).setBuilderStructure(backup);
			}
		}
	}

	/**
	 * {@link #fillKnowledgeBase(MultiEntityBayesianNetwork, KnowledgeBase)}, then
	 * {@link #generateSSBN(List, KnowledgeBase, ISSBNGenerator)}.
	 */
	public SSBN executeQuery(MultiEntityBayesianNetwork mebn, KnowledgeBase knowledgeBase,
			ISSBNGenerator generator, List<Query> queries) throws Exception {
		fillKnowledgeBase(mebn, knowledgeBase);
		return generateSSBN(queries, knowledgeBase, generator);
	}

	/**
	 * Builds a query for a resident node of the MTheory, with one entity instance name per
	 * argument, in argument order.
	 *
	 * @throws IllegalArgumentException if the node is not a domain resident node of the MTheory
	 *                                  or the number of arguments does not match
	 */
	public Query createQuery(MultiEntityBayesianNetwork mebn, String residentNodeName, String... argumentValues) {
		ResidentNode residentNode = mebn.getDomainResidentNode(residentNodeName);
		if (residentNode == null) {
			throw new IllegalArgumentException("No resident node named " + residentNodeName);
		}
		String[] values = (argumentValues == null) ? new String[0] : argumentValues;
		List<Argument> arguments = residentNode.getArgumentList();
		if (arguments.size() != values.length) {
			throw new IllegalArgumentException(residentNodeName + " has " + arguments.size()
					+ " arguments, but " + values.length + " values were given");
		}
		List<OVInstance> ovInstances = new ArrayList<OVInstance>(values.length);
		for (int i = 1; i <= values.length; i++) {
			for (Argument argument : arguments) {
				if (argument.getArgNumber() == i) {
					OrdinaryVariable ov = argument.getOVariable();
					ovInstances.add(OVInstance.getInstance(ov,
							LiteralEntityInstance.getInstance(values[i - 1], ov.getValueType())));
					break;
				}
			}
		}
		return new Query(residentNode, ovInstances);
	}

	/** @return whether {@link AliasNodeBuilderStructure} is used while generating the SSBN */
	public boolean isPolymorphismEnabled() {
		return polymorphismEnabled;
	}

	public void setPolymorphismEnabled(boolean polymorphismEnabled) {
		this.polymorphismEnabled = polymorphismEnabled;
	}

	/** @return whether soft evidence is inserted into the knowledge base as if it were hard evidence */
	public boolean isUseSimpleSoftEvidenceInKB() {
		return useSimpleSoftEvidenceInKB;
	}

	public void setUseSimpleSoftEvidenceInKB(boolean useSimpleSoftEvidenceInKB) {
		this.useSimpleSoftEvidenceInKB = useSimpleSoftEvidenceInKB;
	}
}
