import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import unbbayes.draw.UShape;
import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.ViewSwitch;
import unbbayes.prs.Node;

/**
 * Scenario for the tutorial "Build a network with a number in it" (docs/tutorials/numeric-nodes.md, #3600): an empty network, then the
 * nodes Load, Faulty, Temperature and Alarm through the same buttons and fields as a reader, compiled, and with the alarm on. Each step
 * prints what the window says, to compare with the page; a part that isn't found ends the program with status 1.
 * <p>
 * It builds the network from an empty one, so it doesn't use the second argument, the network file.
 */
public final class NumericNodesTutorial {

	private static final boolean PT = "pt".equals(Locale.getDefault().getLanguage());

	private static final String LOAD = PT ? "Carga" : "Load";
	private static final String FAULTY = PT ? "Defeito" : "Faulty";
	private static final String TEMPERATURE = PT ? "Temperatura" : "Temperature";
	private static final String ALARM = PT ? "Alarme" : "Alarm";

	private static UnBBayesFrame frame;
	private static NetworkWindow window;

	private NumericNodesTutorial() {
	}

	/**
	 * @param args the output folder
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		System.setProperty("unbbayes.numeric.edit", "true"); // until the start-up setting is gone (#2804)
		File out = new File(args[0]);
		frame = Shots.start();

		// 1. An empty network, and Load
		Shots.onEdt(() -> Dialogs.menuItem(frame, "BN").doClick());
		Shots.settle();
		Shots.onEdt(() -> window = (NetworkWindow) frame.getSelectedWindow());
		Shots.onEdt(() -> {
			try {
				window.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new IllegalStateException(e);
			}
		});
		Shots.settle();
		insert(LOAD, 430, 60);
		makeNumber();
		say("starting", "distributionTitle", "distributionSentence");
		type("UNIT", "kW");
		type("FIRST", "60");
		type("SECOND", "15");
		say("Load", "distributionTitle", "distributionSentence");
		Shots.shoot(frame, out, "01-load.png");

		// 2. Faulty, an ordinary node
		insert(FAULTY, 130, 60);
		cell(0, 0, PT ? "sim" : "yes");
		cell(1, 0, PT ? "n\u00e3o" : "no");
		cell(0, 1, PT ? "0,1" : "0.1");
		cell(1, 1, PT ? "0,9" : "0.9");

		// 3. Temperature, a number below both
		insert(TEMPERATURE, 280, 200);
		makeNumber();
		type("HIGHEST", "200");
		type("UNIT", "\u00b0C");
		System.out.println("moved to " + text("FIRST") + " and " + text("SECOND"));
		arc(FAULTY, TEMPERATURE);
		arc(LOAD, TEMPERATURE);
		select(TEMPERATURE);
		say("two arcs", "distributionHint");

		// 4. A line for the faulty machine
		press("addCase");
		say("new line", "lineWhen", "lineUsed", "lineUsed1");
		Shots.onEdt(() -> window.getNetWindowEdition().getCenterPanel().setDividerLocation(250)); // as a reader drags it, to see the links
		type("FIRST", "95");
		type("SECOND", "10");

		// 5. A formula, and a mistake in it
		type("FIRST1", "40 + 0.5 * " + LOAD);
		type("SECOND1", "5");
		say("formula", "distributionTitle", "distributionHint");
		Shots.shoot(frame, out, "02-temperature.png");
		type("FIRST1", "40 + 0.5 * " + (PT ? "Crga" : "Laod"));
		say("mistake", "distributionTitle", "distributionCorrect", "distributionSentence");
		Shots.shoot(frame, out, "03-mistake.png");
		save(out);
		press("distributionCorrect");
		say("corrected", "FIRST1", "distributionTitle");
		say("cases", "allCases");

		// 6. As text
		press("asText");
		say("text", "TEXT");
		press("asLines");

		// 7. The alarm
		insert(ALARM, 600, 200);
		arc(TEMPERATURE, ALARM);
		select(ALARM);
		say("alarm, new", "distributionTitle", "distributionSentence", "chance0.0", "chance0.1", "stateName0", "stateName1");
		type("stateName0", PT ? "ligado" : "on");
		type("stateName1", PT ? "desligado" : "off");
		press("addLimit");
		say("limit, new", "limit0");
		type("limit0", "90");
		type("chance0.0", "0");
		type("chance1.0", "100");
		say("alarm", "distributionTitle", "distributionSentence", "limit0", "chance0.0", "chance0.1", "chance1.0", "chance1.1");
		Shots.shoot(frame, out, "04-alarm.png");

		// the tab with the steps, and all cases
		select(TEMPERATURE);
		Shots.onEdt(() -> {
			JTabbedPane tabs = Dialogs.component(window.getNetWindowEdition(), JTabbedPane.class);
			tabs.setSelectedIndex(1);
		});
		say("accuracy", "accuracyTitle", "steps", "accuracySentence");
		Shots.shoot(frame, out, "05-accuracy.png");

		// 8. Compile, then the alarm is on
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		beliefs("compiled");
		Shots.shoot(frame, out, "06-compiled.png");
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(node(ALARM), PT ? "ligado" : "on"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.settle();
		beliefs("alarm on");
		Shots.shoot(frame, out, "07-alarm-on.png");

		// Undo takes the alarm back. Then the small window: Temperature is 88, and the load is 60
		Shots.onEdt(() -> window.getGraphPane().undo());
		Shots.settle();
		beliefs("undone");
		open(TEMPERATURE);
		say("Temperature", "knownSentence", "knownLimit", "knownChanceIs", "knownCloseTitle", "knownCloseWhy");
		press("knownValueChoice");
		type("knownIs", "88");
		beliefs("88 degrees");
		say("88 degrees", "knownSentence");
		Shots.shoot(frame, out, "09-88-degrees.png");
		open(LOAD);
		press("knownValueChoice");
		type("knownIs", "60");
		beliefs("88 degrees and 60 kW");
		say("88 degrees and 60 kW", "knownSentence");
		Shots.shoot(frame, out, "10-88-degrees-60-kw.png");
		Shots.quit();
	}

	/** Saving with the mistake: the question names what the file gets. */
	private static void save(File out) throws Exception {
		Dialogs.clickLater(Dialogs.menuItem(frame, "Save as...", "Salvar como..."));
		JDialog question = Dialogs.waitForMessage();
		System.out.println("question: " + question.getTitle());
		Dialogs.shootWithDialog(frame, question, out, "08-save-question.png");
		Dialogs.click(question, "Correct first", "Corrigir antes");
		Shots.settle();
	}

