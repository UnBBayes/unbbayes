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
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.actions.DataTable;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.api.LearningRequest;

/** The card <i>What you already know</i> on step Learn, and the page that it opens. */
public class KnownOnThePageTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	private static LearningData data(String... names) {
		List<String[]> rows = new ArrayList<String[]>();
		for (int i = 0; i < 20; i++) {
			String[] row = new String[names.length];
			for (int column = 0; column < row.length; column++) {
				row[column] = i % (column + 2) == 0 ? "x" : "y";
			}
			rows.add(row);
		}
		return LearningData.of(new DataTable("t", Arrays.asList(names), rows), false);
	}

	private final LearnStep step = new LearnStep(WORDS, () -> LearningRequest.of(data("a", "b", "c")));
	private final LearningPage page = started(WORDS, step);

	private static LearningPage started(ResourceBundle words, LearnStep step) {
		LearningPage page = new LearningPage(words, Collections.emptyList(), () -> {
		});
		page.start("Learn", Collections.singletonList(step), "Chest_Clinic.txt");
		return page;
	}

	private AbstractButton button(String name) {
		return (AbstractButton) find(page, name);
	}

	@SuppressWarnings("unchecked")
	private <T> void choose(String name, T value) {
		((JComboBox<T>) find(page, name)).setSelectedItem(value);
	}

	private String count(String kind) {
		return ((JLabel) find(page, "known." + kind)).getText();
	}

	@Test
	public void aLineGoesIntoTheRequestAndTheCardCountsIt() {
		assertEquals("none", count("MUST"));
		assertEquals("Add what you know\u2026", button("addKnown").getText());

		button("addKnown").doClick();
		choose("firstVariable1", "a");
		choose("secondVariable1", "b");

		assertTrue(step.request().getKnowledge().isRequired("a", "b"));
		assertEquals("1 arc required.", step.status());

		assertTrue(step.back());
		assertFalse("the choices have no page to leave", step.back());
		assertEquals("1", count("MUST"));
		assertEquals("Change what you know\u2026", button("addKnown").getText());
	}

	@Test
	public void aMethodThatCantObeyIsOffAndSaysWhy() {
		AbstractButton tests = button("method." + LearningMethod.PC_STABLE.name());
		assertTrue(tests.isEnabled());

		button("addKnown").doClick();
		assertTrue("an unfinished line says nothing", tests.isEnabled());
		choose("firstVariable1", "a");
		choose("secondVariable1", "b");
		step.back();

		assertFalse(tests.isEnabled());
		assertTrue(tests.getAccessibleContext().getAccessibleDescription()
				.startsWith("This method can\u2019t obey what you already know."));
		assertTrue(button("method." + LearningMethod.GES.name()).isEnabled());
		assertNull(step.problem());
	}

	@Test
	public void linesThatCantAllHoldStopTheRun() {
		button("addKnown").doClick();
		choose("firstVariable1", "a");
		choose("secondVariable1", "b");
		button("addLine").doClick();
		choose("firstVariable2", "b");
		choose("secondVariable2", "a");

		assertNotNull(step.problem());
		assertFalse(button("act").isEnabled());
	}

	@Test
	public void aLineAboutAVariableThatIsLeftOutStopsTheRunAndSaysSo() {
		step.choices.known.lines.add(new KnownLines.Line("a", KnownLines.Kind.MUST, "gone"));
		step.reload();

		assertEquals("What you know is about a variable that is left out: gone.", step.problem());
	}

	@Test
	public void aTypedLineIsAskedAboutBeforeItIsDropped() {
		button("addKnown").doClick();
		assertFalse("an empty line is nothing to lose", page.hasChanges());

		choose("firstVariable1", "a");
		assertTrue(page.hasChanges());
		step.back();
		assertTrue(page.hasChanges());

		button("addKnown").doClick();
		button("removeLine1").doClick();
		assertFalse(page.hasChanges());
	}

	@Test
	public void thePictureSaysTheRowsInTheirWords() {
		button("addKnown").doClick();
		choose("firstVariable1", "a");
		choose("secondVariable1", "b");
		KnownPicture picture = step.knownPanel.picture;
		assertEquals("a must point to b. ", picture.getAccessibleContext().getAccessibleDescription());

		button("addLine").doClick();
		choose("firstVariable2", "b");
		choose("secondVariable2", "a");
		assertTrue("both arrows are marked", picture.placed().arrows.stream().allMatch(arrow -> arrow.wrong));
		String said = picture.getAccessibleContext().getAccessibleDescription();
		assertTrue(said, said.contains("b must point to a (These lines"));
	}

	/** Set {@code -Dlearning.pictures=<folder>} to look at the card and the page. */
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

	private void pictures(String folder, String language, String theme) throws Exception {
		ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), new Locale(language));
		String end = "-" + language + "-" + theme + ".png";
		LearnStep learn = new LearnStep(words,
				() -> LearningRequest.of(data("Asia", "Tuberculosis", "Smoking", "Cancer")));
		LearningPage shown = started(words, learn);
		learn.choices.known.lines.add(new KnownLines.Line("Asia", KnownLines.Kind.MUST, "Tuberculosis"));
		learn.choices.known.lines.add(new KnownLines.Line("Smoking", KnownLines.Kind.BEFORE, "Cancer"));
		learn.reload();
		write(shown, new File(folder, "known-card" + end));
		((AbstractButton) find(shown, "addKnown")).doClick();
		write(shown, new File(folder, "known-lines" + end));
		learn.choices.known.lines.add(new KnownLines.Line("A variable with a very long name, as some columns have",
				KnownLines.Kind.CANT, null));
		learn.choices.known.lines.add(new KnownLines.Line("Tuberculosis", KnownLines.Kind.MUST, "Asia"));
		learn.reload();
		write(shown, new File(folder, "known-circle" + end));

		// the eight variables of the example: the reviewed five lines, and one about all the others
		for (boolean others : new boolean[] { false, true }) {
			LearnStep clinic = new LearnStep(words, () -> LearningRequest
					.of(data("Asia", "Tuberculose", "Fumante", "Cance", "Bronquite", "TbOrca", "XRay", "Dispneia")));
			LearningPage eight = started(words, clinic);
			for (String[] line : others ? new String[][] { { "Asia", "CANT", KnownLines.EVERY_OTHER } }
					: new String[][] { { "Asia", "MUST", "Tuberculose" }, { "Asia", "BEFORE", "Fumante" },
							{ "Tuberculose", "MUST", "Fumante" }, { "Cance", "BEFORE", "TbOrca" },
							{ "Cance", "BEFORE", "XRay" } }) {
				clinic.choices.known.lines.add(new KnownLines.Line(line[0], KnownLines.Kind.valueOf(line[1]), line[2]));
			}
			clinic.reload();
			((AbstractButton) find(eight, "addKnown")).doClick();
			tall = 900; // the whole picture
			write(eight, new File(folder, (others ? "known-others" : "known-five") + end));
			tall = 720;
		}

		// the four steps with Back, a narrow window and can't point to all the others
		LearnStep last = new LearnStep(words,
				() -> LearningRequest.of(data("Asia", "Tuberculosis", "Smoking", "Cancer")));
		LearningPage four = new LearningPage(words, Collections.emptyList(), () -> {
		});
		four.start(words.getString("learnNetworkTitle"),
				Arrays.asList(stub("Data"), stub("Variables"), last, stub("Review")), "Chest_Clinic.txt");
		((AbstractButton) find(four, "next")).doClick();
		((AbstractButton) find(four, "next")).doClick();
		last.choices.known.lines.add(new KnownLines.Line("Asia", KnownLines.Kind.CANT, KnownLines.EVERY_OTHER));
		last.reload();
		write(four, new File(folder, "known-steps-card" + end));
		write(four, new File(folder, "known-narrow-card" + end), 820);
		((AbstractButton) find(four, "addKnown")).doClick();
		write(four, new File(folder, "known-steps-lines" + end));
		write(four, new File(folder, "known-narrow-lines" + end), 820);
	}

	private static LearningStep stub(String name) {
		JPanel component = new JPanel();
		return new LearningStep() {
			public String name() {
				return name;
			}

			public javax.swing.JComponent component() {
				return component;
			}

			public String line() {
				return null;
			}

			public void onChange(Runnable run) {
			}
		};
	}

	private static int tall = 720;

	private static void write(LearningPage shown, File file) throws Exception {
		write(shown, file, 1190);
	}

	private static void write(LearningPage shown, File file, int width) throws Exception {
		JPanel window = new JPanel(new BorderLayout());
		window.add(shown);
		window.setSize(width, tall);
		for (int pass = 0; pass < 4; pass++) {
			layout(window);
		}
		BufferedImage image = new BufferedImage(width, tall, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		window.printAll(g);
		g.dispose();
		ImageIO.write(image, "png", file);
	}

	private static void layout(Component component) {
		if (component instanceof Container) {
			component.invalidate();
			component.doLayout();
			for (Component child : ((Container) component).getComponents()) {
				layout(child);
			}
		}
	}

	private static Component find(Container container, String name) {
		for (Component child : container.getComponents()) {
			if (name.equals(child.getName())) {
				return child;
			}
			if (child instanceof Container) {
				Component found = find((Container) child, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
