package unbbayes.prs.medg;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

import org.junit.Test;

import unbbayes.io.medg.MEDGUBFIO2;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.medg.ssid.SSIDGeneratorBuilder;

/**
 * MEBN's default algorithm can't answer a question about a decision or a utility, and says so instead of giving numbers that
 * mean nothing (#2218). So is every algorithm that doesn't say it knows such nodes, wherever it comes from; MEDG's SSID
 * generator answers a question about the decision. It can't answer one about the utility, so the message says to ask for the
 * decision.
 */
public class DecisionQuestionNeedsSSIDGeneratorTest {

	@Test
	public void anAlgorithmFromAnywhereIsRefusedUnlessItSaysItCanAnswer() throws Exception {
		MultiEntityBayesianNetwork model = load();
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		MEBNQueryService service = new MEBNQueryService();
		service.fillKnowledgeBase(model, kb);
		// an algorithm of a package that nobody thought of; it must not be asked
		ISSBNGenerator other = (ISSBNGenerator) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] {ISSBNGenerator.class}, (proxy, method, args) -> {
					throw new AssertionError("asked: " + method.getName());
				});
		for (String name : new String[] {"AllowableCatchVolume", "UtilitySea"}) {
			try {
				service.generateSSBN(Collections.singletonList(service.createQuery(model, name, "NORTHSEA", "YEAR2015")), kb, other);
				fail(name + " was passed on");
			} catch (MEBNException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("SSID generator"));
			}
		}
	}

	@Test
	public void theSSIDGeneratorAnswersTheDecision() throws Exception {
		for (String name : new String[] {"AllowableCatchVolume"}) { // what the message says to ask for
			MultiEntityBayesianNetwork model = load();
			KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
			MEBNQueryService service = new MEBNQueryService();
			service.fillKnowledgeBase(model, kb);
			// the generator adds the utility nodes to the list of queries: it must be able to grow
			List<Query> queries = new ArrayList<Query>();
			queries.add(service.createQuery(model, name, "NORTHSEA", "YEAR2015"));
			SSBN answer = service.generateSSBN(queries, kb, new SSIDGeneratorBuilder().buildSSBNGenerator());
			ProbabilisticNetwork diagram = answer.getProbabilisticNetwork();
			TreeVariable decision = (TreeVariable) diagram.getNode("AllowableCatchVolume__NORTHSEA_YEAR2015");
			assertNotNull(name, decision);
			float best = 0;
			for (int state = 0; state < decision.getStatesSize(); state++) {
				best = Math.max(best, decision.getMarginalAt(state));
			}
			assertTrue(name + ": the expected utilities, " + best, best > 0);
		}
	}

	@Test
	public void theDefaultAlgorithmRefusesAQuestionAboutADecisionOrAUtility() throws Exception {
		MultiEntityBayesianNetwork model = load();
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		MEBNQueryService service = new MEBNQueryService();
		service.fillKnowledgeBase(model, kb);
		int asked = 0;
		for (ResidentNode node : model.getDomainResidentNodes()) {
			if (!(node instanceof IMEDGNode)) {
				continue;
			}
			Query query = service.createQuery(model, node.getName(), "NORTHSEA", "YEAR2015");
			try {
				service.generateSSBN(Collections.singletonList(query), kb,
						new unbbayes.controller.mebn.ModelController(model).getSSBNGenerator());
				fail(node.getName() + " was answered");
			} catch (MEBNException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains(node.getName()));
				assertTrue(expected.getMessage(), expected.getMessage().contains("SSID generator"));
				assertTrue(expected.getMessage(), expected.getMessage().contains("ask for the decision"));
			}
			asked++;
		}
		assertTrue("fisher.ubf has a decision and a utility", asked >= 2);
	}

	private static MultiEntityBayesianNetwork load() throws Exception {
		return (MultiEntityBayesianNetwork) new MEDGUBFIO2().load(new File("examples/fisher/fisher.ubf"));
	}
}
