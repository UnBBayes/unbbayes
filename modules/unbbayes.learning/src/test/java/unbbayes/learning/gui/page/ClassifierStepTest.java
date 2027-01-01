package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningRequest;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;

public class ClassifierStepTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void asTheDataSayLearnsWithAMethodAndKeepsAnArcToEachClue() throws Exception {
		learnsAndOpens(false);
	}

	@Test
	public void anOrderSetForAnotherVariableToPredictDoesNotStopK2() throws Exception {
		learnsAndOpens(true);
	}

	/** D, which is predicted, is not the file's first column: K2 has to take it first all the same. */
	@Test
	public void k2TakesWhatIsPredictedFirstWithoutAnOrderFromThePerson() throws Exception {
		method = "method.K2";
		learnsAndOpens(false);
	}

	private String method;
	/** Whether another column is picked to predict while the run goes, and not after it */
	private boolean changeWhileItRuns;

	@Test
	public void whatWasLearnedForOneColumnIsNotOfferedForAnother() throws Exception {
		predictAnother = true;
		learnsAndOpens(false);
	}

	@Test
	public void norWhenTheColumnIsChangedWhileItLearns() throws Exception {
		predictAnother = changeWhileItRuns = true;
		learnsAndOpens(false);
	}

	private boolean predictAnother;

	private void learnsAndOpens(boolean orderSetBefore) throws Exception {
		List<String> lines = new ArrayList<String>();
		lines.add("A,D,B,C");
		for (int i = 0; i < 64; i++) {
			String a = (i & 1) == 0 ? "x" : "y";
			lines.add(a + "," + ((i & 8) == 0 ? "p" : "q") + "," + (i % 16 == 15 ? "x" : a) + ","
					+ ((i & 2) == 0 ? "u" : "v"));
		}
		File file = folder.newFile();
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
		LearningData data = LearningData.read(file);
		VariablesStep variables = new VariablesStep(WORDS, () -> data, () -> LearningRequest.of(data), true);
		variables.component();
		((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("D");
		BlockingQueue<Boolean> ready = new ArrayBlockingQueue<Boolean>(1);
		BlockingQueue<ProbabilisticNetwork> opened = new ArrayBlockingQueue<ProbabilisticNetwork>(1);
		ClassifierStep step = new ClassifierStep(WORDS, variables, () -> ready.add(true), opened::add);
		SwingUtilities.invokeAndWait(() -> {
			((AbstractButton) ClassifierVariablesTest.find(variables.component(), "data")).doClick();
			step.shown();
		});
		assertFalse(ClassifierVariablesTest.find(step.component(), "addKnown").getParent().isVisible());
		if (method == null) {
			assertFalse(ClassifierVariablesTest.find(step.component(), "field.RESAMPLES").getParent().isVisible());
		}
		if (method != null) {
			SwingUtilities.invokeAndWait(
					() -> ((AbstractButton) ClassifierVariablesTest.find(step.component(), method)).doClick());
		}
		if (orderSetBefore) {
			SwingUtilities.invokeAndWait(() -> {
				((AbstractButton) ClassifierVariablesTest.find(step.component(), "method.K2")).doClick();
				((AbstractButton) ClassifierVariablesTest.find(step.component(), "orderRight")).doClick();
				((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict")).setSelectedItem("B");
				step.shown();
			});
		}
		assertTrue((Boolean) step.mainAction().isEnabled());
		Runnable another = () -> ((JComboBox<?>) ClassifierVariablesTest.find(variables.component(), "predict"))
				.setSelectedItem("B");
		SwingUtilities.invokeAndWait(() -> {
			step.mainAction().actionPerformed(null);
			if (changeWhileItRuns) {
				another.run();
			}
		});
		String predicted = orderSetBefore ? "B" : "D";
		assertNotNull(ready.poll(60, TimeUnit.SECONDS));
		SwingUtilities.invokeAndWait(() -> { });
		if (predictAnother) {
			SwingUtilities.invokeAndWait(() -> {
				if (!changeWhileItRuns) {
					another.run();
				}
				step.shown();
			});
			assertEquals(WORDS.getString("learn"), step.mainAction().getValue(Action.NAME));
			return;
		}
		assertEquals(WORDS.getString("openNetwork"), step.mainAction().getValue(Action.NAME));
		SwingUtilities.invokeAndWait(() -> step.mainAction().actionPerformed(null));
		ProbabilisticNetwork network = opened.poll(30, TimeUnit.SECONDS);
		int fromPredicted = 0;
		for (Edge edge : network.getEdges()) {
			assertFalse(edge.getDestinationNode().getName().equals(predicted));
			if (edge.getOriginNode().getName().equals(predicted)) {
				fromPredicted++;
			}
		}
		assertEquals(3, fromPredicted);
		// the learned network is still there to lose after the other shape is picked
		SwingUtilities.invokeAndWait(() -> ((AbstractButton) ClassifierVariablesTest.find(variables.component(), "tree"))
				.doClick());
		assertTrue(step.hasChanges());
	}
}
