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
	public void cluesThatAreNotScoresStopAtStepTwo() throws Exception {
		VariablesStep variables = variables("A,B,C", "x,0a,p", "y,0b,q", "x,0a,q");
		assertNull(variables.problem());
		variables.onlyScores();
		assertEquals(WORDS.getString("notScoresText"), variables.problem());
		assertTrue(ClassifierVariablesTest.find(variables.component(), "notScores").isVisible());
		assertFalse(ClassifierVariablesTest.find(variables.component(), "shapeSaid").isVisible());
	}

	private static String name(TrainStep step) {
		return (String) step.mainAction().getValue(Action.NAME);
	}

	private static void press(TrainStep step) throws Exception {
		SwingUtilities.invokeAndWait(() -> step.mainAction().actionPerformed(null));
	}
}
