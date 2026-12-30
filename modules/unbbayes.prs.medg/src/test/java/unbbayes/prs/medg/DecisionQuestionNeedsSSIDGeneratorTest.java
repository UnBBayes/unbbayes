package unbbayes.prs.medg;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Collections;

import org.junit.Test;

import unbbayes.io.medg.MEDGUBFIO2;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;

/**
 * MEBN's default algorithm can't answer a question about a decision or a utility, and says so instead of giving numbers that
 * mean nothing (#2218). The SSID generator's answers are checked by the tests of the MEDG tutorial.
 */
public class DecisionQuestionNeedsSSIDGeneratorTest {

	@Test
	public void theDefaultAlgorithmRefusesAQuestionAboutADecisionOrAUtility() throws Exception {
		MultiEntityBayesianNetwork model = (MultiEntityBayesianNetwork) new MEDGUBFIO2().load(new File("examples/fisher/fisher.ubf"));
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
			}
			asked++;
		}
		assertTrue("fisher.ubf has a decision and a utility", asked >= 2);
	}
}