	private static Node node(String name) {
		return window.getNet().getNode(name);
	}

	/** Clicks the button for a new node and then the drawing area, and types the name. */
	private static void insert(String name, int x, int y) throws Exception {
		Shots.onEdt(() -> window.getNetWindowEdition().getTbEdition().getBtnAddProbabilisticNode().doClick());
		Shots.onEdt(() -> mouse(window.getGraphPane(), x, y, MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED));
		Shots.settle();
		Shots.onEdt(() -> {
			JTextField field = window.getNetWindowEdition().getTxtName();
			field.setText(name);
			KeyEvent enter = new KeyEvent(field, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n');
			for (KeyListener each : field.getKeyListeners()) {
				each.keyPressed(enter); // this field doesn't listen to actions
			}
		});
		Shots.settle();
		if (node(name) == null) {
			throw new IllegalStateException("no node " + name);
		}
		Shots.onEdt(window.getGraphPane()::onResizeToFitText); // from the node's menu, so that the picture has the whole name
		Shots.onEdt(() -> { // the drawing area may have scrolled since the click; the cards after Compile must not overlap
			node(name).setPosition(x, y);
			window.getGraphPane().update();
			window.getGraphPane().selectNode(node(name));
			window.getGraphPane().onSelectionChanged();
		});
		Shots.settle();
	}

	/** Double-clicks the card of a number, which opens the small window about it. */
	private static void open(String name) throws Exception {
		Shots.onEdt(() -> {
			UShape card = window.getGraphPane().getNodeUShape(node(name));
			for (int clicks = 1; clicks <= 2; clicks++) {
				for (int each : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED }) {
					card.dispatchEvent(new MouseEvent(card, each, System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK, card.getWidth() / 2, 10,
							clicks, false, MouseEvent.BUTTON1));
				}
			}
		});
		Shots.settle();
	}

