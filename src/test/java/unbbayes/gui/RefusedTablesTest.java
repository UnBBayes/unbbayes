package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotNull;

import javax.swing.JButton;
import javax.swing.text.JTextComponent;
import javax.swing.AbstractButton;
import java.awt.Container;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.swing.JTable;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.CompilationThread;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** What the window says and does when compiling refuses a table (#4250). */
public class RefusedTablesTest {

	private ProbabilisticNetwork net;
	private ProbabilisticNode rain;
	private ProbabilisticNode wet;
	private NetworkWindow window;
	private Locale before;
	/** title, text and buttons of each message */
	private final List<String> messages = new ArrayList<String>();
	private int answer = -1;

	@Before
	public void open() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		before = Locale.getDefault();
		net = new ProbabilisticNetwork("wet");
		rain = node("Rain", 40);
		wet = node("Wet", 160);
		net.addEdge(new Edge(rain, wet));
		values(rain, 0.2f, 0.8f);
		values(wet, 0.9f, 0.1f, 0.9f, 0.9f);
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
		if (before != null) {
			Locale.setDefault(before);
		}
	}

	private ProbabilisticNode node(String name, int y) {
		ProbabilisticNode ret = new ProbabilisticNode();
		ret.setName(name);
		ret.appendState("yes");
		ret.appendState("no");
		ret.setPosition(100, y);
		ret.getProbabilityFunction().addVariable(ret);
		net.addNode(ret);
		return ret;
	}

	private static void values(ProbabilisticNode node, float... values) {
		node.getProbabilityFunction().setValues(values);
	}

	private static float[] values(ProbabilisticNode node) {
		return Arrays.copyOf(node.getProbabilityFunction().getValues(), node.getProbabilityFunction().tableSize());
	}

	/** Presses Compile in a new window, and the button {@code answer} in each message. */
	private void compile() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow(net);
			window.getGraphPane().update();
			window.getRefusedTables().setQuestion((parent, title, message, text, buttons) -> {
				assertFalse("the window is open to input", window.isCompiling());
				messages.add(title + "\n" + text + "\n" + buttons);
				return answer;
			});
		});
		press();
	}

	private void press() throws Throwable {
		Thread[] last = new Thread[1];
		EdtTestSupport.runOnEdt(() -> {
			window.getNetWindowEdition().getBtnCompile().doClick();
			last[0] = CompilationThread.t;
		});
		last[0].join(60000);
		EdtTestSupport.settle();
		if (CompilationThread.t != last[0]) { // the message's button compiled again
			CompilationThread.t.join(60000);
			EdtTestSupport.settle();
		}
	}

	@Test
	public void theMessage() throws Throwable {
		values(rain, 0f, 0f);
		compile();
		assertEquals(Arrays.asList("Not compiled: 2 columns don't add up to 1\n"
				+ "The table of Rain has only zeros. In all, 2 columns in 2 tables are marked.\n\n"
				+ "If a number is wrong, correct it in the table. Or UnBBayes can divide each of these columns by its total."
				+ " A column of zeros gets the same probability for every state. Undo brings your numbers back.\n"
				+ "[Show the table, Make them add up to 1 and compile]"), messages);
		assertFalse(window.isCompiled());
		assertFalse("closing the message changes nothing", window.getGraphPane().canUndo());
		assertArrayEquals(new float[] {0.9f, 0.1f, 0.9f, 0.9f}, values(wet), 0f);
	}

	@Test
	public void inPortuguese() throws Throwable {
		Locale.setDefault(new Locale("pt", "BR"));
		compile();
		String message = messages.get(0);
		assertTrue(message, message.startsWith("Rede não compilada: uma coluna não soma 1\nNa tabela de Wet, a coluna Rain = no soma 1,8.\n\n"));
	}

	private String secondParagraph() {
		String text = messages.remove(0).split("\n\n")[1];
		return text.substring(0, text.indexOf('\n'));
	}

	@Test
	public void wordsForOneColumnAndForSeveral() throws Throwable {
		values(wet, 0f, 0f, 0f, 0f);
		compile();
		assertEquals("Type the numbers in the table. Or UnBBayes can give every state the same probability. Undo brings the zeros back.",
				secondParagraph());
		values(wet, 0.9f, 0.1f, 1.2f, -0.2f);
		press();
		assertEquals("Correct it in the table.", secondParagraph());
		values(rain, 0.4f, 0.4f);
		press();
		assertEquals("Correct the numbers in the tables.", secondParagraph());
	}

	/** The node that the program adds for a likelihood of 3 : 1 has no table that the user could correct. */
	@Test
	public void compilesAgainAfterALikelihood() throws Throwable {
		values(wet, 0.9f, 0.1f, 0.2f, 0.8f);
		compile();
		EdtTestSupport.runOnEdt(() -> {
			wet.addLikeliHood(new float[] {3, 1});
			window.getController().getInferenceAlgorithm().propagate();
			assertEquals(3, net.getNodeCount());
			assertTrue(window.getController().compileNetwork());
		});
		assertEquals(Arrays.asList(), messages);
		assertEquals(2, net.getNodeCount());
	}

	@Test
	public void onlyTheMarkedColumnsChange() throws Throwable {
		values(wet, 0.9f, 0.0995f, 0.9f, 0.9f);
		compile();
		EdtTestSupport.runOnEdt(() -> {
			try {
				new unbbayes.prs.bn.JunctionTreeAlgorithm(net).run();
			} catch (unbbayes.prs.bn.TablesRefusedException e) {
				window.getGraphPane().makeColumnsAddUpTo1(e.getColumns());
			}
			assertArrayEquals(new float[] {0.9f, 0.0995f, 0.5f, 0.5f}, values(wet), 0f);
		});
	}

	@Test
	public void todaysWindowSelectsNothingBeforeAButtonIsPressed() throws Throwable {
		compile(); // the message is closed without a choice
		assertEquals(1, messages.size());
		EdtTestSupport.runOnEdt(() -> assertNull(window.getGraphPane().getSelected()));
	}

	@Test
	public void theColumnIsShown() throws Throwable {
		answer = 0;
		compile();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(wet, window.getNetWindowEdition().getTableOwner());
			JTable cells = window.getNetWindowEdition().getTable().getTable();
			assertEquals(2, cells.convertColumnIndexToModel(cells.getSelectedColumn()));
			assertFalse(window.isCompiled());
			assertFalse(window.getGraphPane().canUndo());
		});
	}

	@Test
	public void theColumnsAddUpTo1AndTheNetworkIsCompiled() throws Throwable {
		values(rain, 0f, 0f);
		answer = 1;
		compile();
		assertEquals(messages.toString(), 1, messages.size());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.isCompiled());
			assertArrayEquals(new float[] {0.9f, 0.1f, 0.5f, 0.5f}, values(wet), 1e-6f);
			assertEquals(0.7f, wet.getMarginalAt(0), 1e-6f);
			window.changeToPNEditionPane();
			window.getGraphPane().undo();
			assertArrayEquals("one step for both", new float[] {0f, 0f}, values(rain), 0f);
			assertArrayEquals(new float[] {0.9f, 0.1f, 0.9f, 0.9f}, values(wet), 0f);
			assertFalse(window.getGraphPane().canUndo());
			window.getGraphPane().redo();
			assertArrayEquals(new float[] {0.5f, 0.5f}, values(rain), 0f);
		});
	}

	@Test
	public void onlyTheUserCanCorrectANegativeNumber() throws Throwable {
		values(wet, 0.9f, 0.9f, 1.2f, -0.2f);
		answer = 0;
		compile();
		assertEquals(Arrays.asList("Not compiled: a table needs correcting\n"
				+ "In the table of Wet, the column Rain = no has a negative number. In all, 2 columns in this table are marked.\n\n"
				+ "Correct the numbers in the table.\n[Show the table]"), messages);
		assertArrayEquals(new float[] {0.9f, 0.9f, 1.2f, -0.2f}, values(wet), 0f);
	}

	/** In the new window there is no message: the table opens, and a line above the canvas has the way out (#2987). */
	@Test
	public void theNewWindowHasALineAboveTheCanvas() throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			values(rain, 0f, 0f);
			compile();
			assertEquals("no message", 0, messages.size());
			EdtTestSupport.runOnEdt(() -> {
				assertEquals("Not compiled: 2 columns in 2 tables don't add up to 1",
						((JTextComponent) inLine("modelRefusalText")).getText().trim());
				JButton out = (JButton) inLine("modelRefusalButton");
				assertEquals("Make them add up to 1 and compile", out.getText());
				assertFalse("never the default", out.isDefaultCapable());
				out.doClick(0);
			});
			CompilationThread.t.join(60000);
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				assertTrue(window.isCompiled());
				assertNull("the line is gone", inLine("modelRefusalText"));
			});
		} finally {
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
		}
	}

	@Test
	public void theLineGoesWithTheNextChangeAndWithEsc() throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			values(wet, 0.9f, 0.9f, 1.2f, -0.2f);
			compile();
			EdtTestSupport.runOnEdt(() -> {
				assertEquals("Not compiled: a table needs correcting",
						((JTextComponent) inLine("modelRefusalText")).getText().trim());
				assertNull("only the user can correct it", inLine("modelRefusalButton"));
				window.getTable().getTable().setValueAt("0.1", 1, 1);
			});
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> assertNull(inLine("modelRefusalText")));
			press();
			EdtTestSupport.runOnEdt(() -> {
				assertNotNull(inLine("modelRefusalText"));
				ModelTableDock dock = window.getNetWindowEdition().getTableDock();
				dock.getActionMap().get("closeTable").actionPerformed(null);
				assertNull("Esc takes the line first", inLine("modelRefusalText"));
				assertTrue("and leaves the table", dock.isOpen());
			});
		} finally {
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
		}
	}

	/** The button repairs what is wrong when it is pressed, not what was wrong when the compilation was refused. */
	@Test
	public void theButtonAfterUndoDividesByTheTotalThatIsThereNow() throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			values(wet, 0.9f, 0.1f, 0.9f, 0.4f);
			compile();
			EdtTestSupport.runOnEdt(() -> window.getTable().getTable().setValueAt("0.9", 1, 2));
			EdtTestSupport.settle();
			press();
			EdtTestSupport.runOnEdt(() -> {
				JButton out = (JButton) inLine("modelRefusalButton");
				window.getGraphPane().undo();
				assertEquals(0.4f, values(wet)[3], 0);
				out.doClick(0); // before the line had time to go
			});
			CompilationThread.t.join(60000);
			EdtTestSupport.settle();
			assertArrayEquals(new float[] {0.9f, 0.1f, 0.9f / 1.3f, 0.4f / 1.3f}, values(wet), 1e-6f);
		} finally {
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
		}
	}

	@Test
	public void theLineGoesAfterUndoAndAfterItsNodeIsDeleted() throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			values(wet, 0.9f, 0.1f, 0.9f, 0.4f);
			compile();
			EdtTestSupport.runOnEdt(() -> window.getTable().getTable().setValueAt("0.9", 1, 2));
			EdtTestSupport.settle();
			press();
			EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
			afterALook();
			EdtTestSupport.runOnEdt(() -> assertNull("after Undo", inLine("modelRefusalText")));
			press();
			EdtTestSupport.runOnEdt(() -> {
				assertNotNull(inLine("modelRefusalText"));
				window.getGraphPane().selectNode(wet);
				window.getGraphPane().deleteSelection();
			});
			afterALook();
			EdtTestSupport.runOnEdt(() -> assertNull("its node is gone", inLine("modelRefusalText")));
		} finally {
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
		}
	}

	/** Waits until the line has looked at the network again. */
	private static void afterALook() throws Throwable {
		Thread.sleep(700);
		EdtTestSupport.settle();
	}

	/** The line's × takes it away, and so does Esc after the table was closed. */
	@Test
	public void theLineHasItsOwnCloseAndEscWorksWithTheTableClosed() throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			values(wet, 0.9f, 0.1f, 0.9f, 0.4f);
			compile();
			EdtTestSupport.runOnEdt(() -> {
				ModelTableDock dock = window.getNetWindowEdition().getTableDock();
				assertFalse("the line has the only way out", named(dock, "modelTableRepair").isVisible());
				((AbstractButton) inLine("modelRefusalClose")).doClick(0);
				assertNull(inLine("modelRefusalText"));
				assertTrue("back when the line is gone", named(dock, "modelTableRepair").isVisible());
			});
			press();
			EdtTestSupport.runOnEdt(() -> {
				ModelTableDock dock = window.getNetWindowEdition().getTableDock();
				((AbstractButton) named(dock, "modelTableClose")).doClick(0);
				assertTrue(dock.getActionMap().get("closeTable").isEnabled());
				dock.getActionMap().get("closeTable").actionPerformed(null);
				assertNull(inLine("modelRefusalText"));
			});
		} finally {
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
		}
	}

	/** @return the part of the line above the canvas with this name, or null while the line isn't there */
	private Component inLine(String name) {
		UpdateLine line = window.getNetWindowEdition().getTableDock().getRefusalLine();
		Component in = line.isVisible() ? named(line, name) : null;
		return in != null && in.isVisible() ? in : null;
	}

	private static Component named(Component in, String name) {
		if (name.equals(in.getName())) {
			return in;
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				Component found = named(child, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
