package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import java.awt.Cursor;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.JLabel;

import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.mebn.MEBNEditionPane;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.ResourceController;

/**
 * Issue #346: {@link MEBNController#executeQuery(List)} runs the query through
 * {@link MEBNQueryService} and always puts the status bar and the cursor back.
 */
public class MEBNControllerQueryTest {

	private MultiEntityBayesianNetwork mebn;
	private MEBNController controller;

	@Before
	public void setUp() throws Exception {
		assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		File mebnFile = new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI());
		mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(mebnFile);
		controller = new MEBNController(mebn, new MEBNNetworkWindow(mebn));
		controller.loadFindingsFile(new File(getClass().getResource("/SingleNodeWithFindings.plm").toURI()));
	}

	private static LaskeySSBNGenerator newGenerator() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		return generator;
	}

	private String statusText() throws Exception {
		Field field = MEBNEditionPane.class.getDeclaredField("status");
		field.setAccessible(true);
		return ((JLabel) field.get(controller.getMebnEditionPane())).getText();
	}

	private static String ready() {
		ResourceBundle resource = ResourceController.newInstance()
				.getBundle(unbbayes.controller.mebn.resources.Resources.class.getName());
		return resource.getString("statusReady");
	}

	@Test
	public void executeQueryReturnsTheSsbn() throws Exception {
		controller.setSSBNGenerator(newGenerator());
		Query query = new MEBNQueryService().createQuery(mebn, "RX1", "a", "b", "c");

		Network net = controller.executeQuery(Collections.singletonList(query));

		assertNotNull(net);
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("RX1__a_b_c");
		assertNotNull(node);
		assertEquals(1f, node.getMarginalAt(node.getStateIndex("true")), 0.00005f);
		assertEquals(ready(), statusText());
		assertEquals(Cursor.DEFAULT_CURSOR, controller.getScreen().getCursor().getType());
	}

	/** Both question paths have the knowledge base take out what was removed (#4947). */
	@Test
	public void theKnowledgeBaseIsAskedBeforeBothKindsOfQuestion() throws Exception {
		final int[] asked = new int[1];
		controller.setKnowledgeBase(new PowerLoomKB(990004) {
			@Override
			public void takeOutRemovedFindings(MultiEntityBayesianNetwork model, List<RandomVariableFinding> removed) {
				asked[0]++;
			}
		});
		ResidentNode observed = mebn.getDomainResidentNodes().stream()
				.filter(node -> !node.getRandomVariableFindingList().isEmpty()).findFirst().get();
		controller.removeFinding(observed.getRandomVariableFindingList().get(0));
		controller.setSSBNGenerator(new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()) {
			@Override
			public SSBN generateSSBN(List<Query> queryList, KnowledgeBase knowledgeBase) throws ImplementationRestrictionException {
				// one that both paths pass on: any other exception gets a message from the second, which would wait for a click
				throw new ImplementationRestrictionException("only the call before the question counts");
			}
		});
		List<Query> query = Collections.singletonList(new MEBNQueryService().createQuery(mebn, "RX1", "a", "b", "c"));
		try {
			controller.executeQuery(query);
		} catch (Exception expected) {
		}
		assertEquals(1, asked[0]);
		try {
			controller.executeQueryLaskeyAlgorithm(query);
		} catch (Exception expected) {
		}
		assertEquals(2, asked[0]);
	}

	@Test
	public void failedQueryStillResetsStatusAndCursor() throws Exception {
		controller.setSSBNGenerator(new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()) {
			@Override
			public SSBN generateSSBN(List<Query> queryList, KnowledgeBase knowledgeBase) {
				throw new IllegalStateException("generation failed");
			}
		});
		Query query = new MEBNQueryService().createQuery(mebn, "RX1", "a", "b", "c");
		try {
			controller.executeQuery(Collections.singletonList(query));
			fail("The failure should be reported");
		} catch (MEBNException expected) {
			// expected
		}
		assertEquals(ready(), statusText());
		assertEquals(Cursor.DEFAULT_CURSOR, controller.getScreen().getCursor().getType());
	}
}
