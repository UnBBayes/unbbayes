package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.actions.DataTable;
import unbbayes.draw.CanvasPalette;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningResult;
import unbbayes.prs.bn.ProbabilisticNetwork;

public class RunningViewTest {

	private final List<String> told = new ArrayList<String>();
	private LearningResult result;
	private ProbabilisticNetwork network;
	/** Looks at the view after each thing it is told */
	private Runnable look = () -> {
	};
	private long now;

	private final RunningView.Outcome outcome = new RunningView.Outcome() {
		@Override
		public void learned(LearningResult learned, ProbabilisticNetwork created) {
			told.add("learned");
			result = learned;
			network = created;
		}

		@Override
		public void cancelled() {
			told.add("cancelled");
		}
	};

	private static LearningRequest.Builder rows(int count) {
		List<String[]> rows = new ArrayList<String[]>();
		for (int i = 0; i < count; i++) {
			String a = i % 2 == 0 ? "yes" : "no";
			rows.add(new String[] { a, i % 10 == 0 ? "no" : a, i % 3 == 0 ? "yes" : "no" });
		}
		return LearningRequest.of(LearningData.of(new DataTable("t", Arrays.asList("a", "b", "c"), rows), false));
	}

	/** A view whose run and calls are all on this thread */
	private RunningView view(Locale locale, LearningRequest request) {
		Executor here = Runnable::run;
		Executor watched = task -> {
			task.run();
			look.run();
		};
		return new RunningView(ResourceBundle.getBundle(PageResources.class.getName(), locale), request, outcome, here,
				watched, () -> now += 100_000_000L);
	}

	@Test
	public void itListsTheFourPartsAndTellsWhatItLearned() {
		RunningView view = view(Locale.ENGLISH, rows(60).resamples(30).build());
		List<String> resampling = new ArrayList<String>();
		look = () -> {
			String line = text(view, "line.SHARES");
			if (line != null && line.startsWith("Resample")) {
				AbstractButton stop = (AbstractButton) find(view, "stop");
				int done = Integer.parseInt(line.split(" ")[1]);
				assertEquals(done >= 20 && done < 30, stop.isVisible());
				if (stop.isVisible()) {
					assertEquals("Stop here and use the " + done, stop.getText());
				}
				resampling.add(line);
			}
		};

		view.start();

		assertEquals(Arrays.asList("learned"), told);
		assertEquals(3, network.getNodeCount());
		assertEquals(30, result.getResamplesUsed());
		assertTrue(resampling.toString(), resampling.get(5).startsWith("Resample 5 of 30 \u00b7 About "));
		assertEquals("60 rows, 3 variables", text(view, "line.DATA"));
		assertTrue(text(view, "line.ARCS"), text(view, "line.ARCS").matches("No arcs|\\d+ arcs?"));
		assertNotNull(find(view, "part.TABLES"));
		assertNull(view.details());
		assertEquals("The network is learned", text(view, "title"));
		assertFalse(find(view, "bar").isVisible());
		assertFalse(find(view, "note").isVisible());
	}

	@Test
	public void stopHereKeepsTheResamplesThatAreDone() {
		RunningView view = view(Locale.ENGLISH, rows(60).resamples(60).build());
		look = () -> {
			AbstractButton stop = (AbstractButton) find(view, "stop");
			if (stop.isVisible() && stop.isEnabled()) {
				stop.doClick();
				assertFalse(stop.isEnabled());
			}
		};

		view.start();

		assertEquals(Arrays.asList("learned"), told);
		assertTrue(result.getResamplesUsed() >= RunningView.FEWEST_TO_KEEP);
		assertTrue(result.getResamplesUsed() < 60);
	}

	@Test
	public void cancelIsToldOnceAndNothingAfterIt() {
		RunningView view = view(Locale.ENGLISH, rows(60).resamples(60).build());
		int[] looks = { 0 };
		look = () -> {
			if (++looks[0] == 10) {
				view.cancel();
			}
		};

		view.start();
		view.cancel();

		assertEquals(Arrays.asList("cancelled"), told);
	}

