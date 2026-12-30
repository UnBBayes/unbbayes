package unbbayes.gui.mebn.extension.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.pruner.impl.DSeparationPruner;

/** The settings of the default algorithm do what they say (#3281). */
public class LaskeyAlgorithmOptionPanelTest {

	private static final File VEHICLES = new File("../../examples/mebn/VehicleIdentification");

	/** A panel that keeps what it would have told the user. */
	private static class Panel extends LaskeyAlgorithmOptionPanelBuilder {
		private static final long serialVersionUID = 1L;

		List<String> refused;

		@Override
		protected void refuse(String message) {
			if (refused == null) {
				refused = new ArrayList<String>();
			}
			refused.add(message);
		}

		String limit() {
			return getParameters().getParameterValue(LaskeyAlgorithmParameters.NUMBER_NODES_LIMIT);
		}
	}

	@Test
	public void theTypedLimitIsTheOneThatCounts() {
		Panel panel = new Panel();
		panel.getRecursivityLimitTextField().setText(" 250 ");
		panel.commitChanges();
		assertEquals("250", panel.limit());
		assertEquals("false", panel.getParameters().getParameterValue(LaskeyAlgorithmParameters.USE_USER_INTERATION));
	}

	@Test
	public void whatIsNotAPositiveWholeNumberIsRefused() {
		for (String typed : new String[] {"many", "", "0", "-5", "1.5", "99999999999999999999"}) {
			Panel panel = new Panel();
			panel.getRecursivityLimitTextField().setText(typed);
			panel.commitChanges();
			assertEquals(typed, "100000", panel.limit());
			assertEquals(typed, "100000", panel.getRecursivityLimitTextField().getText());
			assertEquals(typed, 1, panel.refused.size());
			assertTrue(panel.refused.get(0), panel.refused.get(0).contains("100000"));
		}
	}

	@Test
	public void cancelPutsBackTheSanityCheck() {
		Panel panel = new Panel();
		boolean before = panel.getSanityCheckBox().isSelected();
		panel.getSanityCheckBox().setSelected(!before);
		panel.discardChanges();
		assertEquals(before, panel.getSanityCheckBox().isSelected());
	}

	@Test
	public void cancelShowsEachPrunerAsItIs() {
		Panel panel = new Panel();
		panel.getDseparatedNodePrunerCheckBox().setSelected(false);
		panel.commitChanges();
		panel.discardChanges();
		assertTrue(panel.getBarrenNodePrunerCheckBox().isSelected());
		assertFalse(panel.getDseparatedNodePrunerCheckBox().isSelected());
		assertFalse(panel.getPruneStructure().getListOfPruners().contains(DSeparationPruner.newInstance()));
	}

	/** The limit holds for the next question of the same algorithm, and the message of the stop names the option. */
	@Test
	public void aSmallLimitStopsTheNextQuestionAndSaysWhereToRaiseIt() throws Exception {
		Panel panel = new Panel();
		LaskeySSBNGenerator generator = (LaskeySSBNGenerator) panel.getSSBNGenerator();
		ask(generator); // answered with the limit that the program starts with
		panel.getRecursivityLimitTextField().setText("1");
		panel.commitChanges();
		try {
			ask(generator);
			fail("the limit of 1 node didn't stop the question");
		} catch (Exception stopped) {
			String message = stopped.getMessage();
			assertTrue(message, message.contains("more than 1 nodes") && message.contains("Most nodes for one question"));
		}
	}

	private static void ask(LaskeySSBNGenerator generator) throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File(VEHICLES, "VehicleIdentification.ubf"));
		KnowledgeBase knowledgeBase = PowerLoomKB.getNewInstanceKB();
		MEBNQueryService service = new MEBNQueryService();
		service.fillKnowledgeBase(model, knowledgeBase);
		knowledgeBase.loadModule(new File(VEHICLES, "VehicleIdentification.plm"), true);
		List<Query> queries = new ArrayList<Query>();
		queries.add(service.createQuery(model, "ObjectType", "Obj1"));
		service.generateSSBN(queries, knowledgeBase, generator);
	}
}
