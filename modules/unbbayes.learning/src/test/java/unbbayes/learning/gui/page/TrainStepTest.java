package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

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
	public void theTickedCluesAreTrainedAndTheNetworkIsOpened() throws Exception {
		VariablesStep variables = variables("D,A,B", "x,0.9,0.1", "y,0.2,0.8", "x,0.7,0.3", "y,0.4,0.6");
		((javax.swing.JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		((JTable) ClassifierVariablesTest.find(variables.component(), "variableRows")).getModel().setValueAt(false, 2, 0);
		TrainStep step = new TrainStep(WORDS, variables, opened::add);
		step.shown();
		assertNotNull(step.mainAction());
		SwingUtilities.invokeAndWait(() -> step.mainAction().actionPerformed(null));
		ProbabilisticNetwork network = opened.poll(30, TimeUnit.SECONDS);
		assertEquals(2, network.getNodeCount());
	}

	@Test
	public void aFileOfStatesIsNotLearnedHere() throws Exception {
		TrainStep step = new TrainStep(WORDS, variables("A,B,C", "x,0a,p", "y,0b,q", "x,0a,q"), opened::add);
		step.shown();
		assertNull(step.mainAction());
	}
}
