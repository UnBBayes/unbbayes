package unbbayes.prs.mebn.ssbn;

import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.extension.IDecisionGraphNode;
import unbbayes.prs.mebn.extension.IDecisionSSBNGenerator;
import unbbayes.util.ResourceController;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;
import unbbayes.prs.mebn.compiler.lpd.LpdChecker;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.prs.mebn.compiler.lpd.LpdTableWarning;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.util.Debug;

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
	 * @throws IllegalArgumentException if a finding is a number and the knowledge base can't store one (#2595); it isn't cleared then
	 */
	public KnowledgeBase fillKnowledgeBase(MultiEntityBayesianNetwork mebn, KnowledgeBase knowledgeBase) {
		if (mebn == null || knowledgeBase == null) {
			throw new IllegalArgumentException("The MTheory and the knowledge base must not be null");
		}
		NumberFindings.check(mebn, knowledgeBase);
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
		if (!(generator instanceof LaskeySSBNGenerator && ((LaskeySSBNGenerator) generator).isAnsweringNumbers())) {
			NumberNotAnsweredException.check(queries); // here too, for the generators of plug-ins that are older than numbers (#2595)
		}
		checkDecisions(queries, generator);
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
			SSBN ssbn = stoppable ? ((CancellableSSBNGenerator) generator).generateSSBN(queries, knowledgeBase, cancelled)
					: generator.generateSSBN(queries, knowledgeBase);
			if (ssbn != null) {
				warnAboutTables(ssbn, queries);
			}
			return ssbn;
		} finally {
			if (backup != null) {
				((LaskeySSBNGenerator) generator).setBuilderStructure(backup);
			}
		}
	}

	/**
	 * @throws MEBNException if a question is about a decision or a utility and the algorithm doesn't say that it can answer it
	 *         ({@link IDecisionSSBNGenerator}) (#2218); the message is for the user and names the one to choose
	 */
	private static void checkDecisions(List<Query> queries, ISSBNGenerator generator) throws MEBNException {
		if (generator instanceof IDecisionSSBNGenerator) {
			return;
		}
		for (Query query : queries) {
			if (query.getResidentNode() instanceof IDecisionGraphNode) {
				throw new MEBNException(MessageFormat.format(ResourceController.newInstance()
						.getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName()).getString("DecisionNotAnswered"),
						query.getResidentNode().getName()));
			}
		}
	}

	/**
	 * To call after {@link #generateSSBN(List, KnowledgeBase, ISSBNGenerator)}, with the same knowledge base: checks that all the findings of
	 * the model can be true together, also those that don't bear on the queries (#4652). Sets {@link SSBN#isFindingsImpossible()}, or adds a
	 * warning when that can't be checked. Does nothing for another algorithm than the Default Algorithm.
	 *
	 * @param cancelled says whether to stop; null for never
	 * @throws unbbayes.prs.mebn.ssbn.exception.QueryCancelledException if it stopped
	 */
	public void checkFindingsTogether(SSBN answer, KnowledgeBase knowledgeBase, ISSBNGenerator generator, BooleanSupplier cancelled)
			throws unbbayes.prs.mebn.ssbn.exception.QueryCancelledException {
		FindingsTogether.check(answer, this, knowledgeBase, generator, cancelled);
	}

	/**
	 * Adds a warning for each table of the answer that names a variable its MFrag doesn't have. Such a table compiles, but the evidence
	 * it should read counts for nothing. Earlier versions left files like that behind when a variable was renamed (#3472).
	 */
	private static void warnAboutTables(SSBN ssbn, List<Query> queries) {
		Set<ResidentNode> tables = Collections.newSetFromMap(new IdentityHashMap<ResidentNode, Boolean>());
		List<SSBNWarning> warnings = new ArrayList<SSBNWarning>();
		for (ResidentNode node : nodesOf(ssbn, queries)) {
			// another plug-in's compiler may have another language; LPD 2 has its own warnings, which come with the tables
			if (node != null && Lpd2Parser.isLpd2(node.getTableFunction())) {
				continue;
			}
			if (node == null || !tables.add(node) || node.getCompiler() != null && node.getCompiler().getClass() != Compiler.class) {
				continue;
			}
			List<Object> arguments = new ArrayList<Object>();
			arguments.add(node);
			try {
				for (LpdDiagnostic warning : LpdChecker.warnings(node.getTableFunction(), node)) {
					if (warning.getCode() == LpdDiagnostic.Code.UNKNOWN_VARIABLE) {
						arguments.add(warning);
					}
				}
			} catch (RuntimeException e) {
				Debug.println(MEBNQueryService.class, "The table of " + node + " could not be checked", e); // the answer is there
			}
			if (arguments.size() > 1) {
				warnings.add(new SSBNWarning(SSBNWarning.UNKNOWN_VARIABLE_IN_TABLE, null, null, arguments.toArray()));
			}
		}
		List<LpdTableWarning> aboutTables = new ArrayList<LpdTableWarning>();
		if (ssbn.getSsbnNodeList() != null) {
			for (SSBNNode node : ssbn.getSsbnNodeList()) {
				aboutTables.addAll(node.getTableWarnings());
			}
		}
		if (!aboutTables.isEmpty()) {
			warnings.add(new SSBNWarning(SSBNWarning.TABLE_WARNINGS, null, null, LpdTableWarning.texts(aboutTables).toArray()));
		}
		if (!warnings.isEmpty()) {
			if (ssbn.getWarningList() == null) {
				ssbn.setWarningList(new ArrayList<SSBNWarning>());
			}
			ssbn.getWarningList().addAll(warnings);
		}
	}

	/** @return the nodes whose tables the answer comes from; all of the model if the algorithm doesn't say */
	private static List<ResidentNode> nodesOf(SSBN ssbn, List<Query> queries) {
		List<ResidentNode> nodes = new ArrayList<ResidentNode>();
		if (ssbn.getSimpleSsbnNodeList() != null) {
			for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
				nodes.add(node.getResidentNode());
			}
		}
		if (ssbn.getSsbnNodeList() != null) {
			for (SSBNNode node : ssbn.getSsbnNodeList()) {
				nodes.add(node.getResident());
			}
		}
		if (nodes.isEmpty() && queries != null && !queries.isEmpty()) {
			for (MFrag mfrag : queries.get(0).getResidentNode().getMFrag().getMultiEntityBayesianNetwork().getDomainMFragList()) {
				nodes.addAll(mfrag.getResidentNodeList());
			}
		}
		return nodes;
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
