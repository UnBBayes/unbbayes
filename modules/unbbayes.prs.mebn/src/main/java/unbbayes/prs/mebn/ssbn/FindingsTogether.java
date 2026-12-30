package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.util.dseparation.impl.MSeparationUtility;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.exception.ImpossibleNumbersException;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.pruner.IPruner;
import unbbayes.prs.mebn.ssbn.pruner.impl.PruneStructureImpl;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.util.Debug;

/**
 * Whether all the findings of a model can be true together (#4652). The network of a question has only the findings that bear on it, so
 * findings elsewhere that can't all be true would go unseen, and the question would get numbers. Unless nothing was pruned from the answer's
 * network and every finding is in it, this builds one more network, that keeps every finding and its ancestors, and looks at the probability
 * of its findings. The answer's own network, and so its numbers, stay as they are.
 * <p>
 * That network has all the findings, so it can be far larger than the question's, and nobody asked for it: it has a limit of its own, the
 * caller's but never more than {@value #MAX_CELLS} cells, for one table and for the whole junction tree, whose size is worked out before
 * any table is filled. Without it, many findings and a small question could take minutes or run out of memory. Above it, the question is
 * answered with a {@link SSBNWarning#FINDINGS_NOT_CHECKED} warning.
 */
final class FindingsTogether {

	/** The most cells the check may use: about 400 MB of tables. StarTrek's situation 4, with 39 findings, needs 24 million. */
	private static final long MAX_CELLS = 100000000L;

	private FindingsTogether() {
	}

	/**
	 * Sets {@link SSBN#isFindingsImpossible()} on the answer, or adds a {@link SSBNWarning#FINDINGS_NOT_CHECKED} warning when the findings
	 * can't be checked together, as when their network is too large: a question isn't refused for that.
	 * <p>
	 * With a plug-in's generator (MEDG, MSSBN, Gibbs sampling, Noisy-MAX) the findings aren't checked, and the answer gets that warning:
	 * it may read the parents or fill the tables in its own way, so what a plain generator builds says nothing about its model. On MEDG's
	 * fisher example it calls possible findings impossible.
	 *
	 * @throws QueryCancelledException if the user stopped the question
	 */
	static void check(SSBN answer, MEBNQueryService service, KnowledgeBase knowledgeBase, ISSBNGenerator generator,
			BooleanSupplier cancelled) throws QueryCancelledException {
		if (answer == null || answer.getProbabilisticNetwork() == null || answer.getQueryList() == null
				|| answer.getQueryList().isEmpty()) {
			return;
		}
		MultiEntityBayesianNetwork mebn = answer.getQueryList().get(0).getResidentNode().getMFrag().getMultiEntityBayesianNetwork();
		List<RandomVariableFinding> findings = findings(mebn);
		LaskeySSBNGenerator laskey = generator instanceof LaskeySSBNGenerator ? (LaskeySSBNGenerator) generator : null;
		boolean pruning = laskey == null
				|| Boolean.valueOf(laskey.getParameters().getParameterValue(LaskeyAlgorithmParameters.DO_PRUNE));
		if (findings.isEmpty() || !pruning && containsAll(answer.getProbabilisticNetwork(), findings)) {
			// nothing was cut from the answer's network, so it says whether they can be true
			return;
		}
		if (laskey == null || !laskey.isAnsweringNumbers()) {
			warnNotChecked(answer);
			return;
		}
		LaskeySSBNGenerator own = checkGenerator(laskey);
		Set<SSBN> before = new HashSet<SSBN>(mebn.getGeneratedSSBNs());
		ProbabilisticNetwork net = null;
		try {
			// One of the question's own nodes, asked anew: the generator reads every finding by itself. More questions would add nothing
			// about the findings, and MEDG's utility tables, that don't add up to 1, would stop a plain generator
			Query asked = answer.getQueryList().get(0);
			List<Query> queries = new ArrayList<Query>();
			queries.add(new Query(asked.getResidentNode(), new ArrayList<OVInstance>(asked.getArguments())));
			SSBN all = service.generateSSBN(queries, knowledgeBase, own, cancelled);
			net = all.getProbabilisticNetwork();
			if (all.getNumbers() != null && all.getNumbers().hasObservedNumber()) {
				return; // the core has checked the findings then
			}
			for (Node node : net.getNodes()) {
				if (node instanceof ProbabilisticNode) {
					if (LogPosterior.of(net, (ProbabilisticNode) node).logWeight == Double.NEGATIVE_INFINITY) {
						answer.setFindingsImpossible(true);
					}
					return;
				}
			}
		} catch (QueryCancelledException e) {
			throw e;
		} catch (Exception e) {
			for (Throwable t = e; t != null; t = t.getCause()) {
				if (t instanceof ImpossibleEvidenceException && !((ImpossibleEvidenceException) t).isTooImprobable()
						|| t instanceof ImpossibleNumbersException) {
					answer.setFindingsImpossible(true);
					return;
				}
			}
			notChecked(answer, e);
		} catch (OutOfMemoryError e) {
			notChecked(answer, e);
		} finally {
			mebn.getGeneratedSSBNs().retainAll(before);
			if (net != null) {
				dropTables(net);
			}
		}
	}

