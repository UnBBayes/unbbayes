package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.Executor;

import javax.swing.AbstractButton;
import javax.swing.JTable;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.learning.api.LearningResult;
import unbbayes.learning.api.LearningSetting;

/** <i>Learn a network</i> from the data to the network: what step 2 ticks is what step 3 learns (#3134, #3135). */
public class ThreeStepsTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);
	private final List<Runnable> work = new ArrayList<Runnable>();
	private final List<String> learned = new ArrayList<String>();
	private LearningPage page;
	private VariablesStep variables;
	private LearnStep learn;

	/** The three steps, joined as the module joins them. */
	private void start() throws Exception {
		StringBuilder text = new StringBuilder("a,b,c\n");
		for (int i = 0; i < 60; i++) {
			text.append(i % 2 == 0 ? "x" : "y").append(i % 2 == 0 ? ",x" : ",y").append(i % 3 == 0 ? ",x\n" : ",y\n");
		}
		File file = folder.newFile("data.txt");
		Files.write(file.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
		DataStep read = new DataStep(words, file, () -> {
		});
		variables = new VariablesStep(words, read::data, read::request);
		learn = new LearnStep(words, variables::request);
		Executor here = Runnable::run;
		learn.views = (request, outcome) -> new RunningView(words, request, new RunningView.Outcome() {
			@Override
			public void learned(LearningResult result, ProbabilisticNetwork network) {
				for (Node node : network.getNodes()) {
					learned.add(node.getName());
				}
				outcome.learned(result, network);
			}

			@Override
			public void cancelled() {
				outcome.cancelled();
			}
		}, work::add, here, System::nanoTime);
		page = new LearningPage(words, java.util.Collections.emptyList(), () -> {
		});
		page.start("Learn", Arrays.asList(read, variables, learn), "data.txt");
	}

	private void tick(int row, boolean ticked) {
		page.open(1);
		((JTable) find(page, "variableRows")).setValueAt(ticked, row, 0);
		page.open(2);
	}

	private void click(String name) {
		((AbstractButton) find(page, name)).doClick();
	}

	private static Component find(Container in, String name) {
		for (Component component : in.getComponents()) {
			if (name.equals(component.getName())) {
				return component;
			}
			if (component instanceof Container) {
				Component found = find((Container) component, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	public void anUntickedColumnIsNotInTheNetworkAndCountsAgainWhenTicked() throws Exception {
		start();
		page.open(1);
		tick(1, false);

		click("act");
		work.remove(0).run();

		assertEquals(Arrays.asList("a", "c"), learned);
		tick(1, true);
		assertEquals(Arrays.asList("a", "b", "c"), learn.request().getVariables());
	}

	@Test
	public void aColumnTickedAfterTheOrderWasConfirmedAsksForItAgain() throws Exception {
		start();
		page.open(1);
		tick(1, false);
		click("method.K2");
		click("orderRight");
		assertEquals(false, find(page, "orderWarning").isVisible());
		assertEquals(true, learn.request().isSet(LearningSetting.ORDER));

		tick(1, true);

		assertEquals(true, find(page, "orderWarning").isVisible());
		assertEquals(false, learn.request().isSet(LearningSetting.ORDER));
		assertEquals(words.getString("status.order"), learn.status());
	}
}
