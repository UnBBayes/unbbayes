package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.TextModeRunner;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;

/**
 * Loading a knowledge base file keeps the order of ordered entities (#3311, #2419). PowerLoom gives the time steps of a file
 * in an order of its own, last one first for the Star Trek example, and {@link PowerLoomKB#loadModule(File, boolean)} took it
 * for theirs: time ran backwards, and questions over time steps got wrong answers.
 */
public class PowerLoomKBLoadOrderTest {

	private static final File MODEL = new File("examples/mebn/StarTrek/StarTrek.ubf");
	private static final File SITUATION = new File("examples/mebn/StarTrek/KnowledgeBase_Situation1.plm");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork mebn;
	private ObjectEntity timeStep;
	private PowerLoomKB kb;

	@Before
	public void loadModel() throws Exception {
		mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(MODEL);
		timeStep = mebn.getObjectEntityContainer().getObjectEntityByName("TimeStep");
		mebn.getObjectEntityContainer().clearAllInstances(timeStep);
		kb = (PowerLoomKB) PowerLoomKB.getNewInstanceKB();
		new TextModeRunner().createKnowledgeBase(kb, mebn);
		kb.setMEBN(mebn); // the model that the load adds the file's instances to
	}

	@After
	public void clear() {
		kb.clearKnowledgeBase();
	}

	/** Gives the model time steps of its own, in this order. */
	private void modelHas(String... names) throws Exception {
		ObjectEntityInstanceOrdereable previous = null;
		for (String name : names) {
			ObjectEntityInstanceOrdereable step = (ObjectEntityInstanceOrdereable) timeStep.addInstance(name);
			mebn.getObjectEntityContainer().addEntityInstance(step);
			step.setPrev(previous);
			if (previous != null) {
				previous.setProc(step);
			}
			previous = step;
		}
	}

	/** A knowledge base file that declares these time steps, in this order. */
	private File fileWith(String... names) throws Exception {
		StringBuilder text = new StringBuilder("(IN-DIALECT :KIF)\n\n");
		for (String name : names) {
			text.append("(ASSERT (TIMESTEP_LABEL ").append(name).append("))\n");
		}
		File file = folder.newFile();
		Files.write(file.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
		return file;
	}

	/** Checks the order, from both kinds of links, with none at the ends. */
	private void assertOrder(String... expected) {
		List<ObjectEntityInstanceOrdereable> steps = new ArrayList<ObjectEntityInstanceOrdereable>();
		for (ObjectEntityInstance instance : timeStep.getInstanceList()) {
			steps.add((ObjectEntityInstanceOrdereable) instance);
		}
		List<String> names = new ArrayList<String>();
		List<ObjectEntityInstanceOrdereable> ordered = ObjectEntityInstanceOrdereable.ordererList(steps);
		for (ObjectEntityInstanceOrdereable step : ordered) {
			names.add(step.getName());
		}
		assertEquals(Arrays.asList(expected), names);
		assertEquals("every time step is in the order", steps.size(), ordered.size());
		assertNull("nothing before the first", ordered.get(0).getPrev());
		for (int i = 1; i < ordered.size(); i++) {
			assertSame(ordered.get(i - 1), ordered.get(i).getPrev());
			assertSame(ordered.get(i), ordered.get(i - 1).getProc());
		}
		assertNull("nothing after the last", ordered.get(ordered.size() - 1).getProc());
	}

	@Test
	public void aModelWithNoTimeStepsGetsTheFilesOrder() throws Exception {
		kb.loadModule(SITUATION, true);
		assertOrder("T0", "T1", "T2", "T3");
	}

	/** The order is the file's, not the alphabet's; a name in bars, which PowerLoom needs for a space, counts too. */
	@Test
	public void theFilesOrderIsNotTheAlphabets() throws Exception {
		kb.loadModule(fileWith("T2", "|next day|", "T0", "T1"), true);
		assertOrder("T2", "next day", "T0", "T1");
	}

	@Test
	public void theModelsOrderIsKept() throws Exception {
		modelHas("T0", "T1", "T2", "T3");
		kb.loadModule(SITUATION, true);
		assertOrder("T0", "T1", "T2", "T3");
	}

	/** Time steps that only the file has come after the model's, in the file's order. */
	@Test
	public void newTimeStepsComeAfterTheModels() throws Exception {
		modelHas("T1", "T0");
		kb.loadModule(fileWith("T3", "T0", "T2", "T1"), true);
		assertOrder("T1", "T0", "T3", "T2");
	}

	@Test
	public void aSingleTimeStepOfTheModelStaysFirst() throws Exception {
		modelHas("T1");
		kb.loadModule(fileWith("T0", "T1"), true);
		assertOrder("T1", "T0");
	}

	@Test
	public void loadingTheFileTwiceChangesNothing() throws Exception {
		kb.loadModule(SITUATION, true);
		kb.loadModule(SITUATION, true);
		assertOrder("T0", "T1", "T2", "T3");
	}

	/** The question of #3311: the danger of zone Z1 at T3, known to be high at T0, follows the steps from T0 to T3. */
	@Test
	public void aQuestionOverTimeStepsFollowsTheirOrder() throws Exception {
		HeadlessMebn.Model model = HeadlessMebn.load(MODEL, SITUATION);
		Answer answer = HeadlessMebn.query(model, Collections.<Finding>emptyList(),
				Arrays.asList(new Question("ZoneMD", "Z1", "T3"))).getAnswers().get(0);
		assertEquals(Arrays.asList("High", "Low", "Medium"), answer.getStates());
		// main has 0.05, 0.85, 0.10: its StarTrek example has a corrected script (#3200) that the example of 1.23.x does not have
		assertArrayEquals(new double[] { 0.064499, 0.821535, 0.113966 }, answer.getMarginals(), 1e-5);
	}
}