	/**
	 * A plain generator with the caller's limits. The caller's own one is not run a second time: a plug-in's may do more than build a
	 * network, such as open a window (MEDG).
	 */
	private static LaskeySSBNGenerator checkGenerator(LaskeySSBNGenerator callers) {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.NUMBER_NODES_LIMIT,
				callers.getParameters().getParameterValue(LaskeyAlgorithmParameters.NUMBER_NODES_LIMIT));
		LaskeySSBNGenerator own = new LaskeySSBNGenerator(parameters) {
			@Override
			protected void checkTables(SSBN ssbn, CountingChains chains) throws SSBNTableTooLargeException {
				super.checkTables(ssbn, chains);
				SSBNTableBudget.checkJunctionTreeToBe(ssbn, chains, getMaxJunctionTreeCells());
			}

			@Override
			protected boolean isAbleToUseCountingChains() {
				return isUsingOwnTableStep(); // only the check above differs from the generator itself, so numbers are answered too
			}
		};
		own.setPruneStructure(PruneStructureImpl.newInstance(Collections.<IPruner> singletonList(FindingsTogether::keepFindings)));
		own.setMaxTableCells(limit(callers.getMaxTableCells()));
		own.setMaxJunctionTreeCells(limit(callers.getMaxJunctionTreeCells()));
		own.setCountingChains(callers.getCountingChains());
		own.setLogEnabled(false);
		return own;
	}

	/** @return the caller's limit, but never more than {@link #MAX_CELLS}; 0 or less is no limit */
	private static long limit(long callers) {
		return callers > 0 ? Math.min(callers, MAX_CELLS) : MAX_CELLS;
	}

	/**
	 * Removes what says nothing about whether the findings can be true: every node that is neither a finding, nor a question, nor above one
	 * of them. Cutting more, as a question's own network does, would separate findings from what links them.
	 */
	private static void keepFindings(SSBN ssbn) {
		Set<INode> kept = new HashSet<INode>(ssbn.getFindingList());
		for (Query query : ssbn.getQueryList()) {
			kept.add(query.getSSBNNode());
		}
		kept.addAll(MSeparationUtility.newInstance().getAllAncestors(kept));
		Set<INode> removed = new HashSet<INode>(ssbn.getSimpleSsbnNodeList());
		removed.removeAll(kept);
		ssbn.removeAll(removed);
	}

	/**
	 * Frees the large tables of the check's network. A node's compiler keeps the last node it built, and with it the network, so the
	 * network alone may stay in memory while the question is answered.
	 */
	private static void dropTables(ProbabilisticNetwork net) {
		net.setJunctionTree(null);
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				((TreeVariable) node).setAssociatedClique(null);
			}
		}
	}

	private static void notChecked(SSBN answer, Throwable why) {
		Debug.println(FindingsTogether.class, "The findings could not be checked together", why);
		warnNotChecked(answer);
	}

	private static void warnNotChecked(SSBN answer) {
		// a copy: a plug-in's list may not take more
		List<SSBNWarning> warnings = new ArrayList<SSBNWarning>();
		if (answer.getWarningList() != null) {
			warnings.addAll(answer.getWarningList());
		}
		warnings.add(new SSBNWarning(SSBNWarning.FINDINGS_NOT_CHECKED, null, null));
		answer.setWarningList(warnings);
	}

	/** @return the findings on the resident nodes, which is where the generator reads evidence */
	static List<RandomVariableFinding> findings(MultiEntityBayesianNetwork mebn) {
		List<RandomVariableFinding> findings = new ArrayList<RandomVariableFinding>();
		for (unbbayes.prs.mebn.MFrag mfrag : mebn.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				findings.addAll(node.getRandomVariableFindingList());
			}
		}
		return findings;
	}

	private static String[] arguments(RandomVariableFinding finding) {
		ObjectEntityInstance[] entities = finding.getArguments();
		String[] names = new String[entities.length];
		for (int i = 0; i < names.length; i++) {
			names[i] = entities[i].getName();
		}
		return names;
	}

	/** A knowledge base can answer h0 for the model's H0. */
	private static boolean containsAll(ProbabilisticNetwork net, List<RandomVariableFinding> findings) {
		Set<String> names = new HashSet<String>();
		for (Node node : net.getNodes()) {
			names.add(node.getName().toLowerCase(Locale.ROOT));
		}
		for (RandomVariableFinding finding : findings) {
			if (!names.contains((finding.getNode().getName() + "__" + String.join("_", arguments(finding))).toLowerCase(Locale.ROOT))) {
				return false;
			}
		}
		return true;
	}
}
