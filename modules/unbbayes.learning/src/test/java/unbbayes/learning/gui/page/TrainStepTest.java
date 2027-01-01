package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import javax.swing.Action;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningRequest;
import unbbayes.prs.bn.ProbabilisticNetwork;

public class TrainStepTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final BlockingQueue<ProbabilisticNetwork> opened = new ArrayBlockingQueue<ProbabilisticNetwork>(1);

	private VariablesStep variables(String... lines) throws Exception {
		File file = folder.newFile();
		Files.write(file.toPath(), java.util.Arrays.asList(lines), StandardCharsets.UTF_8);
		LearningData data = LearningData.read(file);
		VariablesStep step = new VariablesStep(WORDS, () -> data, () -> LearningRequest.of(data), true);
		step.component();
		return step;
	}

	@Test
	public void theTickedCluesAreLearnedAndTheNetworkIsOpenedWhenAsked() throws Exception {
		VariablesStep variables = variables("D,A,B", "x,0.9,0.1", "y,0.2,0.8", "x,0.7,0.3", "y,0.4,0.6");
		((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		((JTable) ClassifierVariablesTest.find(variables.component(), "variableRows")).getModel().setValueAt(false, 2, 0);
		BlockingQueue<Boolean> ready = new ArrayBlockingQueue<Boolean>(1);
		TrainStep step = new TrainStep(WORDS, variables, () -> ready.add(true), opened::add);
		step.shown();
		assertEquals(WORDS.getString("learn"), name(step));
		press(step);
		assertNotNull(ready.poll(30, TimeUnit.SECONDS));
		assertTrue(step.hasChanges());
		assertTrue(opened.isEmpty());
		assertEquals(WORDS.getString("openNetwork"), name(step));
		press(step);
		assertEquals(2, opened.poll().getNodeCount());
		assertFalse(step.hasChanges());
	}

	@Test
	public void whatIsLeftOutIsStillSaidWhenTheNetworkIsReady() throws Exception {
		VariablesStep variables = variables("D,A,B", "x,0.9,0.1", "?,0.2,0.8", "x,2,0.3", "y,0.4,0.6", "y,0.5,0.2");
		((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		BlockingQueue<Boolean> ready = new ArrayBlockingQueue<Boolean>(1);
		TrainStep step = new TrainStep(WORDS, variables, () -> ready.add(true), opened::add);
		step.shown();
		press(step);
		assertNotNull(ready.poll(30, TimeUnit.SECONDS));
		String said = ((javax.swing.text.JTextComponent) ClassifierVariablesTest.find(step.component(), "trainSaid"))
				.getText();
		assertTrue(said, said.contains("The clues don't depend on each other"));
		assertTrue(said, said.contains("1 row has no value for D and will be left out."));
		assertTrue(said, said.contains(WORDS.getString("badCell")));
	}

	@Test
	public void cluesThatAreStatesAreJoinedByATree() throws Exception {
		VariablesStep variables = variables("D,A,B,C", "x,a0,b0,c0", "y,a1,b1,c0", "x,a0,b0,c1", "y,a1,b1,c1",
				"x,a1,b1,c0", "y,a0,b0,c1");
		((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		assertNull(variables.problem());
		assertFalse(ClassifierVariablesTest.find(variables.component(), "data").isEnabled());
		BlockingQueue<Boolean> ready = new ArrayBlockingQueue<Boolean>(1);
		TrainStep step = new TrainStep(WORDS, variables, () -> ready.add(true), opened::add);
		step.shown();
		assertEquals(WORDS.getString("learn"), name(step));
		press(step);
		assertNotNull(ready.poll(30, TimeUnit.SECONDS));
		press(step);
		ProbabilisticNetwork network = opened.poll();
		assertEquals(4, network.getNodeCount());
		// an arc from D to each clue, and two between the three clues, one of them joining A and B
		assertEquals(5, network.getEdges().size());
		assertTrue(network.hasEdge(network.getNode("A"), network.getNode("B")) >= 0
				|| network.hasEdge(network.getNode("B"), network.getNode("A")) >= 0);
	}

	@Test
	public void aTreeSaysWhatRowsWithGapsAreUsedFor() throws Exception {
		VariablesStep variables = variables("D,A,B", "x,a0,b0", "y,?,b1", "x,a1,?", "?,a0,b1", "y,a1,b1", "x,a0,b0");
		((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		TrainStep step = new TrainStep(WORDS, variables, () -> {
		}, opened::add);
		step.shown();
		String said = ((javax.swing.text.JTextComponent) ClassifierVariablesTest.find(step.component(), "trainSaid"))
				.getText();
		assertTrue(said, said.contains("1 row has no value for D and will be left out."));
		assertTrue(said, said.contains("2 rows have missing values. They aren't used to choose the tree"));
	}

	@Test
	public void anIdAndANameBesideAFewScoresLeaveTheFileOneOfScores() throws Exception {
		VariablesStep variables = variables("id,name,D,A", "r1,ann,x,0.9", "r2,bob,y,0.2", "r3,cat,x,0.7",
				"r4,dan,y,0.4");
		((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		assertTrue(variables.getVariables().contains("A"));
	}

	@Test
	public void onlyTheTickedCluesHaveToBeScores() throws Exception {
		// an id beside the scores, and an empty column, as a comma at the end of each line makes
		VariablesStep variables = variables("id,D,A,B,E", "r1,x,0.9,0.1,", "r2,y,0.2,0.8,", "r3,x,0.7,0.3,",
				"r4,y,0.4,0.6,");
		((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		JTable table = (JTable) ClassifierVariablesTest.find(variables.component(), "variableRows");
		table.getModel().setValueAt(true, 0, 0);
		assertEquals("Untick the columns that aren't scores, numbers from 0 to 1: id.", variables.problem());
		table.getModel().setValueAt(false, 0, 0);
		assertNull(variables.problem());
		assertEquals(3, variables.clueScores().train().getNetwork().getNodeCount());
	}

	@Test
	public void anIdIsNotTickedBesideScoresThatAreAllDifferent() throws Exception {
		String[] lines = new String[31];
		lines[0] = "id,D,A,B";
		for (int i = 1; i < lines.length; i++) {
			lines[i] = "r" + i + (i % 2 == 0 ? ",x" : ",y") + ",0." + (100 + i) + ",0." + (200 + i);
		}
		VariablesStep variables = variables(lines);
		((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		assertNull(variables.problem());
		assertEquals(java.util.Arrays.asList("D", "A", "B"), variables.getVariables());
		((JTable) ClassifierVariablesTest.find(variables.component(), "variableRows")).getModel().setValueAt(true, 0, 0);
		assertEquals("a tick doesn't untick another box", java.util.Arrays.asList("id", "D", "A", "B"),
				variables.getVariables());
		assertEquals("Untick the columns that aren't scores, numbers from 0 to 1: id.", variables.problem());
	}

	private static String name(TrainStep step) {
		return (String) step.mainAction().getValue(Action.NAME);
	}

	private static void press(TrainStep step) throws Exception {
		SwingUtilities.invokeAndWait(() -> step.mainAction().actionPerformed(null));
	}
}
