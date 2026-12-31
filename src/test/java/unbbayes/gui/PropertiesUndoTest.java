package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;
import javax.swing.JTextArea;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** <i>Properties</i> is one step of Undo, and Cancel changes nothing (#4973). */
public class PropertiesUndoTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(GuiResources.class.getName());

	@Rule
	public final Style style = new Style();

	/** Needs a display, and leaves the window style as it was. */
	static final class Style extends org.junit.rules.ExternalResource {
		private String before;

		@Override
		protected void before() {
			Assume.assumeFalse("needs a display", java.awt.GraphicsEnvironment.isHeadless());
			before = System.getProperty(WindowStyle.PROPERTY);
		}

		@Override
		protected void after() {
			if (before == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, before);
			}
		}
	}

	@Test
	public void aSavedAndReopenedFileHasThePhrasesOnTheScreenAfterUndoAndRedo() throws Throwable {
		inAsia("classic", (window, net) -> {
			ProbabilisticNode node = (ProbabilisticNode) net.getNodes().get(0);
			node.setInformationType(Node.EXPLANATION_TYPE); // only these have their phrases saved
			ExplanationProperties properties = open(window, net, node);
			all(properties, JTextArea.class).forEach(area -> area.setText("Because"));
			button(properties, WORDS.getString("phraseKindTrigger"), null).doClick(0);
			button(properties, "OK", null).doClick(0);
			assertTrue(phrases(node).contains("Because"));
			window.getGraphPane().undo();
			assertEquals(phrases(node), phrases(reopened(net, node.getName())));
			window.getGraphPane().redo();
			assertEquals(phrases(node), phrases(reopened(net, node.getName())));
		});
	}

	@Test
	public void propertiesInTheClassicWindowAreOneStep() throws Throwable {
		inAsia("classic", (window, net) -> {
			ProbabilisticNode node = (ProbabilisticNode) net.getNodes().get(0);
			oneStep(window, net, () -> {
				ExplanationProperties properties = open(window, net, node);
				all(properties, JTextArea.class).forEach(area -> area.setText("Because"));
				button(properties, WORDS.getString("phraseKindTrigger"), null).doClick(0);
				button(properties, "OK", null).doClick(0);
			});
		});
	}

	@Test
	public void explanationPhrasesAreOneStepAndLeaveTheNotes() throws Throwable {
		inAsia("new", (window, net) -> {
			ProbabilisticNode node = (ProbabilisticNode) net.getNodes().get(0);
			node.setInformationType(Node.EXPLANATION_TYPE);
			ExplanationProperties stale = open(window, net, node);
			node.setExplanationDescription("Written in Notes while the window is open");
			button(stale, "OK", null).doClick(0);
			assertEquals("Written in Notes while the window is open", node.getExplanationDescription());

			oneStep(window, net, () -> {
				ExplanationProperties phrases = open(window, net, node);
				assertEquals("the phrase alone", 1, all(phrases, JTextArea.class).size());
				all(phrases, JTextArea.class).get(0).setText("Because");
				button(phrases, WORDS.getString("phraseKindTrigger"), null).doClick(0);
				button(phrases, "OK", null).doClick(0);
			});
		});
	}

	@Test
	public void aPhraseFieldLeftUntypedIsNoStep() throws Throwable {
		inAsia("classic", (window, net) -> {
			ExplanationProperties properties = open(window, net, (ProbabilisticNode) net.getNodes().get(0));
			all(properties, JTextArea.class).forEach(area -> {
				java.awt.event.FocusEvent left = new java.awt.event.FocusEvent(area, java.awt.event.FocusEvent.FOCUS_LOST);
				for (java.awt.event.FocusListener listener : area.getFocusListeners()) {
					if (!listener.getClass().getName().startsWith("javax.swing")) {
						listener.focusLost(left);
					}
				}
			});
			button(properties, "OK", null).doClick(0);
			assertFalse(window.getGraphPane().canUndo());
		});
	}

	@Test
	public void cancelAndClosingLeaveNoStepAndNoChange() throws Throwable {
		for (String windowStyle : new String[] { "classic", "new" }) {
			inAsia(windowStyle, (window, net) -> {
				ProbabilisticNode node = (ProbabilisticNode) net.getNodes().get(0);
				String before = picture(net);
				for (int way = 0; way < 3; way++) {
					ExplanationProperties properties = open(window, net, node);
					assertTrue("nothing else can change the node meanwhile", properties.isModal());
					all(properties, JTextArea.class).forEach(area -> area.setText("Never mind"));
					button(properties, WORDS.getString("phraseKindTrigger"), null).doClick(0); // writes the phrase to the node at once
					assertNotEquals(before, picture(net));
					if (way == 0) {
						button(properties, WORDS.getString("cancelLabel"), null).doClick(0);
					} else if (way == 2) { // Esc
						properties.getRootPane()
								.getActionForKeyStroke(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0))
								.actionPerformed(new java.awt.event.ActionEvent(properties, 0, "esc"));
					} else {
						properties.dispatchEvent(new java.awt.event.WindowEvent(properties, java.awt.event.WindowEvent.WINDOW_CLOSING));
					}
					assertEquals(before, picture(net));
					assertFalse(window.getGraphPane().canUndo());
				}
			});
		}
	}

	/** The window can't be resized, so each kind of evidence must fit, also the longer Portuguese words, on both windows (#5029). */
	@Test
	public void noKindOfEvidenceIsCut() throws Throwable {
		java.util.ResourceBundle portuguese = java.util.ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(),
				new java.util.Locale("pt"));
		for (String windowStyle : new String[] { "classic", "new" }) {
			inAsia(windowStyle, (window, net) -> {
				ExplanationProperties properties = open(window, net, (ProbabilisticNode) net.getNodes().get(0));
				for (javax.swing.JTabbedPane tabs : all(properties, javax.swing.JTabbedPane.class)) {
					tabs.setSelectedIndex(1);
				}
				for (String kind : new String[] { "Trigger", "Essential", "Complementary", "Excluding", "None" }) {
					button(properties, WORDS.getString("phraseKind" + kind), null).setText(portuguese.getString("phraseKind" + kind));
				}
				properties.fitKindsOfEvidence(); // the program does it with the words of its own language
				properties.addNotify();
				properties.validate();
				for (javax.swing.JRadioButton radio : all(properties, javax.swing.JRadioButton.class)) {
					assertTrue(radio.getText() + " in " + windowStyle + ": " + radio.getWidth() + " of " + radio.getPreferredSize().width,
							radio.getWidth() >= radio.getPreferredSize().width + 8); // room for wider window borders and fonts
				}
				properties.dispose();
			});
		}
	}

	private interface Change {
		void run() throws Exception;
	}

	/** Does this, takes all of it back with one <i>Undo</i> and does it again with one <i>Redo</i>. */
	private static void oneStep(NetworkWindow window, ProbabilisticNetwork net, Change change) throws Exception {
		GraphPane pane = window.getGraphPane();
		String before = picture(net);
		change.run();
		String after = picture(net);
		assertNotEquals(before, after);
		assertTrue("a step", pane.canUndo());
		pane.undo();
		assertEquals(before, picture(net));
		pane.redo();
		assertEquals(after, picture(net));
	}

	private static ExplanationProperties open(NetworkWindow window, ProbabilisticNetwork net, ProbabilisticNode node) {
		ExplanationProperties properties = new ExplanationProperties(window, net);
		properties.setProbabilisticNode(node);
		return properties;
	}

	private static String phrases(ProbabilisticNode node) {
		StringBuilder phrases = new StringBuilder(String.valueOf(node.getExplanationDescription()));
		if (node.getPhrasesMap() != null) {
			List<String> keys = new ArrayList<String>();
			node.getPhrasesMap().getKeys().forEach(keys::add);
			java.util.Collections.sort(keys);
			for (String key : keys) {
				phrases.append('|').append(key).append('=').append(node.getPhrasesMap().get(key).getEvidenceType())
						.append(node.getPhrasesMap().get(key).getPhrase());
			}
		}
		return phrases.toString();
	}

	private static ProbabilisticNode reopened(ProbabilisticNetwork net, String name) throws Exception {
		java.io.File file = java.io.File.createTempFile("phrases", ".net");
		file.deleteOnExit();
		new unbbayes.io.NetIO().save(file, net);
		return (ProbabilisticNode) ((ProbabilisticNetwork) new unbbayes.io.NetIO().load(file)).getNode(name);
	}

	private static String picture(ProbabilisticNetwork net) {
		StringBuilder picture = new StringBuilder();
		for (Node node : net.getNodes()) {
			picture.append('\n').append(node.getDescription()).append('|').append(node.getInformationType()).append('|')
					.append(node.getExplanationDescription());
			ProbabilisticNode probabilistic = (ProbabilisticNode) node;
			if (probabilistic.getPhrasesMap() != null) {
				for (String key : probabilistic.getPhrasesMap().getKeys()) {
					picture.append('|').append(key).append('=').append(probabilistic.getPhrasesMap().get(key).getEvidenceType())
							.append(probabilistic.getPhrasesMap().get(key).getPhrase());
				}
			}
		}
		return picture.toString();
	}

	static <T> List<T> all(Container in, Class<T> kind) {
		List<T> found = new ArrayList<T>();
		for (Component each : in.getComponents()) {
			if (kind.isInstance(each)) {
				found.add(kind.cast(each));
			}
			if (each instanceof Container) {
				found.addAll(all((Container) each, kind));
			}
		}
		return found;
	}

	static AbstractButton button(Container in, String text, String tip) {
		for (AbstractButton button : all(in, AbstractButton.class)) {
			if (text != null && text.equals(button.getText()) || tip != null && tip.equals(button.getToolTipText())) {
				return button;
			}
		}
		throw new AssertionError("no button " + text + " " + tip);
	}

	interface InWindow {
		void run(NetworkWindow window, ProbabilisticNetwork net) throws Exception;
	}

	/** Shows asia.net in a window of this style, does this on the interface thread, and closes. */
	static void inAsia(String windowStyle, InWindow what) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, windowStyle);
		UnBBayesFrame[] frame = new UnBBayesFrame[1];
		NetworkWindow[] window = new NetworkWindow[1];
		ProbabilisticNetwork[] net = new ProbabilisticNetwork[1];
		EdtTestSupport.runOnEdt(() -> {
			frame[0] = new unbbayes.controller.MainController().getScreen();
			frame[0].setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
			net[0] = (ProbabilisticNetwork) new unbbayes.io.NetIO().load(new java.io.File("examples/bn/net/asia.net"));
			window[0] = new NetworkWindow(net[0]);
			frame[0].addWindow(window[0]);
			frame[0].setVisible(true);
			window[0].setVisible(true);
			frame[0].validate();
		});
		try {
			EdtTestSupport.settle();
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> what.run(window[0], net[0]));
		} finally {
			EdtTestSupport.runOnEdt(() -> frame[0].dispose());
		}
	}
}