	private static void mouse(Component on, int x, int y, int... events) {
		for (int each : events) {
			on.dispatchEvent(new MouseEvent(on, each, System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK, x, y, 1, false,
					MouseEvent.BUTTON1));
		}
	}

	/** Clicks <i>Insert edge</i> and drags from one node to the other. */
	private static void arc(String from, String to) throws Exception {
		Shots.onEdt(() -> {
			if (!window.getNetWindowEdition().getTbEdition().getBtnAddEdge().isSelected()) {
				window.getNetWindowEdition().getTbEdition().getBtnAddEdge().doClick();
			}
		});
		Shots.onEdt(() -> {
			GraphPane pane = window.getGraphPane();
			UShape start = pane.getNodeUShape(node(from));
			Point end = SwingUtilities.convertPoint(pane, center(pane.getNodeUShape(node(to))), start);
			Point middle = new Point(start.getWidth() / 2, start.getHeight() / 2);
			mouse(start, middle.x, middle.y, MouseEvent.MOUSE_PRESSED);
			mouse(start, end.x, end.y, MouseEvent.MOUSE_DRAGGED, MouseEvent.MOUSE_RELEASED);
		});
		Shots.settle();
		if (!node(to).getParents().contains(node(from))) {
			throw new IllegalStateException("no arc from " + from + " to " + to);
		}
		Shots.onEdt(() -> window.getNetWindowEdition().getTbEdition().getBtnResetCursor().doClick());
	}

	private static Point center(Component part) {
		return new Point(part.getX() + part.getWidth() / 2, part.getY() + part.getHeight() / 2);
	}

	private static void select(String name) throws Exception {
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> {
			UShape shape = window.getGraphPane().getNodeUShape(node(name));
			mouse(shape, shape.getWidth() / 2, shape.getHeight() / 2, MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED,
					MouseEvent.MOUSE_CLICKED);
		});
		Shots.settle();
	}

	private static void makeNumber() throws Exception {
		Shots.onEdt(() -> ((ViewSwitch) find("values")).setSelectedIndex(1));
		Shots.settle();
	}

	private static void type(String field, String text) throws Exception {
		Shots.onEdt(() -> {
			JTextField typed = (JTextField) find(field);
			typed.setText(text);
			typed.postActionEvent(); // Enter
		});
		Shots.settle();
	}

	private static void press(String button) throws Exception {
		Shots.onEdt(() -> ((AbstractButton) find(button)).doClick());
		Shots.settle();
	}

	/** Types into a cell of the table of an ordinary node. */
	private static void cell(int row, int column, String text) throws Exception {
		Shots.onEdt(() -> {
			JTable table = Dialogs.component(window.getNetWindowEdition().getCpfPane(), JTable.class);
			table.setValueAt(text, row, column);
		});
		Shots.settle();
	}

	private static void say(String about, String... parts) throws Exception {
		Shots.onEdt(() -> {
			for (String each : parts) {
				System.out.println(about + " | " + each + " = " + text(each));
			}
		});
	}

	private static String text(String name) {
		Component part = find(name);
		return part instanceof JTextComponent ? ((JTextComponent) part).getText()
				: part instanceof JLabel ? ((JLabel) part).getText() : ((AbstractButton) part).getText();
	}

	private static void beliefs(String about) throws Exception {
		Shots.onEdt(() -> {
			Object root = window.getEvidenceTree().getModel().getRoot();
			for (int i = 0; i < window.getEvidenceTree().getModel().getChildCount(root); i++) {
				Object row = window.getEvidenceTree().getModel().getChild(root, i);
				for (int j = 0; j < window.getEvidenceTree().getModel().getChildCount(row); j++) {
					System.out.println(about + " | " + row + " | " + window.getEvidenceTree().getModel().getChild(row, j));
				}
				window.getEvidenceTree().expandRow(i);
			}
		});
	}

	private static Component find(String name) {
		Component found = find(frame.getRootPane(), name);
		if (found == null) {
			throw new IllegalStateException("the window has no " + name);
		}
		return found;
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child : child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
