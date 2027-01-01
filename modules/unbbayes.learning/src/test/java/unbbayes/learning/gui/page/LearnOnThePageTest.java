package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.Executor;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.JPanel;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.actions.DataTable;
import unbbayes.gui.StatusLine;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.api.LearningRequest;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** <i>Learn the network</i> and <i>Cancel</i>, at the right of the page's status line. */
public class LearnOnThePageTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	/** What the run would do next; a test runs it when it wants to */
	private final List<Runnable> work = new ArrayList<Runnable>();
	private final LearnStep step;
	private final LearningPage page = new LearningPage(WORDS, Collections.emptyList(), () -> {
	});

	public LearnOnThePageTest() {
		List<String[]> rows = new ArrayList<String[]>();
		for (int i = 0; i < 20; i++) {
			rows.add(new String[] { i % 2 == 0 ? "x" : "y", i % 3 == 0 ? "x" : "y" });
		}
		LearningData data = LearningData.of(new DataTable("t", Arrays.asList("a", "b"), rows), false);
		step = new LearnStep(WORDS, () -> LearningRequest.of(data));
		Executor here = Runnable::run;
		step.views = (request, outcome) -> new RunningView(WORDS, request, outcome, work::add, here, System::nanoTime);
		page.start("Learn", Collections.singletonList(step), null);
	}

	private AbstractButton button(String name) {
		return (AbstractButton) find(page, name);
	}

	@Test
	public void learnTheNetworkRunsAndThenHasNothingLeftToDo() {
		assertEquals("Learn the network", button("act").getText());
		assertEquals("Ready to learn from 20 rows.", step.status());

		button("act").doClick();

		assertEquals("Cancel", button("act").getText());
		assertTrue(step.busy());
		assertTrue(step.hasChanges());
		assertEquals("You can keep working in the other tabs.", step.status());

		work.remove(0).run();

		assertEquals("Open the network", button("act").getText());
		assertFalse(step.busy());
		button("toChoices").doClick();
		assertEquals("Learn the network", button("act").getText());
	}

	/** Each window gets a network of its own, because it changes it (#3137). */
	@Test
	public void openTheNetworkHandsOverANewNetworkEachTime() {
		List<ProbabilisticNetwork> opened = new ArrayList<ProbabilisticNetwork>();
		step.onOpen((network, request) -> opened.add(network));
		button("act").doClick();
		work.remove(0).run();

		button("act").doClick();
		button("act").doClick();

		assertEquals(2, opened.size());
		assertNotSame(opened.get(0), opened.get(1));
		assertEquals(2, opened.get(1).getNodeCount());
	}

	/** What an opened network holds asks nothing, until it learns anew or the network is closed unsaved (#3137). */
	@Test
	public void whatWasOpenedAsksAgainAfterANewRun() {
		button("act").doClick();
		work.remove(0).run();
		step.kept();
		assertFalse(step.hasChanges());
		step.lost();
		assertTrue("closed without saving", step.hasChanges());

		step.kept();
		step.learnAgain();
		assertFalse(step.hasChanges());
		button("act").doClick();
		work.remove(0).run();
		assertTrue("the new result is in no network", step.hasChanges());
	}

	/** Going back to the step keeps what was learned (the design: nothing is lost); the choices are one button away. */
	@Test
	public void shownAgainAfterARunItCanLearnAgain() {
		button("act").doClick();
		work.remove(0).run();

		page.open(0);

		assertEquals("Open the network", button("act").getText());
		step.learnAgain(); // what Back to the choices does

		assertEquals("Learn the network", button("act").getText());
		assertTrue(button("act").isVisible());
		assertEquals("Ready to learn from 20 rows.", step.status());
		assertFalse(step.hasChanges());
		button("act").doClick();
		assertTrue(step.busy());
	}

	/** The designer's note on #1096: nothing to continue to before a run ended well. */
	@Test
	public void reviewIsOfferedOnlyWhenSomethingIsLearned() {
		page.start("Learn", Arrays.asList(step, new LearningStep() {
			private final javax.swing.JPanel panel = new javax.swing.JPanel();

			@Override
			public String name() {
				return "Review";
			}

			@Override
			public javax.swing.JComponent component() {
				return panel;
			}

			@Override
			public String line() {
				return null;
			}
		}), null);
		assertFalse(button("next").isVisible());

		button("act").doClick();
		work.remove(0).run();
		page.open(0);

		assertTrue(button("next").isVisible());
		assertEquals("Continue to Review", button("next").getText());
	}

	/** Cancel takes the place of Learn: the second click of a double click mustn't reach it. */
	@Test
	public void aDoubleClickDoesNotCancel() {
		assertEquals(500, ((JButton) button("act")).getMultiClickThreshhold());
	}

	@Test
	public void theStatusLineSaysTheProblemThatTurnsLearnOff() {
		JTextField resamples = (JTextField) find(page, "field.RESAMPLES");

		resamples.setText("x");

		assertFalse(button("act").isEnabled());
		JLabel status = new JLabel(step.problem());
		assertEquals(status.getText(), button("act").getToolTipText());
		assertTrue(said(page, step.problem()));
	}

	private static boolean said(Container in, String text) {
		for (Component component : in.getComponents()) {
			if (component.isVisible() && component instanceof StatusLine && text.equals(((StatusLine) component).getText())) {
				return true;
			}
			if (component instanceof Container && said((Container) component, text)) {
				return true;
			}
		}
		return false;
	}

	@Test
	public void itSaysWhenANetworkIsLearned() {
		int[] said = new int[1];
		step.whenLearned(() -> said[0]++);

		button("act").doClick();
		assertEquals(0, said[0]);
		work.remove(0).run();

		assertEquals(1, said[0]);
	}

	@Test
	public void cancelGoesBackToTheChoices() {
		button("act").doClick();

		button("act").doClick();

		assertEquals("Learn the network", button("act").getText());
		assertFalse(step.hasChanges());
		work.remove(0).run(); // the run that was cancelled says nothing
		assertEquals("Learn the network", button("act").getText());
	}

	@Test
	public void closingThePageStopsTheRun() {
		button("act").doClick();

		page.close();
		work.remove(0).run();

		assertFalse(step.hasChanges());
	}

	/** Set {@code -Dlearning.pictures=<folder>} to look at the page while it learns, stopped and failed. */
	@Test
	public void pictures() throws Exception {
		String folder = System.getProperty("learning.pictures");
		if (folder == null) {
			return;
		}
		LookAndFeel before = UIManager.getLookAndFeel();
		try {
			for (LookAndFeel theme : new LookAndFeel[] { new FlatLightLaf(), new FlatDarkLaf() }) {
				UIManager.setLookAndFeel(theme);
				for (String language : new String[] { "en", "pt" }) {
					pictures(folder, language, theme instanceof FlatDarkLaf ? "dark" : "light");
				}
			}
		} finally {
			UIManager.setLookAndFeel(before);
		}
	}

	private void pictures(String folder, String language, String theme) throws IOException {
		ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), new Locale(language));
		String end = "-" + language + "-" + theme + ".png";
		List<String[]> rows = new ArrayList<String[]>();
		for (int i = 0; i < 1000; i++) {
			rows.add(new String[] { i % 2 == 0 ? "x" : "y", i % 3 == 0 ? "x" : "y", i % 5 == 0 ? "x" : "y" });
		}
		LearningData data = LearningData.of(new DataTable("t", Arrays.asList("a", "b", "c"), rows), false);
		LearningPage shown = new LearningPage(words, Collections.emptyList(), () -> {
		});
		LearnStep learn = new LearnStep(words, () -> LearningRequest.of(data).resamples(200));
		Runnable[] look = new Runnable[1];
		Executor watched = task -> {
			task.run();
			if (look[0] != null) {
				look[0].run();
			}
		};
		RunningView[] view = new RunningView[1];
		learn.views = (request, outcome) -> view[0] = new RunningView(words, request, outcome, Runnable::run, watched,
				System::nanoTime);
		shown.start(words.getString("learnNetworkTitle"), Collections.singletonList(learn), "Chest_Clinic.txt");
		ImageIO.write(paint(shown), "png", new File(folder, "page-choices" + end));
		look[0] = () -> {
			AbstractButton stop = (AbstractButton) find(shown, "stop");
			if (stop != null && stop.isVisible() && stop.isEnabled() && stop.getText().endsWith("120")) {
				try {
					ImageIO.write(paint(shown), "png", new File(folder, "page-running" + end));
					stop.doClick();
					ImageIO.write(paint(shown), "png", new File(folder, "page-stopped" + end));
				} catch (IOException e) {
					throw new IllegalStateException(e);
				}
			}
		};
		((AbstractButton) find(shown, "act")).doClick();
		ImageIO.write(paint(shown), "png", new File(folder, "page-finished" + end));

		// a run that fails, which the step's own checks would not start
		LearnStep failing = new LearnStep(words, () -> LearningRequest.of(data));
		failing.views = (request, outcome) -> new RunningView(words,
				LearningRequest.of(data).method(LearningMethod.K2).order(Arrays.asList("a")).build(), outcome,
				Runnable::run, Runnable::run, System::nanoTime);
		shown.start(words.getString("learnNetworkTitle"), Collections.singletonList(failing), "Chest_Clinic.txt");
		((AbstractButton) find(shown, "act")).doClick();
		ImageIO.write(paint(shown), "png", new File(folder, "page-failed" + end));
	}

	private static BufferedImage paint(LearningPage shown) {
		JPanel window = new JPanel(new BorderLayout());
		window.add(shown);
		window.setSize(1190, 720);
		for (int pass = 0; pass < 4; pass++) {
			layout(window);
		}
		BufferedImage image = new BufferedImage(1190, 720, BufferedImage.TYPE_INT_RGB);
		window.printAll(image.createGraphics());
		return image;
	}

	private static void layout(Component component) {
		if (component instanceof Container) {
			component.invalidate();
			((Container) component).doLayout();
			for (Component child : ((Container) component).getComponents()) {
				layout(child);
			}
		}
	}

	private static Component find(Container in, String name) {
		for (Component component : in.getComponents()) {
			if (name.equals(component.getName())) {
				return component;
			}
			if (component instanceof Container) {
				Component inside = find((Container) component, name);
				if (inside != null) {
					return inside;
				}
			}
		}
		return null;
	}
}
