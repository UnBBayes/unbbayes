package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.formdev.flatlaf.FlatDarkLaf;
import unbbayes.draw.CanvasPalette;
import java.awt.Color;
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
	private TableDock.Typed answer;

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
			editor.setAskAboutTable((node, problem) -> {
				asked.add(node);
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
			assertTrue("the map has the side bar too", button("list").isVisible() && button("details").isVisible());
			button("viewModel").doClick();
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

	private TablePanel openTable(ResidentNode node) throws Exception {
		return on(() -> {
			editor.openTable(node);
			return editor.getDock().getTable();
		});
	}

	/** Changes a number of the table, and asks as before the model moves to the classic editor. @return whether it may */
	private boolean typeAndLeave(TablePanel table, TableDock.Typed answer) throws Exception {
		this.answer = answer;
		return on(() -> {
			table.getScript().getDocument().insertString(table.getScript().getDocument().getLength(), "\n\n", null);
			table.getScript().setText(table.getScript().getScript().replaceFirst("Low = 0(?!\\.)", "Low = 0.0"));
			return editor.mayLeave();
		});
	}

	@Test
	public void movingTheModelAsksAboutTextInTheTable() throws Exception {
		ResidentNode danger = resident("DangerToSelf");
		String before = danger.getTableFunction();
		TablePanel table = openTable(danger);

		assertFalse(typeAndLeave(table, TableDock.Typed.CANCEL));
		assertEquals(Arrays.asList("DangerToSelf"), asked);
		assertTrue("nothing changed", table.isShowing() && window.isShowing());
		assertEquals(before, danger.getTableFunction());

		assertTrue(typeAndLeave(table, TableDock.Typed.DISCARD));
		assertEquals(before, danger.getTableFunction());

		assertTrue(typeAndLeave(table, TableDock.Typed.APPLY));
		assertTrue(danger.getTableFunction(), danger.getTableFunction().contains("Low = 0.0"));
		on(() -> {
			table.getScript().setText("x");
			window.setClosed(true);
			return null;
		});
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

	/** The open table gets the new name between what the user typed; one that can't be read is told, and keeps its text (#3253). */
	@Test
	public void renamingANodeReachesTheOpenTable() throws Exception {
		ResidentNode species = resident("OperatorSpecies"), danger = resident("DangerToSelf");
		List<String> told = new ArrayList<>();
		TablePanel table = openTable(resident("StarshipClass"));
		on(() -> {
			editor.setWarn(told::add);
			rename(species, "Kind");
			assertTrue(table.getScript().getScript().contains("Kind"));
			assertFalse("a table that was only opened has nothing to save", editor.hasTypedInTables());
			return null;
		});
		TablePanel typing = openTable(danger);
		String[] before = new String[1];
		on(() -> {
			typing.getScript().getDocument().insertString(typing.getScript().getScript().indexOf("if") + 2, " \n ", null);
			before[0] = typing.getScript().getScript();
			rename(species, "Crew");
			assertEquals("Renamed Kind to Crew. 3 tables use it and have the new name too.", editor.getStatus().getText());
			assertEquals(before[0].replace("Kind", "Crew"), typing.getScript().getScript());
			typing.getScript().getActionMap().get("undoTyping").actionPerformed(null);
			assertTrue("undo doesn't bring the old name back", typing.getScript().getScript().contains("Crew"));
			typing.getScript().getDocument().insertString(0, "Crew ", null);
			before[0] = typing.getScript().getScript();
			return null;
		});
		on(() -> {
			assertEquals(Collections.emptyList(), told);
			rename(species, "Race");
			assertEquals(before[0], typing.getScript().getScript());
			assertTrue("the model's own text can be read", danger.getTableFunction().contains("Race"));
			return null;
		});
		on(() -> {
			assertEquals(told.toString(), 1, told.size());
			assertTrue(told.get(0), told.get(0).contains("- DangerToSelf in " + danger.getMFrag().getName()));
			return null;
		});
	}

	private void rename(ResidentNode node, String name) {
		JTree tree = editor.getModelTree().getTree();
		editor.getModelTree().rename(node);
		((JTextField) ((DefaultCellEditor) tree.getCellEditor()).getComponent()).setText(name);
		assertTrue(tree.stopEditing());
	}

	/** Opening a table is no change, whatever its text looks like. */
	@Test
	public void aTableThatWasOnlyOpenedIsNotAskedAbout() throws Exception {
		for (String name : Arrays.asList("DangerToSelf", "OperatorSpecies", "ZoneMD", "SRDistance")) {
			openTable(resident(name));
			assertFalse(name, on(() -> editor.hasTypedInTables()));
		}
		assertEquals(Collections.emptyList(), asked);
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
	/** A press on a frame scrolls nothing, or a drag would jump; a choice made elsewhere brings its frame into view. */
	@Test
	public void aPressOnAFrameDoesNotScrollTheFullMTheory() throws Exception {
		on(() -> {
			button("viewMap").doClick();
			return null;
		});
		on(() -> {
			((unbbayes.gui.ViewSwitch) find(editor, "mapKind")).setSelectedIndex(1);
			main.validate();
			return null;
		});
		FullCanvas full = on(() -> (FullCanvas) find(editor, "fullCanvas"));
		javax.swing.JViewport port = (javax.swing.JViewport) full.getParent();
		on(() -> {
			full.setZoom(1);
			main.validate();
			port.setViewPosition(new java.awt.Point(0, 0));
			return null;
		});
		unbbayes.prs.mebn.MFrag partly = on(() -> editor.getModel().getDomainMFragList().stream()
				.filter(one -> full.placeOf(one).intersects(port.getViewRect()) && !port.getViewRect().contains(full.placeOf(one))
						&& one != editor.getController().getCurrentMFrag())
				.findFirst().get());
		on(() -> {
			java.awt.Rectangle seen = full.placeOf(partly).intersection(port.getViewRect());
			full.mousePressed(new java.awt.event.MouseEvent(full, java.awt.event.MouseEvent.MOUSE_PRESSED, 0, 0, seen.x + 3,
					seen.y + 3, 1, false, java.awt.event.MouseEvent.BUTTON1));
			return null;
		});
		on(() -> null); // the selection arrives one event later
		on(() -> {
			assertEquals(partly, editor.getController().getCurrentMFrag());
			assertEquals("the press scrolled nothing", new java.awt.Point(0, 0), port.getViewPosition());
			full.mouseReleased(new java.awt.event.MouseEvent(full, java.awt.event.MouseEvent.MOUSE_RELEASED, 0, 0, 0, 0, 1, false,
					java.awt.event.MouseEvent.BUTTON1));
			java.awt.Rectangle far = null;
			for (unbbayes.prs.mebn.MFrag mfrag : editor.getModel().getDomainMFragList()) {
				if (!port.getViewRect().intersects(full.placeOf(mfrag))) {
					far = full.placeOf(mfrag);
					full.select(mfrag); // as a choice in the tree does
					break;
				}
			}
			assertNotNull("a frame outside the window", far);
			assertTrue("its frame came into view", port.getViewRect().intersects(far));
			return null;
		});
	}

	/** The Map's second drawing has every MFrag as a frame, and a frame that is chosen is the MFrag of the editor (#4745). */
	@Test
	public void theFullMTheoryShowsEveryMFrag() throws Exception {
		on(() -> {
			button("viewMap").doClick();
			return null;
		});
		on(() -> {
			((unbbayes.gui.ViewSwitch) find(editor, "mapKind")).setSelectedIndex(1);
			main.validate();
			return null;
		});
		on(() -> {
			FullCanvas full = (FullCanvas) find(editor, "fullCanvas");
			assertEquals(full, editor.getZoomCanvas());
			for (unbbayes.prs.mebn.MFrag mfrag : editor.getModel().getDomainMFragList()) {
				java.awt.Rectangle place = full.placeOf(mfrag);
				assertNotNull(mfrag.getName(), place);
				assertTrue("all of it is in the window", full.getZoom() * (place.x + place.width) <= full.getParent().getWidth() + 1);
			}
			// how large the names are in print: at the width of a page, the margin counted (#4745)
			String said = editor.getStatus().getText();
			java.awt.Rectangle inked = full.getContentBounds();
			double points = unbbayes.draw.NodeStyle.labelFont().getSize2D() * Math.min(468 / (inked.width + 40.0), 600 / (inked.height + 40.0));
			assertTrue(said, said.startsWith("8 MFrags. On a printed page, the names are "
					+ new java.text.DecimalFormat("0.#", java.text.DecimalFormatSymbols.getInstance(java.util.Locale.US))
							.format(Math.round(points * 10) / 10.0) + " points high."));
			assertEquals("below 6 points it says what helps", points < 5.95, said.contains("Show and Arrange"));
			MapView map = (MapView) javax.swing.SwingUtilities.getAncestorOfClass(MapView.class, full);
			map.setShown(editor.getModel().getDomainMFragList().get(1), false);
			assertTrue(editor.getStatus().getText(), editor.getStatus().getText().startsWith("7 of 8 MFrags. On a printed"));
			for (unbbayes.prs.mebn.MFrag one : editor.getModel().getDomainMFragList().subList(1, 8)) {
				map.setShown(one, false);
			}
			assertEquals("with one frame the sentence is left out", "1 of 8 MFrags.", editor.getStatus().getText());
			for (unbbayes.prs.mebn.MFrag one : editor.getModel().getDomainMFragList()) {
				map.setShown(one, true);
			}
			java.awt.Rectangle wide = full.getContentBounds();
			java.util.List<java.awt.Rectangle> unsaved = new java.util.ArrayList<java.awt.Rectangle>();
			editor.getModel().getDomainMFragList().forEach(one -> unsaved.add(full.placeOf(one)));
			MapView view = (MapView) javax.swing.SwingUtilities.getAncestorOfClass(MapView.class, full);
			((javax.swing.JMenuItem) view.arrangeMenu().getComponent(1)).doClick();
			String arranged = editor.getStatus().getText();
			assertTrue(arranged, arranged.startsWith("Frames arranged. 8 MFrags. On a printed page"));
			java.awt.Rectangle tall = full.getContentBounds();
			assertTrue("Arrange places the frames in a taller shape", tall.height * wide.width > wide.height * tall.width);
			editor.getCanvas().undo();
			for (int i = 0; i < unsaved.size(); i++) {
				assertEquals("Undo of an Arrange puts the frames where they were", unsaved.get(i),
						full.placeOf(editor.getModel().getDomainMFragList().get(i)));
			}
			editor.getCanvas().redo();
			assertEquals("Redo arranges them again", tall, full.getContentBounds());
			unbbayes.prs.mebn.MFrag mfrag = editor.getModel().getDomainMFragList().get(0);
			full.select(mfrag);
			editor.getModel().markSaved();
			java.awt.Rectangle before = full.placeOf(mfrag);
			full.keyPressed(new java.awt.event.KeyEvent(full, java.awt.event.KeyEvent.KEY_PRESSED, 0,
					java.awt.event.InputEvent.ALT_DOWN_MASK, java.awt.event.KeyEvent.VK_DOWN, java.awt.event.KeyEvent.CHAR_UNDEFINED));
			java.awt.Rectangle after = full.placeOf(mfrag);
			assertTrue("Alt with an arrow moves the frame", after.y > before.y && after.x == before.x);
			assertEquals("the move is saved in the model", after.getLocation(), mfrag.getMapPosition());
			assertTrue("closing now asks to save", editor.getModel().hasUnsavedChanges());
			try {
				java.lang.reflect.Field stale = MEBNEditor.class.getDeclaredField("beliefsStale");
				stale.setAccessible(true);
				assertEquals("a move changes no number", false, stale.get(editor));
				java.lang.reflect.Field edited = EditorController.class.getDeclaredField("edited");
				edited.setAccessible(true);
				assertEquals("and is not told as a change of the model", false, edited.get(editor.getController()));
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
			editor.getCanvas().undo();
			assertEquals("Undo takes the frame back", before, full.placeOf(mfrag));
			editor.getCanvas().redo();
			assertEquals("Redo moves it again", after, full.placeOf(mfrag));
			// a frame far out makes the drawing higher and the names smaller; Undo and Redo say the number of the drawing
			String near = editor.getStatus().getText();
			for (int i = 0; i < 60; i++) {
				full.keyPressed(new java.awt.event.KeyEvent(full, java.awt.event.KeyEvent.KEY_PRESSED, 0,
						java.awt.event.InputEvent.ALT_DOWN_MASK, java.awt.event.KeyEvent.VK_DOWN, java.awt.event.KeyEvent.CHAR_UNDEFINED));
			}
			String far = editor.getStatus().getText();
			assertFalse(far, far.equals(near));
			for (int i = 0; i < 60; i++) {
				editor.getCanvas().undo();
			}
			assertEquals(near, editor.getStatus().getText());
			for (int i = 0; i < 60; i++) {
				editor.getCanvas().redo();
			}
			assertEquals(far, editor.getStatus().getText());
			unbbayes.prs.mebn.MFrag first = editor.getModel().getDomainMFragList().stream()
					.min(java.util.Comparator.comparingInt(one -> full.placeOf(one).x)).get();
			full.select(first);
			java.util.function.Supplier<String> drawn = () -> editor.getModel().getDomainMFragList().stream()
					.map(one -> full.placeOf(one).toString()).collect(java.util.stream.Collectors.joining());
			String was;
			int presses = 0;
			do { // to the left edge, where the last press moves nothing
				was = drawn.get();
				full.keyPressed(new java.awt.event.KeyEvent(full, java.awt.event.KeyEvent.KEY_PRESSED, 0,
						java.awt.event.InputEvent.ALT_DOWN_MASK, java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.CHAR_UNDEFINED));
			} while (!was.equals(drawn.get()) && ++presses < 200);
			editor.getCanvas().undo();
			assertTrue("a key that moved nothing added no step, so Undo takes a real move back", !was.equals(drawn.get()));
			unbbayes.prs.Node node = mfrag.getResidentNodeList().get(0);
			java.awt.Rectangle frame = full.placeOf(mfrag);
			java.awt.Rectangle body = new FullFrame(mfrag, new Words(), true, true).bodyOf(node);
			java.awt.event.MouseEvent twice = new java.awt.event.MouseEvent(full, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0,
					(int) (frame.x + body.getCenterX()), (int) (frame.y + body.getCenterY()), 2, false, java.awt.event.MouseEvent.BUTTON1);
			full.mouseClicked(twice);
			assertEquals("the node under the pointer is selected", node, editor.getController().getSelectedNode());
			return null;
		});
	}

	/** Every tab and view, a node's inspector, Ask and an MFrag; with a list, notes the texts of the light theme on each. */
	private void visit(List<Color> light, java.util.Set<String> found) throws Exception {
		List<Runnable> steps = new ArrayList<>();
		steps.add(() -> editor.getModelTree().getCommands().open(resident("HarmPotential")));
		on(() -> {
			for (javax.swing.JTabbedPane tabs : all(editor, javax.swing.JTabbedPane.class)) {
				for (int i = 0; i < tabs.getTabCount(); i++) {
					int index = i;
					steps.add(() -> tabs.setSelectedIndex(index));
				}
			}
			return null;
		});
		steps.add(() -> button("ask").doClick());
		steps.add(() -> editor.getInspector().getActionMap().get("close").actionPerformed(null));
		steps.add(() -> editor.getModelTree().getCommands().open(editor.getModel().getDomainMFragList().get(0)));
		for (Runnable step : steps) {
			on(() -> {
				step.run();
				main.validate();
				return null;
			});
			if (light != null) {
				on(() -> {
					stale(editor, light, "", found);
					return null;
				});
			}
		}
	}

	private static <T> List<T> all(Container parent, Class<T> type) {
		List<T> found = new ArrayList<>();
		for (Component child : parent.getComponents()) {
			if (type.isInstance(child)) {
				found.add(type.cast(child));
			}
			if (child instanceof Container) {
				found.addAll(all((Container) child, type));
			}
		}
		return found;
	}

	/** Adds the texts under a component that still have a colour of the light theme. */
	private static void stale(Component at, List<Color> light, String path, java.util.Set<String> found) {
		String here = path + "/" + (at.getName() != null ? at.getName() : at.getClass().getSimpleName());
		if (light.contains(at.getForeground())) {
			String text = at instanceof javax.swing.JLabel ? ((javax.swing.JLabel) at).getText()
					: at instanceof javax.swing.text.JTextComponent ? ((javax.swing.text.JTextComponent) at).getText()
					: at instanceof AbstractButton ? ((AbstractButton) at).getText() : null;
			if (text != null && !text.isEmpty()) {
				found.add(here + " \"" + text + "\"");
			}
		}
		if (at instanceof Container) {
			for (Component child : ((Container) at).getComponents()) {
				stale(child, light, here, found);
			}
		}
	}

	/** After a change of the theme no text of the editor, the hidden legend's included, keeps a colour of the old one (#4819). */
	@Test
	public void noTextKeepsTheColourOfTheOldTheme() throws Exception {
		List<Color> light = on(() -> Arrays.asList(CanvasPalette.current().text(), CanvasPalette.current().mutedText()));
		visit(null, null); // what was opened once and put away is checked too
		on(() -> {
			find(editor, "canvasLegend").setVisible(false);
			UIManager.setLookAndFeel(new FlatDarkLaf());
			SwingUtilities.updateComponentTreeUI(window);
			return null;
		});
		java.util.Set<String> found = new java.util.TreeSet<>();
		on(() -> {
			stale(editor, light, "", found);
			return null;
		});
		visit(light, found);
		assertEquals("[]", found.toString());
		on(() -> {
			for (Component entry : ((Container) find(editor, "canvasLegend")).getComponents()) {
				assertEquals(CanvasPalette.current().mutedText(), entry.getForeground());
			}
			return null;
		});
	}

}
