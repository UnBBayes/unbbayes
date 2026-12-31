package unbbayes.learning.gui.page;

import org.junit.Assume;
import javax.swing.JFrame;
import java.awt.GraphicsEnvironment;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.TreeSet;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.gui.StepRail;

/** The page of Learning 2.0 (#1155): the start page, the frame around the steps, and going back. */
public class LearningStartPageTest {

	private final List<String> did = new ArrayList<String>();

	private static final class Step implements LearningStep {
		private final String name;
		private final JTextField field = new JTextField("kept");
		private String line, problem;
		private Runnable changed;
		private boolean tellsAtOnce;

		Step(String name) {
			this.name = name;
		}

		@Override
		public String name() {
			return name;
		}

		@Override
		public JComponent component() {
			return field;
		}

		@Override
		public String line() {
			return line;
		}

		@Override
		public String problem() {
			return problem;
		}

		@Override
		public void onChange(Runnable run) {
			changed = run;
			if (tellsAtOnce) {
				run.run();
			}
		}
	}

	private LearningPage page(StartTask... tasks) {
		ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);
		return new LearningPage(words, Arrays.asList(tasks), () -> did.add("help"));
	}

	private static <T extends Component> T named(Container in, Class<T> type, String name) {
		for (Component child : in.getComponents()) {
			if (type.isInstance(child) && name.equals(child.getName())) {
				return type.cast(child);
			}
			if (child instanceof Container) {
				T found = named((Container) child, type, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static JButton button(Container in, String name) {
		return named(in, JButton.class, name);
	}

	@Test
	public void theStartPageShowsOnlyTheTasksItIsGiven() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			LearningPage page = page(new StartTask("network", "Learn a network", "From a table.", "Choose a data file",
					LearningPage.networkPicture(), () -> did.add("network")));
			assertEquals("Learning", page.getTitle());
			assertTrue(page.isOnStart());
			assertEquals(-1, page.getStep());
			assertNull(button(page, "start.update"));
			JButton start = button(page, "start.network");
			assertEquals("Learn a network. From a table.", start.getAccessibleContext().getAccessibleDescription());
			start.doClick(0);
			button(page, "startHelp").doClick(0);
			assertEquals(Arrays.asList("network", "help"), did);
			for (String name : new String[] { "back", "next", "resume" }) {
				assertFalse(name, button(page, name).isVisible());
			}
		});
	}

	@Test
	public void theStepsGoForwardAndBackAndLoseNothing() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			LearningPage page = page();
			Step data = new Step("Data"), variables = new Step("Variables"), learn = new Step("Learn");
			data.line = "rows.txt";
			page.start("Learn a network", Arrays.asList(data, variables, learn), "rows.txt");
			assertEquals("the tab has no file ending", "Learning: rows", page.getTitle());
			assertEquals("Learn a network", named(page, JLabel.class, "taskName").getText());
			assertEquals("rows.txt", named(page, JLabel.class, "fileName").getText());
			assertEquals(0, page.getStep());
			assertFalse(button(page, "back").isVisible());
			assertEquals("Continue to Variables", button(page, "next").getText());

			data.problem = "Choose a file.";
			data.changed.run();
			assertFalse(button(page, "next").isEnabled());
			page.open(1);
			assertEquals("a step with a problem keeps the next one shut", 0, page.getStep());
			data.problem = null;
			data.changed.run();

			data.field.setText("changed by the person");
			button(page, "next").doClick(0);
			assertEquals(1, page.getStep());
			page.open(2);
			assertEquals(2, page.getStep());
			assertFalse("no step after the last", button(page, "next").isVisible());
			button(page, "back").doClick(0);
			button(page, "back").doClick(0);
			assertEquals(0, page.getStep());
			assertEquals("changed by the person", data.field.getText());
			assertSame(data.field, data.component());

			StepRail rail = named(page, StepRail.class, "stepRail");
			assertEquals(StepRail.State.DONE, rail.getState(1));
			page.open(2);
			assertEquals("a step that was done opens again", 2, page.getStep());
		});
	}

	@Test
	public void theStartPageKeepsTheTask() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			LearningPage page = page();
			page.start("Learn a network", Arrays.asList(new Step("Data"), new Step("Variables")), "a_file_with_a_very_long_name_of_many_rows.csv");
			page.open(1);
			button(page, "startPage").doClick(0);
			assertTrue(page.isOnStart());
			assertTrue(button(page, "resume").isVisible());
			assertEquals("Back to a_file_with_a_very_long_name_o\u2026", button(page, "resume").getText());
			assertEquals("a_file_with_a_very_long_name_of_many_rows.csv", button(page, "resume").getToolTipText());
			button(page, "resume").doClick(0);
			assertFalse(page.isOnStart());
			assertEquals(1, page.getStep());
		});
	}

	@Test
	public void theWayBackGivesTheFocusToTheCurrentStep() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		final LearningPage[] page = new LearningPage[1];
		final JFrame[] window = new JFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			page[0] = page();
			page[0].start("Learn a network", Arrays.asList(new Step("Data"), new Step("Variables")), null);
			page[0].open(1);
			window[0] = new JFrame();
			window[0].add(page[0]);
			window[0].setSize(1000, 700);
			window[0].setVisible(true);
			page[0].showStart();
		});
		try {
			Assume.assumeTrue("The window can't take the focus here", focusOn(button(page[0], "resume"), true));
			SwingUtilities.invokeAndWait(() -> button(page[0], "resume").doClick(0));
			StepRail rail = named(page[0], StepRail.class, "stepRail");
			JComponent current = (JComponent) rail.getComponent(1);
			assertTrue("the current step has the focus", focusOn(current, false));
		} finally {
			SwingUtilities.invokeAndWait(window[0]::dispose);
		}
	}

	private static boolean focusOn(JComponent wanted, boolean ask) throws Exception {
		for (int i = 0; i < 100 && !wanted.isFocusOwner(); i++) {
			if (ask && i % 10 == 0) {
				SwingUtilities.invokeAndWait(wanted::requestFocus);
			}
			Thread.sleep(20);
		}
		return wanted.isFocusOwner();
	}

	@Test
	public void aNewTaskStartsAtItsFirstStep() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			LearningPage page = page();
			page.start("Learn a network", Arrays.asList(new Step("Data"), new Step("Variables")), null);
			page.open(1);
			// a step may say it changed as soon as the page listens to it
			Step only = new Step("Data");
			only.tellsAtOnce = true;
			page.start("Learn a network", Collections.singletonList(only), null);
			assertEquals(0, page.getStep());
		});
	}

	@Test
	public void aNarrowPageHasTheStepsInOneLine() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			LearningPage page = page();
			page.start("Learn a network", Collections.singletonList(new Step("Data")), null);
			StepRail rail = named(page, StepRail.class, "stepRail");
			page.setSize(1200, 700);
			page.doLayout();
			assertFalse(rail.isCompact());
			page.setSize(500, 700);
			page.doLayout();
			assertTrue(rail.isCompact());
			page.setSize(1200, 700);
			page.doLayout();
			assertFalse(rail.isCompact());
		});
	}

	@Test
	public void bothLanguagesHaveTheSameWords() {
		ResourceBundle english = new PageResources(), portuguese = new PageResources_pt();
		assertEquals(new TreeSet<String>(english.keySet()), new TreeSet<String>(portuguese.keySet()));
		assertFalse(portuguese.getString("startQuestion").equals(english.getString("startQuestion")));
	}
}
