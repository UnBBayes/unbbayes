package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The row with Model, Beliefs, More and See beliefs in the new window of Core 5.0 (#2985). */
public class ModelHeaderTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private String styleBefore;
	private LookAndFeel lookBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
	}

	@After
	public void tearDown() throws Throwable {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		close();
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(null);
			UIManager.setLookAndFeel(lookBefore);
		});
	}

	private void close() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
	}

	private void open(String style, FlatLaf look, ProbabilisticNetwork network) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow(network);
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}

	private static ProbabilisticNetwork empty() {
		return new ProbabilisticNetwork("New");
	}

	private void click(Component to, int x, int y) {
		for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
			to.dispatchEvent(new MouseEvent(to, id, System.currentTimeMillis(),
					id == MouseEvent.MOUSE_PRESSED ? java.awt.event.InputEvent.BUTTON1_DOWN_MASK : 0, x, y, 1, false, MouseEvent.BUTTON1));
		}
	}

	private boolean isPortuguese() {
		return Locale.getDefault().getLanguage().equals("pt");
	}

	private ModelHeader header() {
		return window.getNetWindowEdition().getModelHeader();
	}

	private <T extends Component> T find(java.awt.Container in, String name, Class<T> type) {
		for (Component each : in.getComponents()) {
			if (name.equals(each.getName())) {
				return type.cast(each);
			}
			T inside = each instanceof java.awt.Container ? find((java.awt.Container) each, name, type) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	private javax.swing.JPopupMenu more() {
		return header().menu(window.getNetWindowEdition(), window,
				unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	private static ProbabilisticNetwork asia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(ModelHeaderTest.class.getResource("/testCases/asia.net").toURI()));
	}

	private void waitForBeliefs() throws Throwable {
		boolean[] done = new boolean[1];
		for (int i = 0; i < 200 && !done[0]; i++) {
			Thread.sleep(50);
			EdtTestSupport.runOnEdt(() -> done[0] = window.isCompiled() && !window.isCompiling());
		}
		assertTrue("compiled", done[0]);
	}

	@Test
	public void bothWaysShowTheBeliefs() throws Throwable {
		for (String way : new String[] {"seeBeliefs", "viewBeliefs"}) {
			open("new", new FlatLightLaf(), asia());
			EdtTestSupport.runOnEdt(() -> {
				javax.swing.AbstractButton button = find(header(), way, javax.swing.AbstractButton.class);
				assertTrue(button.isEnabled());
				button.doClick(0);
			});
			waitForBeliefs();
			EdtTestSupport.runOnEdt(() -> {
				window.changeToPNEditionPane();
				assertTrue("back in Model", find(header(), "viewModel", javax.swing.AbstractButton.class).isSelected());
				assertTrue(find(header(), "seeBeliefs", JButton.class).isEnabled());
			});
			close();
		}
	}

	@Test
	public void anEmptyNetworkHasNoBeliefs() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(find(header(), "seeBeliefs", JButton.class).isEnabled());
			assertFalse(find(header(), "viewBeliefs", javax.swing.AbstractButton.class).isEnabled());
			String why = isPortuguese() ? "Adicione um nó antes." : "Add a node first.";
			assertEquals(why, find(header(), "seeBeliefs", JButton.class).getToolTipText());
			assertEquals(why, find(header(), "viewBeliefs", javax.swing.AbstractButton.class).getToolTipText());
			window.getNetWindowEdition().setEditingEnabled(false);
			assertFalse(find(header(), "modelMore", JButton.class).isEnabled());
			window.getNetWindowEdition().setEditingEnabled(true);
			assertTrue(find(header(), "modelMore", JButton.class).isEnabled());
			assertFalse("still none", find(header(), "seeBeliefs", JButton.class).isEnabled());
		});
	}

	@Test
	public void theHintSaysWhatSeeBeliefsDoesOnceThereIsANode() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> {
			find(window.getNetWindowEdition(), GraphAction.CREATE_PROBABILISTIC_NODE.name(), WordTool.class).doClick(0);
			click(window.getGraphPane(), 200, 100);
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			JButton see = find(header(), "seeBeliefs", JButton.class);
			assertTrue(see.isEnabled());
			assertEquals(isPortuguese() ? "Compilar a rede e mostrar suas crenças" : "Compile the network and show its beliefs",
					see.getToolTipText());
		});
	}

	/** Swing closes the menu at the press; the release of the same click must not open it again. */
	@Test
	public void aSecondClickClosesTheMenu() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		java.awt.Point[] place = {null, frame.getLocationOnScreen()};
		for (int i = 0; i < 50 && !place[1].equals(place[0]); i++) { // a window that still moves closes its menus
			Thread.sleep(100);
			place[0] = place[1];
			place[1] = frame.getLocationOnScreen();
		}
		for (String name : new String[] {"modelMore", GraphAction.ADD_PLUGIN_NODE.name()}) {
			javax.swing.AbstractButton button = find(window.getNetWindowEdition(), name, javax.swing.AbstractButton.class);
			for (int click = 1; click <= 4; click++) {
				boolean open = click % 2 == 1;
				long when = 1000 * click;
				for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
					// through the queue, as real ones, because Swing's menus ask it for the event
					java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(button, id, when,
							id == MouseEvent.MOUSE_PRESSED ? java.awt.event.InputEvent.BUTTON1_DOWN_MASK : 0, 5, 5, 1, false,
							MouseEvent.BUTTON1));
				}
				EdtTestSupport.settle();
				EdtTestSupport.runOnEdt(() -> {
					assertEquals(name + ", " + when, open, javax.swing.MenuSelectionManager.defaultManager().getSelectedPath().length > 0);
					if (name.equals("modelMore")) {
						assertEquals("outlined while the menu is open", open, button.getClientProperty("FlatLaf.style") != null);
					}
				});
			}
		}
	}

	@Test
	public void moreHasWhatTheIconsDid() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		EdtTestSupport.runOnEdt(() -> {
			StringBuilder names = new StringBuilder();
			for (Component each : more().getComponents()) {
				names.append(each instanceof javax.swing.JMenuItem ? each.getName() : "-").append(' ');
			}
			assertEquals("moreAccuracy moreGroups moreFilter moreCanvasSize moreOpenCopy - filePrint filePicture - moreOptions ", names.toString());
			window.getNetWindowEdition().getBtnHierarchy().setVisible(false); // as Naive Bayes does
			assertFalse(find(more(), "moreGroups", javax.swing.JMenuItem.class).isVisible());
			assertTrue(find(more(), "filePrint", javax.swing.JMenuItem.class).isEnabled());

			find(more(), "moreFilter", javax.swing.JMenuItem.class).doClick(0);
			assertTrue("the filter's window is open", window.getGraphPane().getSearchPopup().isVisible());
			assertEquals(Boolean.TRUE, window.getGraphPane().isFilterNodeFunctionality());
			window.getNetWindowEdition().checkIfFilterIsOn();
		});
		EdtTestSupport.settle(); // the event of the window that closes
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(window.getNetWindowEdition().getBtnFilterNodes().isSelected());
		});
	}

	@Test
	public void moreOpensTheNewOptions() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		boolean[] seen = new boolean[1];
		EdtTestSupport.runOnEdt(() -> {
			javax.swing.SwingUtilities.invokeLater(() -> { // the dialog waits for an answer, so this runs while it is open
				for (java.awt.Window each : java.awt.Window.getWindows()) {
					if (each instanceof OptionsDialog && each.isShowing()) {
						seen[0] = true;
						each.dispose();
					}
				}
			});
			find(more(), "moreOptions", javax.swing.JMenuItem.class).doClick(0);
		});
		assertTrue("the dialog of the new window", seen[0]);
		EdtTestSupport.runOnEdt(() -> {
			window.getNetWindowEdition().getBtnGlobalOption().setVisible(false); // as a plug-in can do
			assertNull(find(more(), "moreOptions", javax.swing.JMenuItem.class));
		});
	}

	@Test
	public void moreOpensACopy() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		EdtTestSupport.runOnEdt(() -> {
			int before = frame.getDesktop().getAllFrames().length;
			javax.swing.JMenuItem copy = find(more(), "moreOpenCopy", javax.swing.JMenuItem.class);
			assertEquals(isPortuguese() ? "Abrir uma cópia" : "Open a copy", copy.getText());
			assertTrue(copy.isEnabled());
			copy.doClick(0);
			assertEquals(before + 1, frame.getDesktop().getAllFrames().length);
		});
	}

	/** As OOBN's window does: a pane of its own, the canvas put there by the window, a button of its own, and no Compile. */
	@Test
	public void aPlugInsWindowKeepsTheToolsAndItsButton() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		PNEditionPane[] made = new PNEditionPane[1];
		JButton own = new JButton("Type");
		int[] pressed = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			PNEditionPane pane = new PNEditionPane(window, window.getController());
			made[0] = pane;
			pane.getTbEdition().getBtnAddDecisionNode().setVisible(false);
			pane.getBtnCompile().setVisible(false);
			own.addActionListener(e -> pressed[0]++);
			own.setText(null);
			own.setToolTipText("Type of the node");
			pane.getTbEdition().add(own);
			pane.getCenterPanel().setBottomComponent(window.getJspGraph());
			window.getContentPane().add(pane, "plug-in");
			((java.awt.CardLayout) window.getContentPane().getLayout()).show(window.getContentPane(), "plug-in");
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			PNEditionPane pane = made[0];
			ModelTools tools = pane.getModelTools();
			assertTrue("the tools", tools.isShowing() && tools.getHeight() > 0);
			assertTrue("the canvas", window.getJspGraph().isShowing() && pane.hasCanvas(window.getJspGraph()));
			assertEquals("the canvas is under them", tools.getY() + tools.getHeight(),
					SwingUtilities.convertPoint(window.getJspGraph(), 0, 0, tools.getParent()).y);
			assertTrue("its button", own.isShowing() && own.getWidth() > 0);
			assertTrue("before Delete", own.getLocationOnScreen().x < find(tools, "toolDelete", WordTool.class).getLocationOnScreen().x);
			assertEquals("for screen readers", "Type of the node", own.getAccessibleContext().getAccessibleName());
			assertEquals("OOBN's menu opens at its button", 0, own.getX());
			own.doClick(0);
			assertEquals(1, pressed[0]);
			assertFalse(find(tools, GraphAction.CREATE_DECISION_NODE.name(), WordTool.class).isVisible());
			assertFalse("nothing to compile", find(pane.getModelHeader(), "seeBeliefs", JButton.class).isVisible());
			assertFalse(find(pane.getModelHeader(), "viewBeliefs", javax.swing.AbstractButton.class).isShowing());

			pane.setEditingEnabled(false);
			assertFalse("off while the network compiles", own.isEnabled());
			pane.setEditingEnabled(true);
			assertTrue(own.isEnabled());
			assertTrue(find(tools, GraphAction.CREATE_EDGE.name(), WordTool.class).isEnabled());

			pane.getCenterPanel().setBottomComponent(window.getJspGraph()); // once more, as data mining does
			assertTrue(tools.isShowing() && pane.hasCanvas(window.getJspGraph()));
			pane.getTbEdition().remove(own);
			assertNull(own.getParent());
		});
	}

	@Test
	public void theClassicWindowDoesNotChange() throws Throwable {
		open("classic", new FlatLightLaf(), asia());
		EdtTestSupport.runOnEdt(() -> {
			PNEditionPane pane = window.getNetWindowEdition();
			assertNull(pane.getModelHeader());
			for (Component icon : new Component[] {pane.getBtnCompile(), pane.getBtnEvaluate(), pane.getBtnHierarchy(),
					pane.getBtnGlobalOption(), pane.getBtnFilterNodes(), pane.getBtnResizeCanvas(), pane.getBtnSearchNode()}) {
				assertTrue(javax.swing.SwingUtilities.isDescendingFrom(icon, pane));
			}
		});
	}

	/** Not a check: pictures for the pull request. */
	@Test
	public void pictures() throws Throwable {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", look, asia());
			String end = (look.isDark() ? "-dark-" : "-light-") + Locale.getDefault().getLanguage();
			EdtTestSupport.runOnEdt(() -> frame.setSize(1280, 800));
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				window.setSize(frame.getContentPane().getSize());
				frame.validate();
				picture("header" + end);
			});
			close();
		}
	}

	private void picture(String name) throws Exception {
		BufferedImage image = new BufferedImage(frame.getContentPane().getWidth() * 2, frame.getContentPane().getHeight() * 2,
				BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		JButton button = find(header(), "modelMore", JButton.class);
		button.doClick(0);
		javax.swing.JPopupMenu menu = (javax.swing.JPopupMenu) javax.swing.MenuSelectionManager.defaultManager().getSelectedPath()[0];
		frame.getContentPane().printAll(g);
		java.awt.Point corner = javax.swing.SwingUtilities.convertPoint(button, button.getWidth() - menu.getWidth(), button.getHeight(),
				frame.getContentPane());
		g.translate(corner.x, corner.y);
		menu.printAll(g);
		menu.setVisible(false);
		g.dispose();
		File pictures = new File("target/screenshots");
		pictures.mkdirs();
		ImageIO.write(image, "png", new File(pictures, name + ".png"));
	}
}
