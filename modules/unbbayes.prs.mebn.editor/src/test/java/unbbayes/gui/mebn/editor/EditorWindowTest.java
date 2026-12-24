package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.FocusTraversalPolicy;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

import javax.swing.AbstractButton;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.KeyStroke;
import javax.swing.LayoutFocusTraversalPolicy;
import javax.swing.LookAndFeel;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.plaf.basic.BasicInternalFrameUI;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.gui.mebn.cpt.CPTFrame;
import unbbayes.gui.mebn.cpt.CPTFrameFactory;
import unbbayes.gui.mebn.cpt.OpenTables;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.TypeContainer;

/**
 * The new editor in a window on the screen (#2877): narrow windows, the order of <b>Tab</b>, and what closing does. The window
 * never takes the keyboard, so the tests ask where the focus would go.
 */
public class EditorWindowTest {

	private static final File STAR_TREK = new File("examples/mebn/StarTrek/StarTrek.ubf");

	private LookAndFeel before;
	private JFrame main;
	private JDesktopPane desktop;
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();
	private MEBNEditorWindow window;
	private MEBNEditor editor;
	/** What the editor asked about, and what the test answers. */
	private final List<String> asked = new ArrayList<>();
	private MEBNEditor.Typed answer;

	@Before
	public void openStarTrek() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(STAR_TREK);
		on(() -> {
			before = UIManager.getLookAndFeel();
			UIManager.setLookAndFeel(new FlatLightLaf()); // the program's own
			main = new JFrame();
			main.setFocusableWindowState(false);
			desktop = new JDesktopPane();
			main.add(desktop);
			main.setSize(1400, 800);
			main.setVisible(true);
			window = new MEBNEditorWindow(starTrek);
			editor = window.getEditor();
			desktop.add(window);
			window.setVisible(true);
			editor.setAskAboutTables(names -> {
				asked.addAll(names);
				return answer;
			});
			return null;
		});
		width(1280);
	}

	@After
	public void close() throws Exception {
		if (main != null) {
			on(() -> {
				if (window != null) {
					window.dispose();
				}
				main.dispose();
				UIManager.setLookAndFeel(before);
				return null;
			});
		}
	}

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static <T> T on(Callable<T> step) throws Exception {
		List<T> result = new ArrayList<>();
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				result.add(step.call());
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		if (failed[0] instanceof Error) {
			throw (Error) failed[0];
		} else if (failed[0] != null) {
			throw (Exception) failed[0];
		}
		SwingUtilities.invokeAndWait(() -> { });
		return result.get(0);
	}

	/** Makes the editor itself this wide, whatever the window's border takes. */
	private void width(int width) throws Exception {
		for (int i = 0; i < 2; i++) { // the border is known only after the first time
			on(() -> {
				window.setBounds(0, 0, width + window.getWidth() - editor.getWidth(), 700);
				main.validate();
				return null;
			});
		}
		assertEquals(width, (int) on(editor::getWidth));
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			if (name.equals(child.getName())) {
				return child;
			}
			Component found = child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private AbstractButton button(String name) {
		return (AbstractButton) find(editor, name);
	}

	private void press(JComponent on, int key) {
		Object name = on.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(key, 0));
		assertNotNull(name);
		if (on.getActionMap().get(name).isEnabled()) {
			on.getActionMap().get(name).actionPerformed(null);
		}
	}

	private ResidentNode resident(String name) {
		for (MFrag mfrag : editor.getModel().getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.getName().equals(name)) {
					return node;
				}
			}
		}
		throw new AssertionError("no resident node " + name);
	}

	private void select(ResidentNode node) {
		editor.getModelTree().getCommands().open(node);
	}

	@Test
	public void detailsAndListOpenWhatDoesNotFit() throws Exception {
		on(() -> {
			assertFalse(button("details").isVisible());
			assertFalse(button("list").isVisible());
			return null;
		});
		width(999);
		on(() -> {
			assertTrue(button("details").isShowing());
			assertFalse("the side bar still fits", button("list").isVisible());
			assertFalse(button("details").isSelected());
			assertFalse(editor.getColumns().isPanelOpen());
			assertTrue("it has its place", button("details").getWidth() > 0);
			assertTrue("right of the views", button("details").getX() > button("viewBeliefs").getParent().getX());
			button("details").doClick();
			assertTrue(editor.getColumns().isPanelOpen());
			assertTrue(button("details").isSelected());
			assertTrue("the focus is in it, so that Esc closes it",
					SwingUtilities.isDescendingFrom(editor.getFocusAskedFor(), find(editor, "inspector")));
			return null;
		});
		on(() -> {
			select(resident("DangerToSelf"));
			return null;
		});
		on(() -> {
			assertTrue("it stays open and follows the selection", editor.getColumns().isPanelOpen());
			assertEquals("DangerToSelf", ((JTextComponent) find(editor, "nodeName")).getText());
			button("details").doClick();
			assertFalse(editor.getColumns().isPanelOpen());
			assertFalse(button("details").isSelected());
			return null;
		});
		width(799);
		on(() -> {
			assertTrue(button("list").isShowing());
			assertTrue("it has its place", button("list").getWidth() > 0);
			assertTrue("left of the views", button("list").getX() < button("viewModel").getParent().getX());
			assertFalse(editor.getColumns().isListOpen());
			button("list").doClick();
			assertTrue(editor.getColumns().isListOpen());
			assertTrue(SwingUtilities.isDescendingFrom(editor.getFocusAskedFor(), editor.getColumns()));
			button("details").doClick();
			assertFalse("one at a time", button("list").isSelected());
			button("viewMap").doClick();
			assertFalse("the map has the whole width", button("list").isVisible() || button("details").isVisible());
			button("viewModel").doClick();
			assertTrue(button("list").isVisible() && button("details").isVisible());
			return null;
		});
		width(1280);
		on(() -> {
			assertFalse(button("list").isVisible() || button("details").isVisible());
			assertTrue("both have room again", editor.getColumns().isListOpen() && editor.getColumns().isPanelOpen());
			return null;
		});
	}

	/**
	 * In Portuguese, whose words are longer, and with fonts as wide as those of Linux, about 14% wider than a Mac's. 640 px is
	 * what text at 200% leaves of a screen of 1280 px.
	 */
	@Test
	public void theHeaderFitsIn640Pixels() throws Exception {
		MEBNEditor narrow = on(() -> {
			MEBNEditor shown = new MEBNEditor(new UbfIO().loadMebn(STAR_TREK), null, new Locale("pt"));
			Component ask = find(shown, "ask");
			int width = ask.getFontMetrics(ask.getFont()).stringWidth("Lista Detalhes Mais Perguntar\u2026");
			widen((Container) find(shown, "editorHeader"), Math.max(1f, 215f / width)); // the same on every computer
			shown.setBounds(0, 0, 640, 600);
			desktop.add(shown);
			main.validate();
			return shown;
		});
		on(() -> {
			narrow.validate();
			return null;
		});
		on(() -> {
			assertTrue(find(narrow, "list").isShowing() && find(narrow, "details").isShowing());
			Component ask = find(narrow, "ask");
			assertEquals("all of its words show", ask.getPreferredSize().width, ask.getWidth());
			assertTrue("in the window: " + ask.getBounds(), ask.getX() + ask.getWidth() <= narrow.getWidth());
			JButton base = (JButton) find(narrow, "knowledgeBase");
			assertTrue("its words don't fit", base.getWidth() < base.getPreferredSize().width);
			assertTrue("a cylinder in their place", ((Header.CutButton) base).isSmall());
			assertEquals("", base.getText());
			assertEquals("no wider than its sign needs", base.getMinimumSize().width, base.getWidth());
			assertEquals("Base: vazia", base.getToolTipText(null));
			assertEquals("Base de conhecimento: vazia", base.getAccessibleContext().getAccessibleName());
			base.setSize(base.getPreferredSize());
			assertEquals("the words are back", "Base: vazia", base.getText());
			assertNull("all words show", base.getToolTipText(null));
			narrow.close();
			desktop.remove(narrow);
			return null;
		});
	}

	private static void widen(Container parent, float factor) {
		for (Component child : parent.getComponents()) {
			child.setFont(child.getFont() == null ? null : child.getFont().deriveFont(AffineTransform.getScaleInstance(factor, 1)));
			if (child instanceof Container) {
				widen((Container) child, factor);
			}
		}
	}

	@Test
	public void enterOnANodeGoesToTheInspector() throws Exception {
		width(900);
		on(() -> {
			press(editor.getCanvas(), KeyEvent.VK_ENTER);
			assertFalse("no node is selected", editor.getColumns().isPanelOpen());
			select(resident("DangerToSelf"));
			return null;
		});
		on(() -> {
			assertFalse(editor.getColumns().isPanelOpen());
			press(editor.getCanvas(), KeyEvent.VK_ENTER);
			assertTrue(editor.getColumns().isPanelOpen());
			assertSame("the first thing to use in it", find(editor, "nodeName"), editor.getFocusAskedFor());
			editor.getColumns().setPanelOpen(false);
			press(editor.getModelTree().getTree(), KeyEvent.VK_ENTER);
			assertTrue("from the tree too", editor.getColumns().isPanelOpen());
			return null;
		});
	}

	/** Header, side bar, canvas, inspector, as the design says; a line between two parts can be moved with the arrows. */
	@Test
	public void tabGoesThroughThePartsInOrder() throws Exception {
		on(() -> {
			select(resident("DangerToSelf"));
			return null;
		});
		List<String> order = on(() -> {
			FocusTraversalPolicy policy = new LayoutFocusTraversalPolicy();
			List<String> names = new ArrayList<>();
			Component first = policy.getFirstComponent(window);
			for (Component c = first; c != null && names.size() < 50; c = policy.getComponentAfter(window, c)) {
				if (c == first && !names.isEmpty()) {
					break;
				}
				if (SwingUtilities.isDescendingFrom(c, editor)) { // the title bar's buttons are the theme's
					names.add(c.getName());
				}
			}
			return names;
		});
		int at = -1;
		for (String name : Arrays.asList("viewModel", "more", "tabModel", "modelFilter", "modelTree", "listWidth",
				"mfragCanvas", "panelWidth", "closePanel", "editTable")) {
			int next = order.indexOf(name);
			assertTrue(name + " in " + order, next > at);
			at = next;
		}
	}

	private CPTFrame openTable(ResidentNode node) throws Exception {
		return on(() -> {
			editor.getClassicViews().controller().setLPDFrameFactory(TABLES);
			editor.getClassicViews().openTable(node);
			return (CPTFrame) editor.getClassicViews().controller().getCPTEditionFrame(node);
		});
	}

	/** The classic table windows, which don't take the keyboard. */
	private static final CPTFrameFactory TABLES = new CPTFrameFactory() {
		@Override
		public CPTFrame buildCPTFrame(IMEBNMediator mediator, ResidentNode node) {
			return new CPTFrame(mediator, node) {
				private static final long serialVersionUID = 1L;

				@Override
				protected void initComponents() {
					setFocusableWindowState(false);
					super.initComponents();
				}
			};
		}
	};

	private static JTextComponent textIn(Container parent) {
		for (Component child : parent.getComponents()) {
			JTextComponent text = child instanceof JTextComponent ? (JTextComponent) child
					: child instanceof Container ? textIn((Container) child) : null;
			if (text != null && text.isEditable()) {
				return text;
			}
		}
		return null;
	}

	/** Types a comment at the end, and asks as before the model moves to the classic editor. @return whether it may */
	private boolean typeAndLeave(CPTFrame table, MEBNEditor.Typed answer) throws Exception {
		this.answer = answer;
		return on(() -> {
			JTextComponent text = textIn(table.getContentPane());
			text.getDocument().insertString(text.getDocument().getLength(), " ZZZ", null);
			return editor.mayLeave();
		});
	}

	@Test
	public void movingTheModelAsksAboutTextInTheTables() throws Exception {
		ResidentNode danger = resident("DangerToSelf"), zone = resident("ZoneMD");
		String before = danger.getTableFunction();
		CPTFrame table = openTable(danger), other = openTable(zone);

		assertFalse(typeAndLeave(table, MEBNEditor.Typed.CANCEL));
		assertEquals("only the one with changes", Arrays.asList("DangerToSelf"), asked);
		assertTrue("nothing changed", table.isShowing() && other.isShowing() && window.isShowing());
		assertEquals(before, danger.getTableFunction());

		assertTrue(typeAndLeave(table, MEBNEditor.Typed.DISCARD));
		assertEquals(before, danger.getTableFunction());

		assertTrue(typeAndLeave(table, MEBNEditor.Typed.APPLY));
		assertTrue(danger.getTableFunction(), danger.getTableFunction().trim().endsWith("ZZZ ZZZ ZZZ"));

		on(() -> {
			window.setClosed(true);
			return null;
		});
		assertFalse("they close with the editor", table.isDisplayable() || other.isDisplayable());
		assertEquals("closing leaves the question to the main window", 3, asked.size());
	}

	/** The file gives steps an order that they didn't have, so the user is asked to check it (#3550). */
	@Test
	public void savingStepsWithoutAnOrderAsksToCheckIt() throws Exception {
		List<String> told = new ArrayList<>();
		File file = new File(folder.getRoot(), "steps.ubf");
		on(() -> {
			editor.setWarn(told::add);
			window.getIO().save(file, window.getPersistingGraph());
			return null;
		});
		assertEquals("they have one", Collections.emptyList(), told);
		on(() -> {
			ObjectEntityContainer all = editor.getModel().getObjectEntityContainer();
			all.addEntityInstance(all.getObjectEntityByName("TimeStep").addInstance("Extra"));
			window.getIO().save(file, window.getPersistingGraph());
			return null;
		});
		on(() -> null);
		assertEquals(told.toString(), 1, told.size());
		assertTrue(told.get(0), told.get(0).contains("TimeStep") && told.get(0).contains("T3, Extra"));
	}

	/** An open table gets the new name between what the user typed; one that can't be read is told, and keeps its text (#3253). */
	@Test
	public void renamingANodeReachesTheOpenTables() throws Exception {
		ResidentNode species = resident("OperatorSpecies"), cloak = resident("CloakMode"), danger = resident("DangerToSelf");
		CPTFrame opened = openTable(resident("StarshipClass")), typing = openTable(cloak), broken = openTable(danger);
		List<String> told = new ArrayList<>();
		String[] before = new String[2];
		on(() -> {
			editor.setWarn(told::add);
			textIn(typing.getContentPane()).getDocument().insertString(0, " \n ", null);
			textIn(broken.getContentPane()).getDocument().insertString(0, "OperatorSpecies ", null);
			before[0] = textOf(typing);
			before[1] = textOf(broken);
			JTree tree = editor.getModelTree().getTree();
			editor.getModelTree().rename(species);
			((JTextField) ((DefaultCellEditor) tree.getCellEditor()).getComponent()).setText("Kind");
			assertTrue(tree.stopEditing());
			return null;
		});
		on(() -> {
			assertEquals("Kind", species.getName());
			assertEquals("Renamed OperatorSpecies to Kind. 3 tables use it and have the new name too.", editor.getStatus().getText());
			assertEquals(before[0].replace("OperatorSpecies", "Kind"), textOf(typing));
			assertEquals(before[1], textOf(broken));
			assertTrue("the model's own text can be read", danger.getTableFunction().contains("Kind"));
			assertEquals(told.toString(), 1, told.size());
			assertTrue(told.get(0), told.get(0).contains("- DangerToSelf in " + danger.getMFrag().getName()));
			assertFalse(told.get(0), told.get(0).contains("CloakMode"));
			assertTrue(textOf(opened).contains("Kind"));
			assertFalse("a table that was only opened has nothing to save",
					editor.getClassicViews().typedInTables().containsKey(resident("StarshipClass")));
			return null;
		});
	}

	private static String textOf(CPTFrame table) {
		return OpenTables.textOf(textIn(table.getContentPane()));
	}

	/** Opening a table is no change, whatever its text looks like. */
	@Test
	public void aTableThatWasOnlyOpenedIsNotAskedAbout() throws Exception {
		for (String name : Arrays.asList("DangerToSelf", "OperatorSpecies", "ZoneMD", "SRDistance")) {
			openTable(resident(name));
		}
		assertTrue(on(() -> editor.getClassicViews().typedInTables()).isEmpty());
	}

	@Test
	public void theQuestionNamesAtMostFiveTables() throws Exception {
		on(() -> {
			assertEquals(3, editor.tablesQuestion(Arrays.asList("A")).getOptions().length);
			assertEquals(1, lines("A"));
			assertEquals("the sentence, and a line for each", 6, lines("A", "B", "C", "D", "E"));
			assertEquals("and how many more", 7, lines("A", "B", "C", "D", "E", "F", "G", "H"));
			Object[] all = (Object[]) editor.tablesQuestion(Arrays.asList("A", "B", "C", "D", "E", "F", "G", "H")).getMessage();
			assertTrue(((JLabel) all[6]).getText().contains("3"));
			return null;
		});
	}

	private int lines(String... tables) {
		return ((Object[]) editor.tablesQuestion(Arrays.asList(tables)).getMessage()).length;
	}

	/** With all that it opened: the map, a table and the options. */
	@Test
	public void aClosedWindowIsFreed() throws Exception {
		openTable(resident("DangerToSelf"));
		on(() -> {
			button("viewMap").doClick();
			editor.getClassicViews().options(new Words(Locale.ENGLISH), editor.getPlugins());
			return null;
		});
		WeakReference<Object> model = new WeakReference<>(editor.getModel());
		WeakReference<Object> closed = new WeakReference<>(editor);
		WeakReference<Object> classic = new WeakReference<>(editor.getClassicViews().controller().getScreen());
		on(() -> {
			window.setClosed(true);
			window.dispose();
			desktop.remove(window);
			return null;
		});
		window = null;
		editor = null;
		new TypeContainer(); // the engine keeps the built-in types of the last model that was made, and with them that model
		for (int i = 0; i < 50 && (model.get() != null || closed.get() != null || classic.get() != null); i++) {
			on(() -> {
				main.repaint();
				return null;
			});
			System.gc();
			Thread.sleep(20);
		}
		assertNull("the classic window", classic.get());
		assertNull("the editor", closed.get());
		assertNull("the model", model.get());
	}

	/** The title bar is the theme's, and the main window's menu and tooltips show the title too. */
	@Test
	public void aNameInTheTitleIsText() throws Exception {
		on(() -> {
			window.setTitle("<html><b>x");
			List<JLabel> labels = new ArrayList<>();
			labels(((BasicInternalFrameUI) window.getUI()).getNorthPane(), labels);
			assertEquals(1, labels.size());
			assertEquals("<html><b>x", labels.get(0).getText().trim());
			assertNull(labels.get(0).getClientProperty(BasicHTML.propertyKey));
			MEBNEditorWindow named = new MEBNEditorWindow(new MultiEntityBayesianNetwork("<html>y"));
			assertFalse("also from the start", BasicHTML.isHTMLString(named.getTitle()));
			named.dispose();
			return null;
		});
	}

	private static void labels(Container parent, List<JLabel> found) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JLabel) {
				found.add((JLabel) child);
			} else if (child instanceof Container) {
				labels((Container) child, found);
			}
		}
	}
}
