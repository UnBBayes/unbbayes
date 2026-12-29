package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.exception.ImpossibleNumbersException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.util.Debug;

/**
 * Whether all the findings of a model can be true together (#4652). The network of a question has only the findings that bear on it, so
 * findings elsewhere that can't all be true would go unseen, and the question would get numbers. When the answer's network lacks a finding,
 * this builds one more network, that asks about every finding (the findings and their ancestors), and looks at the probability of its
 * findings. The answer's own network, and so its numbers, stay as they are.
 */
final class FindingsTogether {

	private FindingsTogether() {
	}

	/**
	 * Sets {@link SSBN#isFindingsImpossible()} on the answer, or adds a {@link SSBNWarning#FINDINGS_NOT_CHECKED} warning when the findings
	 * can't be checked together, as when their network is too large: a question isn't refused for that.
	 *
	 * @throws QueryCancelledException if the user stopped the question
	 */
	static void check(SSBN answer, MEBNQueryService service, KnowledgeBase knowledgeBase, ISSBNGenerator generator,
			BooleanSupplier cancelled) throws QueryCancelledException {
		if (answer == null || !(generator instanceof LaskeySSBNGenerator) || answer.getProbabilisticNetwork() == null
				|| answer.getQueryList() == null || answer.getQueryList().isEmpty()) {
			return;
		}
		MultiEntityBayesianNetwork mebn = answer.getQueryList().get(0).getResidentNode().getMFrag().getMultiEntityBayesianNetwork();
		List<RandomVariableFinding> findings = findings(mebn);
		if (containsAll(answer.getProbabilisticNetwork(), findings)) {
			return; // the answer's own network says whether they can be true
		}
		Set<SSBN> before = new HashSet<SSBN>(mebn.getGeneratedSSBNs());
		try {
			List<Query> queries = new ArrayList<Query>();
			for (RandomVariableFinding finding : findings) {
				queries.add(service.createQuery(mebn, finding.getNode().getName(), arguments(finding)));
			}
			SSBN all = service.generateSSBN(queries, knowledgeBase, generator, cancelled);
			ProbabilisticNetwork net = all.getProbabilisticNetwork();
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
		}
	}

	private static void notChecked(SSBN answer, Throwable why) {
		Debug.println(FindingsTogether.class, "The findings could not be checked together", why);
		if (answer.getWarningList() == null) {
			answer.setWarningList(new ArrayList<SSBNWarning>());
		}
		answer.getWarningList().add(new SSBNWarning(SSBNWarning.FINDINGS_NOT_CHECKED, null, null));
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