	@Test
	public void aFailureSaysWhyAndCanBeTriedAgain() {
		// an order that leaves variables out stops the run
		LearningRequest request = rows(10).method(LearningMethod.K2).order(Arrays.asList("a")).build();
		RunningView view = view(Locale.ENGLISH, request);

		view.start();
		List<String> copied = new ArrayList<String>();
		view.clipboard = copied::add;
		((AbstractButton) find(view, "copy")).doClick();

		assertTrue(told.isEmpty());
		assertTrue(find(view, "again").isVisible());
		assertEquals("The run stopped", text(view, "title"));
		assertTrue(text(view, "why"), text(view, "why").startsWith("An error stopped this part: Read the data."));
		assertFalse(find(view, "stop").isVisible());
		assertTrue(copied.get(0), copied.get(0).contains("LearningRefusedException"));
		((AbstractButton) find(view, "again")).doClick();
		assertNotNull(view.details());
	}

	/** The arcs of an averaged method come from its resamples, so there is no part of its own for the shares. */
	@Test
	public void anAveragedMethodResamplesWhileItFindsTheArcs() {
		RunningView view = view(new Locale("pt"),
				rows(60).method(LearningMethod.AVERAGED_HILL_CLIMBING).resamples(30).build());
		List<String> lines = new ArrayList<String>();
		look = () -> lines.add(String.valueOf(text(view, "line.ARCS")));

		view.start();

		assertNull(find(view, "part.SHARES"));
		assertTrue(lines.toString(), lines.stream().anyMatch(line -> line.startsWith("Reamostra 25 de 30")));
		assertEquals(Arrays.asList("learned"), told);
	}

	/** On the threads of the app: the first run may still be at work when the second starts. */
	@Test(timeout = 60_000)
	public void cancelAndStartAtOnce() throws Exception {
		CountDownLatch ended = new CountDownLatch(1);
		List<String> heard = new CopyOnWriteArrayList<String>();
		RunningView[] view = new RunningView[1];
		RunningView.Outcome outcome = new RunningView.Outcome() {
			@Override
			public void learned(LearningResult learned, ProbabilisticNetwork created) {
				heard.add("learned " + learned.getResamplesUsed());
				ended.countDown();
			}

			@Override
			public void cancelled() {
				heard.add("cancelled");
			}
		};
		SwingUtilities.invokeAndWait(() -> {
			view[0] = new RunningView(ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH),
					rows(60).resamples(100).build(), outcome);
			view[0].start();
			view[0].cancel();
			view[0].start();
		});

		assertTrue(ended.await(50, TimeUnit.SECONDS));
		SwingUtilities.invokeAndWait(() -> {
		});

		assertEquals(Arrays.asList("cancelled", "learned 100"), heard);
	}

	/** Set {@code -Dlearning.pictures=<folder>} to look at them. */
	@Test
	public void itLaysOutInBothLanguagesAndThemes() throws Exception {
		String folder = System.getProperty("learning.pictures");
		LookAndFeel before = UIManager.getLookAndFeel();
		try {
			for (LookAndFeel theme : new LookAndFeel[] { new FlatLightLaf(), new FlatDarkLaf() }) {
				UIManager.setLookAndFeel(theme);
				for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
					RunningView view = view(locale, rows(60).resamples(200).build());
					BufferedImage[] picture = new BufferedImage[1];
					look = () -> {
						AbstractButton stop = (AbstractButton) find(view, "stop");
						if (picture[0] == null && stop.isVisible() && stop.getText().endsWith("120")) {
							picture[0] = paint(view);
						}
					};
					view.start();
					assertNotNull(picture[0]);
					if (folder != null) {
						ImageIO.write(picture[0], "png", new File(folder, "running-" + locale.getLanguage() + "-"
								+ (theme instanceof FlatDarkLaf ? "dark" : "light") + ".png"));
					}
				}
			}
		} finally {
			UIManager.setLookAndFeel(before);
		}
	}

	private static BufferedImage paint(RunningView view) {
		JPanel window = new JPanel(new BorderLayout());
		window.setBackground(CanvasPalette.current().canvas());
		window.add(view);
		window.setSize(640, 560);
		for (int pass = 0; pass < 4; pass++) {
			layout(window);
		}
		BufferedImage image = new BufferedImage(640, 560, BufferedImage.TYPE_INT_RGB);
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

	private static String text(Container in, String name) {
		Component found = find(in, name);
		if (found instanceof JLabel) {
			return ((JLabel) found).getText();
		}
		return found instanceof JTextArea ? ((JTextArea) found).getText() : null;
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
