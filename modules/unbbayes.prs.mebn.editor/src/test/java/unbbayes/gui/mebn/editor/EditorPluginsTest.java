package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.MouseEvent;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.prefs.Preferences;

import javax.swing.JButton;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.mebn.plugin.ModelNotes;
import unbbayes.gui.mebn.plugin.ModelNote;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.plugin.CanvasDropHandler;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextAware;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.gui.mebn.plugin.EditorTool;
import unbbayes.gui.mebn.plugin.InspectorPanel;
import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.IdentityNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * A plug-in adds one of each thing to the new editor and never gets its window (#2877). The plug-in is a descriptor in a
 * temporary folder; its classes are the ones below. The other plug-ins are the MEBN module's own.
 */
public class EditorPluginsTest {

	private static final String ID = "test.editor.plugin";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private Preferences before;
	private Preferences own;
	private UnBBayesPluginContextHolder holder;
	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;

	/** What the last editor's plug-in got. */
	private static EditorContext given;
	private static final List<String> events = new ArrayList<String>();

	// ---- the test plug-in ----

	/** Both kinds of tab. */
	public static class Tab implements EditorPanel {
		@Override
		public JComponent create(EditorContext context) {
			given = context;
			events.add("tab made");
			context.addListener(new EditorContextListener() {
				@Override
				public void selectionChanged() {
					events.add("selection " + context.getSelectedNodes());
				}

				@Override
				public void modelChanged() {
					events.add("model");
				}

				@Override
				public void editingPausedChanged() {
					events.add("paused " + context.isEditingPaused());
				}
			});
			context.addDropHandler(new CanvasDropHandler() {
				@Override
				public boolean accepts(DataFlavor[] flavors) {
					return Arrays.asList(flavors).contains(DataFlavor.stringFlavor);
				}

				@Override
				public boolean drop(Transferable data, double x, double y) throws Exception {
					String name = (String) data.getTransferData(DataFlavor.stringFlavor);
					context.addNode(new ResidentNode(name, context.getCurrentMFrag()), x, y);
					return true;
				}
			});
			return new JLabel("made by a plug-in");
		}
	}

	/** Only for a model with the name that the test gives it. */
	public static class PickyTab extends Tab {
		static String wanted;

		@Override
		public boolean isFor(MultiEntityBayesianNetwork model) {
			return model.getName().equals(wanted);
		}
	}

	/** Can't say whether it is for a model. */
	public static class UnsureTab extends Tab {
		@Override
		public boolean isFor(MultiEntityBayesianNetwork model) {
			throw new IllegalStateException("for the test");
		}
	}

	/** Can't be made. */
	public static class BrokenTab implements EditorPanel {
		@Override
		public JComponent create(EditorContext context) {
			throw new IllegalStateException("broken on purpose");
		}
	}

	/** Draws a resident node with a name of its own. */
	public static class Tool implements EditorTool {
		@Override
		public void use(EditorContext context, double x, double y) throws MEBNException {
			context.addNode(new ResidentNode("Drawn", context.getCurrentMFrag()), x, y);
		}
	}

	/** Shows the node's name. */
	public static class Panel implements InspectorPanel {
		@Override
		public JComponent create(EditorContext context, Node node) {
			JLabel label = new JLabel("plug-in: " + node.getName());
			label.setName("pluginPanel");
			return label;
		}
	}

	/** For a kind of resident node: the nearest type wins. */
	public static class IdentityPanel implements InspectorPanel {
		@Override
		public JComponent create(EditorContext context, Node node) {
			return new JLabel("identity");
		}
	}

	/** For the default knowledge base. */
	public static class Section implements KnowledgeBaseSection {
		@Override
		public boolean isFor(KnowledgeBase knowledgeBase) {
			return knowledgeBase instanceof PowerLoomKB;
		}

		@Override
		public String getTitle(KnowledgeBase knowledgeBase) {
			return "<html>Test: connected";
		}

		@Override
		public List<String> getDetails(KnowledgeBase knowledgeBase) {
			return Collections.singletonList("at localhost");
		}
	}

	/** Opens a model with a knowledge base of its own. */
	public static class Opening extends Section {
		static KnowledgeBase given;

		@Override
		public KnowledgeBase getKnowledgeBaseFor(MultiEntityBayesianNetwork model) {
			given = PowerLoomKB.getNewInstanceKB();
			return given;
		}
	}

	/** Should open the model with one of its own, and can't make it. */
	public static class NotOpening extends Section {
		@Override
		public KnowledgeBase getKnowledgeBaseFor(MultiEntityBayesianNetwork model) throws Exception {
			throw new java.io.IOException("for the test");
		}
	}

	/** Makes one that can't take the model. */
	public static class NotFilling extends Section {
		@Override
		public KnowledgeBase getKnowledgeBaseFor(MultiEntityBayesianNetwork model) {
			return new PowerLoomKB(9) {
				@Override
				public void clearKnowledgeBase() {
					throw new IllegalStateException("for the test");
				}
			};
		}
	}

	/** A node type that isn't ready for the new editor. */
	public static class OldNode extends ResidentNode implements unbbayes.prs.mebn.extension.IMEBNPluginNode {
		public OldNode() {
			super("Old", null);
		}

		@Override
		public void setMediator(unbbayes.controller.mebn.IMEBNMediator mediator) {
			fail("the new editor has no mediator");
		}

		@Override
		public void onAddToMFrag(MFrag mfrag) {
			// nothing to do
		}

		@Override
		public Node getNode() {
			return this;
		}
	}

	// ---- helpers ----

	private static String extension(String point, String id, String code, String... more) {
		StringBuilder xml = new StringBuilder("<extension plugin-id=\"unbbayes.prs.mebn\" point-id=\"" + point + "\" id=\"" + id
				+ "\"><parameter id=\"class\" value=\"" + code + "\"/>");
		for (int i = 0; i < more.length; i += 2) {
			xml.append("<parameter id=\"" + more[i] + "\" value=\"" + more[i + 1] + "\"/>");
		}
		return xml + "</extension>";
	}

	private static String code(Class<?> type) {
		return type.getName();
	}

	private static final String ONE_OF_EACH = extension("EditorTab", "top", code(Tab.class), "name", "Ontology")
			+ extension("EditorSideBarTab", "side", code(Tab.class), "name", "Properties")
			+ extension("EditorTool", "tool", code(Tool.class), "name", "Draw", "description", "Draws a node")
			+ extension("EditorInspectorPanel", "resident", code(Panel.class), "nodeClass", ResidentNode.class.getName())
			+ extension("EditorInspectorPanel", "identity", code(IdentityPanel.class), "nodeClass", IdentityNode.class.getName())
			+ extension("EditorKnowledgeBaseSection", "kb", code(Section.class));

	private void plugin(String id, String inside) throws Exception {
		File place = new File(folder.getRoot(), "plugins/" + id);
		assertTrue(place.mkdirs());
		String xml = "<?xml version=\"1.0\" ?>\n<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" "
				+ "\"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n<plugin id=\"" + id + "\" version=\"1.0.0\">"
				+ inside.replaceFirst("(?s)^(<doc.*?</doc>)?", "$0<requires><import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"5.0.0\" match=\"compatible\"/><import plugin-id=\"unbbayes.prs.mebn\"/></requires>")
				+ "</plugin>";
		Files.write(new File(place, "plugin.xml").toPath(), xml.getBytes(StandardCharsets.UTF_8));
	}

	private interface Step {
		void run() throws Exception;
	}

	/** Runs a step on the interface thread, and then what it left for later. */
	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		if (failed[0] != null) {
			throw new AssertionError(failed[0].getMessage(), failed[0]);
		}
		SwingUtilities.invokeAndWait(() -> { });
	}

	@Before
	public void leaveTheUsersSettingsAlone() {
		before = ClassicOnlyNotice.dismissed;
		own = Preferences.userRoot().node("unbbayes-test-" + System.nanoTime());
		ClassicOnlyNotice.dismissed = own;
		given = null;
		events.clear();
	}

	@After
	public void putThemBack() throws Exception {
		ClassicOnlyNotice.dismissed = before;
		own.removeNode();
	}

	/** Opens Star Trek in an editor with the plug-ins that were written to the folder. */
	private void open(Runnable openClassic) throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		if (holder == null) {
			holder = new UnBBayesPluginContextHolder() { };
			holder.setPluginsDirectoryName(new File("plugins").getAbsolutePath());
			holder.setUserPluginsDirectory(new File(folder.getRoot(), "plugins"));
		}
		open(new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf")), openClassic);
	}

	private void open(MultiEntityBayesianNetwork shown, Runnable openClassic) throws Exception {
		model = shown;
		on(() -> {
			editor = new MEBNEditor(model, null, openClassic, Locale.ENGLISH, holder);
			editor.setSize(1280, 700);
		});
	}

	private static List<Component> all(Container parent, String name) {
		List<Component> found = new ArrayList<Component>();
		for (Component child : parent.getComponents()) {
			if (name.equals(child.getName())) {
				found.add(child);
			}
			if (child instanceof Container) {
				found.addAll(all((Container) child, name));
			}
		}
		return found;
	}

	private Component find(String name) {
		List<Component> found = all(editor, name);
		assertEquals(name, 1, found.size());
		return found.get(0);
	}

	private void click(String name) {
		((AbstractButton) find(name)).doClick(0);
	}

	private void clickCanvas(int button) {
		clickCanvas(button, 1);
	}

	private void clickCanvas(int button, int clicks) {
		editor.getCanvas().mouseClicked(new MouseEvent(editor.getCanvas(), MouseEvent.MOUSE_CLICKED, 0,
				button == MouseEvent.BUTTON1 ? MouseEvent.BUTTON1_DOWN_MASK : MouseEvent.BUTTON3_DOWN_MASK, 300, 320, clicks,
				false, button));
	}

	private ResidentNode resident(String name) {
		return model.getDomainResidentNode(name);
	}

	private String said() {
		return editor.getStatus().getText();
	}

	// ---- the tests ----

	@Test
	public void aPluginAddsOneOfEach() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			assertEquals("MTheory and the plug-in's", 2, editor.getTopTabs().getTabCount());
			assertEquals(5, editor.getSideBar().getTabCount());
			assertTrue("a tab is made when it is opened", events.isEmpty());
			click(ID + ".top");
			assertEquals(Collections.singletonList("tab made"), events);
			click("tabMTheory");
			click(ID + ".top");
			assertEquals("once", Collections.singletonList("tab made"), events);
			click("tabMTheory");
			click(ID + ".side");
			assertEquals(2, events.size());

			assertEquals("Draws a node", ((JComponent) find(ID + ".tool")).getToolTipText());
			given.selectNode(resident("DangerToSelf"));
		});
		on(() -> {
			Component panel = find("pluginPanel");
			assertEquals("plug-in: DangerToSelf", ((JLabel) panel).getText());
			assertEquals("among what the editor says about the node", "nodePanel", panel.getParent().getName());
			assertEquals("DangerToSelf", ((javax.swing.text.JTextComponent) find("nodeName")).getText());
		});
		on(() -> {
			assertEquals("Knowledge base: empty", ((AbstractButton) find("knowledgeBase")).getText());
			editor.knowledgeBaseMenu();
			assertNull("showing the button and its menu makes no knowledge base",
					editor.getController().getModelController().getKnowledgeBaseInUse());
			editor.getController().getModelController().getKnowledgeBase();
			JPopupMenu menu = editor.knowledgeBaseMenu();
			AbstractButton button = (AbstractButton) find("knowledgeBase");
			assertTrue(button.isEnabled());
			assertEquals("<html>Test: connected", button.getText());
			assertNull("a plug-in's words aren't HTML", button.getClientProperty("html"));
			assertNotNull("a click opens a menu", button.getIcon());
			JLabel detail = (JLabel) menu.getComponent(1);
			assertEquals("at localhost", detail.getText());
			assertTrue("it is there to be read", detail.isEnabled());
			assertEquals("the plug-in's lines come first", "<html>Test: connected\nat localhost\n16 entities, no observations",
					menu.getAccessibleContext().getAccessibleDescription());
		});
	}

	/** The interfaces name no part of the editor: a plug-in gets a model, nodes, words and other interfaces of the package. */
	@Test
	public void noPluginCanReachTheWindow() {
		for (Class<?> api : new Class<?>[] {EditorContext.class, EditorContextListener.class, EditorContextAware.class,
				EditorPanel.class, EditorTool.class, InspectorPanel.class, KnowledgeBaseSection.class,
				CanvasDropHandler.class}) {
			for (Method method : api.getMethods()) {
				List<Class<?>> types = new ArrayList<Class<?>>(Arrays.asList(method.getParameterTypes()));
				// what a plug-in makes itself may be a component; what it is given may not
				if (api == EditorContext.class) {
					types.add(method.getReturnType());
				}
				for (Class<?> type : types) {
					String name = type.getName();
					assertTrue(method + " gives " + name, type.isPrimitive() || type.isArray() && !Component.class.isAssignableFrom(type.getComponentType())
							|| name.startsWith("java.lang.") || name.startsWith("java.util.")
							|| name.startsWith("java.awt.datatransfer.") || name.startsWith("unbbayes.prs.")
							|| name.startsWith("unbbayes.gui.mebn.plugin."));
				}
			}
		}
	}

	@Test
	public void aToolDrawsWithAClickUntilTheUserLeavesIt() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			click(ID + ".tool");
			clickCanvas(MouseEvent.BUTTON1);
		});
		ResidentNode drawn = resident("Drawn");
		assertNotNull(drawn);
		on(() -> {
			assertSame(editor.getController().getCurrentMFrag(), drawn.getMFrag());
			assertEquals(Collections.<Node>singletonList(drawn), editor.getController().getSelectedNodes());
			assertEquals(UShape.STATE_SELECTED, editor.getCanvas().getNodeUShape(drawn).getState());
			assertEquals(300, drawn.getPosition().getX(), 0);
			assertTrue(model.getNamesUsed().contains("Drawn"));
			int nodes = drawn.getMFrag().getNodes().size();
			clickCanvas(MouseEvent.BUTTON1); // the tool is still on, and the name is taken
			assertEquals("Drawn is already used in this model.", said());
			assertEquals(nodes, drawn.getMFrag().getNodes().size());
			editor.getStatus().setText("");
			clickCanvas(MouseEvent.BUTTON1, 2);
			assertEquals("the second click of a double click does nothing", "", said());
			clickCanvas(MouseEvent.BUTTON3);
			assertTrue(((AbstractButton) find("toolSelect")).isSelected());
			assertFalse(((AbstractButton) find(ID + ".tool")).isSelected());
		});
	}

	@Test
	public void theInspectorKeepsAPluginsPanelWhileItsNodeIsSelected() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		Component[] panel = new Component[1];
		on(() -> {
			click(ID + ".side");
			given.selectNode(resident("DangerToSelf"));
		});
		on(() -> {
			panel[0] = find("pluginPanel");
			events.clear();
			given.edit(() -> resident("DangerToSelf").setName("Danger"));
		});
		on(() -> {
			assertSame(panel[0], find("pluginPanel"));
			assertEquals(Collections.singletonList("model"), events);
			assertTrue(((javax.swing.text.JTextComponent) find("nodeName")).getText().equals("Danger"));
			given.selectNode(resident("HarmPotential"));
		});
		on(() -> assertNotSame(panel[0], find("pluginPanel")));
	}

	@Test
	public void theNearestTypeHasThePanel() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		EditorPlugins plugins = EditorPlugins.load(holder, Locale.ENGLISH);
		assertEquals(ID + ".identity", plugins.inspectorPanelsFor(new IdentityNode()).get(0).id);
		assertEquals(ID + ".resident", plugins.inspectorPanelsFor(resident("DangerToSelf")).get(0).id);
		assertTrue(plugins.inspectorPanelsFor(model.getDomainMFragList().get(0).getContextNodeList().isEmpty() ? null
				: model.getDomainMFragList().get(0).getContextNodeList().get(0)).isEmpty());
	}

	@Test
	public void whatIsDroppedOnTheCanvasGoesToThePlugin() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			PluginContext context = editor.getContext();
			DataFlavor[] text = new StringSelection("").getTransferDataFlavors();
			assertFalse("no tab was opened yet", context.canDrop(text));
			click(ID + ".side");
			assertTrue(context.canDrop(text));
			assertFalse(context.canDrop(new DataFlavor[] {DataFlavor.imageFlavor}));
			assertTrue(context.drop(new StringSelection("hasSpeed"), 40, 50));
			assertNotNull(resident("hasSpeed"));
			assertFalse(context.drop(new StringSelection("hasSpeed"), 40, 50));
			assertEquals("hasSpeed is already used in this model.", said());
		});
		on(() -> assertEquals("selection [" + resident("hasSpeed") + "]", events.get(events.size() - 1)));
	}

	@Test
	public void nothingIsEditedWhileEditingIsPaused() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			click(ID + ".side");
			click(ID + ".tool");
			editor.setEditingPaused(true);
			assertEquals("paused true", events.get(events.size() - 1));
			assertFalse(find(ID + ".tool").isEnabled());
			assertTrue(((AbstractButton) find("toolSelect")).isSelected());
			assertFalse(editor.getContext().drop(new StringSelection("hasSpeed"), 40, 50));
			for (Step edit : new Step[] {() -> given.edit(() -> fail("it ran")),
					() -> given.addNode(new ResidentNode("Late", given.getCurrentMFrag()), 0, 0)}) {
				try {
					edit.run();
					fail("it was edited");
				} catch (IllegalStateException e) {
					assertEquals("You can change the model when the question ends.", e.getMessage());
				}
			}
			assertNull(resident("Late"));
			editor.setEditingPaused(false);
			assertEquals("paused false", events.get(events.size() - 1));
			assertTrue(find(ID + ".tool").isEnabled());
		});
	}

	/** Also when what a plug-in deleted was selected, or was the MFrag on the canvas. */
	@Test
	public void theEditorFollowsWhatAPluginDeletes() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		MFrag first = model.getCurrentMFrag();
		on(() -> {
			click(ID + ".side");
			given.selectNode(first.getResidentNodeList().get(0));
		});
		on(() -> given.edit(() -> model.removeDomainMFrag(first)));
		on(() -> {
			assertTrue(given.getSelectedNodes().isEmpty());
			assertNotNull(given.getCurrentMFrag());
			assertNotSame(first, given.getCurrentMFrag());
		});
	}

	/** "Reload plug-ins" while the editor is open: a new plug-in appears, and the old one isn't there twice. */
	@Test
	public void reloadingThePluginsShowsWhatIsNew() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		int strong = holder.getOnReloadListeners().size();
		on(() -> {
			click(ID + ".side");
			given.selectNode(resident("DangerToSelf"));
		});
		plugin("test.second", extension("EditorSideBarTab", "side", code(BrokenTab.class), "name", "Second")
				+ extension("EditorTab", "gone", "no.such.Class", "name", "Gone"));
		on(() -> {
			events.clear();
			holder.publishPlugins();
			holder.notifyReload(this);
			assertEquals("nothing is made before it is opened", Collections.emptyList(), events);
			assertEquals(6, editor.getSideBar().getTabCount());
			assertEquals("a class that isn't there is left out", 2, editor.getTopTabs().getTabCount());
			assertEquals(1, all(editor, ID + ".tool").size());
			find("pluginPanel");
			click("test.second.side"); // it fails, and says so in its place
			assertEquals("the user sees the tab with the error", 5, editor.getSideBar().getSelectedIndex());
		});
		assertEquals("only a weak listener, so a closed editor can be freed", strong, holder.getOnReloadListeners().size());
		assertFalse(holder.getWeakOnReloadListeners().isEmpty());
	}

	/** As PR-OWL 2's tabs, which need a model that is stored in an ontology (#2217). */
	@Test
	public void aTabThatIsNotForTheModelIsNotThere() throws Exception {
		plugin(ID, extension("EditorTab", "unsure", code(UnsureTab.class), "name", "Unsure")
				+ extension("EditorTab", "picky", code(PickyTab.class), "name", "Picky")
				+ extension("EditorSideBarTab", "side", code(PickyTab.class), "name", "Picky side"));
		PickyTab.wanted = "another model";
		open(null);
		on(() -> {
			assertNull("no row of tabs with only MTheory in it", editor.getTopTabs());
			assertEquals(4, editor.getSideBar().getTabCount());
			assertTrue("the plug-in is made for this editor", all(editor, "classicOnly").isEmpty());

			PickyTab.wanted = model.getName();
			holder.notifyReload(this);
			assertEquals("MTheory and the one for this model", 2, editor.getTopTabs().getTabCount());
			assertEquals(5, editor.getSideBar().getTabCount());
			click(ID + ".picky");
			assertEquals(Collections.singletonList("tab made"), events);
		});
	}

	/** The way back from a table of nodes above the editor (#2217). */
	@Test
	public void showingANodeLeavesThePluginsTabAndTheMap() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			click("viewMap");
			click(ID + ".top");
			assertEquals(1, editor.getTopTabs().getSelectedIndex());
			given.selectNode(new ResidentNode("Elsewhere", new MFrag("Other", model)));
			assertEquals("a node that isn't in the model changes nothing", 1, editor.getTopTabs().getSelectedIndex());
			given.selectNode(resident("DangerToSelf"));
			assertEquals(0, editor.getTopTabs().getSelectedIndex());
			assertTrue("the canvas, not the map", ((AbstractButton) find("viewModel")).isSelected());
			assertEquals(Collections.singletonList(resident("DangerToSelf")), given.getSelectedNodes());
		});
	}

	/** From the side bar the user can add nodes while the map, or a tab above the editor, is in front of the canvas. */
	@Test
	public void aNewNodeAndANoteAreSeenWhateverWasInFront() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			click(ID + ".side");
			click("viewMap");
			click(ID + ".top");
			given.showNote(null, null);
			assertEquals("nothing to see", 1, editor.getTopTabs().getSelectedIndex());
			given.showNote("One wasn't added.", null);
			assertCanvasInFront();
			assertTrue(isShown(find("note")));
			click("viewMap");
			click(ID + ".top");
			given.addNode(new ResidentNode("Fresh", given.getCurrentMFrag()));
			assertCanvasInFront();
			assertEquals(Collections.singletonList(resident("Fresh")), given.getSelectedNodes());
		});
	}

	@Test
	public void aNoteIsSeenInAModelWithoutAnMFragToo() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null); // finds the plug-ins
		open(new MultiEntityBayesianNetwork("Empty"), null);
		on(() -> {
			assertTrue(isShown(find("emptyModel")));
			click(ID + ".side");
			given.showNote("Add an MFrag first.", null);
			assertTrue(isShown(find("note")));
		});
	}

	private void assertCanvasInFront() {
		assertEquals(0, editor.getTopTabs().getSelectedIndex());
		assertTrue(((AbstractButton) find("viewModel")).isSelected());
	}

	/** @return whether no page above it is hidden behind another */
	private boolean isShown(Component component) {
		for (Component one = component; one != editor; one = one.getParent()) {
			if (!one.isVisible()) {
				return false;
			}
		}
		return true;
	}

	@Test
	public void aNodeWithoutAPlaceGoesToTheMiddleBesideTheOthers() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			click(ID + ".side");
			given.addNode(new ResidentNode("First", given.getCurrentMFrag()));
			given.addNode(new ResidentNode("Second", given.getCurrentMFrag()));
			assertEquals(Collections.singletonList(resident("Second")), given.getSelectedNodes());
		});
		on(() -> assertFalse("no node covers another", ((MFragNodeShape) editor.getCanvas().getNodeUShape(resident("First"))).getBody()
				.intersects(((MFragNodeShape) editor.getCanvas().getNodeUShape(resident("Second"))).getBody())));
	}

	@Test
	public void aNoteStaysAboveTheCanvasUntilItIsDismissed() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			click(ID + ".side");
			given.showNote("<html>One wasn't added.", "Its name is taken.");
			assertEquals("a plug-in's words aren't HTML", "<html>One wasn't added. Its name is taken.",
					((javax.swing.text.JTextComponent) find("noteText")).getText());
			given.showNote("Another.", null);
			assertEquals("one at a time", "Another.", ((javax.swing.text.JTextComponent) find("noteText")).getText());
			click("dismissNote");
			assertTrue(all(editor, "note").isEmpty());
			given.showNote("Again.", null);
			given.showNote(null, null);
			assertTrue(all(editor, "note").isEmpty());
			given.showNote("The old plug-in's.", null);
			holder.notifyReload(this);
			assertTrue(all(editor, "note").isEmpty());
		});
	}

	@Test
	public void withoutPluginsNothingIsAdded() throws Exception {
		open(null);
		on(() -> {
			assertNull(editor.getTopTabs());
			assertEquals(4, editor.getSideBar().getTabCount());
			assertEquals("the editor's own tools", 1, all(editor, "tools").size());
			assertTrue("MEBN's own Identity node works here", all(editor, "classicOnly").isEmpty());
		});
	}

	@Test
	public void thePluginsThatAreNotReadyAreNamedOnce() throws Exception {
		String oldTab = extension("MEBNEditorPanel", "old", "no.matter", "name", "Old tab");
		plugin("test.named", "<doc caption=\"Old plug-in\"><doc-text/></doc>" + oldTab);
		plugin("test.unnamed", oldTab + extension("MEBNToolPanel", "tool", "no.matter", "name", "Old tool", "icon", "x.png"));
		plugin("test.moved", oldTab + extension("EditorTab", "new", code(Tab.class), "name", "New tab"));
		plugin("test.node", extension("MEBNPluginNode", "node", code(OldNode.class), "name", "Old node", "shapeClass", "no.matter",
				"panelBuilder", "no.matter"));
		plugin("test.nameless", extension("MEBNEditorPanel", "old", "no.matter", "name", " "));
		int[] opened = new int[1];
		open(() -> opened[0]++);
		on(() -> {
			List<String> lines = new ArrayList<String>();
			for (Component line : all(editor, "classicOnly")) {
				lines.add(((javax.swing.JTextArea) ((Container) line).getComponent(0)).getText());
			}
			Collections.sort(lines);
			assertEquals(Arrays.asList("A plug-in works only in the classic editor. It adds: Old node.",
					"A plug-in works only in the classic editor. It adds: Old tab, Old tool.",
					"Old plug-in works only in the classic editor.",
					"test.nameless works only in the classic editor."), lines);
			((AbstractButton) all(editor, "openClassic").get(0)).doClick(0);
			assertEquals(1, opened[0]);
			((AbstractButton) all(editor, "dismiss").get(0)).doClick(0);
			assertEquals(3, all(editor, "classicOnly").size());
		});
		open(null); // another window
		on(() -> {
			assertEquals("dismissed for good", 3, all(editor, "classicOnly").size());
			assertTrue("nothing can open the classic editor here", all(editor, "openClassic").isEmpty());
		});
	}

	/** A plug-in's node gets the context instead of the classic editor's mediator, and is drawn with its own shape. */
	@Test
	public void aPluginsNodeIsAddedAndDrawn() throws Exception {
		open(null);
		IdentityNode node = new IdentityNode();
		on(() -> editor.getContext().addNode(node, 60, 70));
		on(() -> {
			assertSame(model.getCurrentMFrag(), node.getMFrag());
			assertNull(node.getMediator());
			assertNotNull(editor.getCanvas().getNodeUShape(node));
			assertEquals(Collections.<Node>singletonList(node), editor.getController().getSelectedNodes());
		});
	}

	/** What <i>Open in the classic editor</i> opens: the model as it is now, with its file, and nodes that belong to the classic editor. */
	@Test
	public void theClassicEditorTakesTheModelOver() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		File file = new File("examples/mebn/StarTrek/StarTrek.ubf");
		on(() -> {
			MEBNEditorWindow window = (MEBNEditorWindow) new MEBNEditorWindow().openFile(file);
			window.getEditor().getContext().addNode(new ResidentNode("Unsaved", window.getEditor().getModel().getCurrentMFrag()),
					10, 10);
			IdentityNode identity = new IdentityNode();
			window.getEditor().getContext().addNode(identity, 60, 70);
			MEBNNetworkWindow classic = window.classicWindow();
			assertSame(window.getEditor().getModel(), classic.getMultiEntityBayesianNetwork());
			assertNotNull(classic.getMultiEntityBayesianNetwork().getDomainResidentNode("Unsaved"));
			assertEquals(file, classic.getFile());
			assertTrue(classic.getTitle(), classic.getTitle().contains("StarTrek.ubf"));
			assertSame(classic.getController(), identity.getMediator());
			classic.dispose();
			window.dispose();
		});
	}

	/** On a canvas that is zoomed, a drop goes where a click at the same place on the screen goes. */
	@Test
	public void aDropFollowsTheZoom() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			click(ID + ".side");
			for (double zoom : new double[] {1, 2, 0.5}) {
				editor.getController().insertDomainMFrag(); // an empty one, where no node is in the way
				editor.getCanvas().resetGraph();
				editor.getCanvas().setZoom(zoom);
				String name = "at" + (int) (zoom * 100);
				assertTrue(editor.drop(new StringSelection(name), new Point(200, 100)));
				MouseEvent click = UCanvas.toModelEvent(editor.getCanvas(), new MouseEvent(editor.getCanvas(),
						MouseEvent.MOUSE_CLICKED, 0, MouseEvent.BUTTON1_DOWN_MASK, 200, 100, 1, false, MouseEvent.BUTTON1));
				assertEquals(name, 200 / zoom, resident(name).getPosition().getX(), 0);
				assertEquals(name, click.getX(), resident(name).getPosition().getX(), 0);
				assertEquals(name, click.getY(), resident(name).getPosition().getY(), 0);
			}
		});
	}

	/** Such a name would be saved, and the file couldn't be opened again. */
	@Test
	public void aPluginCantGiveANameThatAFileCantHave() throws Exception {
		plugin(ID, ONE_OF_EACH);
		open(null);
		on(() -> {
			click(ID + ".side");
			int nodes = model.getCurrentMFrag().getNodes().size();
			for (String[] one : new String[][] {{"1abc", "A name can't start with a digit."},
					{"two words", "Use only letters, digits and _, with no spaces or accents."},
					{"1 a", "Use only letters, digits and _, with no spaces or accents."},
					{"a\u00e7\u00e3o", "Use only letters, digits and _, with no spaces or accents."}}) {
				assertFalse(editor.getContext().drop(new StringSelection(one[0]), 0, 0));
				assertEquals(one[1], said());
			}
			assertEquals(nodes, model.getCurrentMFrag().getNodes().size());
		});
	}

	/** A node whose type isn't in any descriptor has no shape, and drawing it would fail. */
	@Test
	public void aNodeThatCantBeDrawnIsRefused() throws Exception {
		open(null);
		on(() -> {
			int nodes = model.getCurrentMFrag().getNodes().size();
			try {
				editor.getContext().addNode(new OldNode(), 0, 0);
				fail("no plug-in has registered it");
			} catch (IllegalArgumentException expected) {
				assertEquals(nodes, model.getCurrentMFrag().getNodes().size());
			}
		});
	}

	/** Listens to the editor, as a node with a state of its own would. */
	public static class ListeningNode extends IdentityNode {
		private static int told;
		private EditorContext context;

		@Override
		public void setEditorContext(EditorContext context) {
			this.context = context;
			if (context != null) {
				context.addListener(new EditorContextListener() {
					@Override
					public void modelChanged() {
						told++;
					}
				});
			}
		}
	}

	@Test
	public void aNodeStillHearsTheEditorAfterAReload() throws Exception {
		open(null);
		ListeningNode node = new ListeningNode();
		// as if it had been in the file; in an MFrag that isn't drawn, because no plug-in gives this class a shape
		MFrag hidden = model.getDomainMFragList().get(0) == model.getCurrentMFrag() ? model.getDomainMFragList().get(1)
				: model.getDomainMFragList().get(0);
		on(() -> node.onAddToMFrag(hidden));
		on(() -> {
			holder.notifyReload(this);
			ListeningNode.told = 0;
			editor.getContext().edit(() -> { });
		});
		assertSame(editor.getContext(), node.context);
		assertEquals("once, not twice", 1, ListeningNode.told);
	}

	/** An exception's own words are for whoever wrote the plug-in. */
	@Test
	public void aFaultInAPluginIsToldInTheUsersWords() throws Exception {
		plugin(ID, extension("EditorModelNotes", "broken", code(BrokenNotes.class)));
		open(null);
		on(() -> editor.getController().selectModel());
		on(() -> assertEquals("The plug-in couldn't do this. The error output says why.", said()));
	}

	/** The notes are asked again at each change of the model, and the status line stays with what it says about that. */
	@Test
	public void aFaultInAPluginsNotesIsToldOnce() throws Exception {
		plugin(ID, extension("EditorModelNotes", "broken", code(BrokenNotes.class)));
		open(null);
		on(() -> editor.getController().selectModel());
		on(() -> editor.getContext().say("Saved."));
		on(() -> editor.getController().selectModel());
		on(() -> assertEquals("Saved.", said()));
	}

	/** A model that was just read shows its page when it has notes; one with nothing to press takes the keyboard. */
	@Test
	public void aModelWithNotesOpensOnItsPage() throws Exception {
		plugin(ID, extension("EditorModelNotes", "notes", code(Plain.class)));
		open(null);
		on(() -> editor.getController().selectNode(resident("DangerToSelf")));
		on(() -> editor.showModelNotes("Model.ubf"));
		on(() -> {
			JComponent text = (JComponent) all(editor, "noteText0").get(0);
			assertTrue(text.isFocusable());
			assertEquals("Missing in the file. One node has no table.", text.getAccessibleContext().getAccessibleName());
		});
		on(() -> editor.getContext().showEntities());
	}

	@Test
	public void aPluginSaysWhichKnowledgeBaseAModelOpensWith() throws Exception {
		plugin(ID, extension("EditorKnowledgeBaseSection", "kb", code(Opening.class)));
		open(null);
		on(() -> editor.useKnowledgeBaseOfModel());
		on(() -> assertSame(Opening.given, editor.getController().getModelController().getKnowledgeBaseInUse()));
		on(() -> assertEquals("<html>Test: connected", ((AbstractButton) find("knowledgeBase")).getText()));
	}

	/** Made, and then it fails to take the model: MEBN's own again, and the note. */
	@Test
	public void aKnowledgeBaseThatCantBeFilledLeavesMebnsOwnAndSaysSo() throws Exception {
		plugin(ID, extension("EditorKnowledgeBaseSection", "kb", code(NotFilling.class)));
		open(null);
		on(() -> editor.useKnowledgeBaseOfModel());
		on(() -> assertNull(editor.getController().getModelController().getKnowledgeBaseInUse()));
		on(() -> assertEquals("The model's facts aren't used.", said()));
	}

	/** No false note: the first plug-in's failure is made good by the second's knowledge base. */
	@Test
	public void aLaterPluginsKnowledgeBaseTakesTheNoteBack() throws Exception {
		plugin(ID, extension("EditorKnowledgeBaseSection", "a", code(NotOpening.class))
				+ extension("EditorKnowledgeBaseSection", "b", code(Opening.class)));
		open(null);
		on(() -> editor.useKnowledgeBaseOfModel());
		on(() -> assertSame(Opening.given, editor.getController().getModelController().getKnowledgeBaseInUse()));
		on(() -> assertFalse(said().startsWith("The model opened with MEBN's own")));
		on(() -> editor.getController().selectModel());
		on(() -> assertTrue(all(editor, "noteText0").isEmpty()));
	}

	/** Never silently: the answers would differ. */
	@Test
	public void aModelWhoseKnowledgeBaseCantBeMadeSaysSo() throws Exception {
		plugin(ID, extension("EditorKnowledgeBaseSection", "kb", code(NotOpening.class)));
		open(null);
		on(() -> editor.useKnowledgeBaseOfModel());
		on(() -> assertNull(editor.getController().getModelController().getKnowledgeBaseInUse()));
		on(() -> editor.showModelNotes("Model.ubf"));
		on(() -> {
			JComponent text = (JComponent) all(editor, "noteText0").get(0);
			assertTrue(text.getAccessibleContext().getAccessibleName()
					.startsWith("Facts not used."));
		});
	}

	public static class Plain implements ModelNotes {
		@Override
		public List<ModelNote> notes(EditorContext context) {
			return Arrays.asList(new ModelNote("Missing in the file", "One node has no table."));
		}
	}

	public static class BrokenNotes implements ModelNotes {
		@Override
		public List<ModelNote> notes(EditorContext context) {
			throw new IllegalStateException("broken on purpose");
		}
	}

	@Test
	public void aPanelThatHasNothingForTheModelLeavesTheNodeToTheNextPlugin() throws Exception {
		plugin(ID, extension("EditorInspectorPanel", "none", code(NoPanel.class), "nodeClass", ResidentNode.class.getName())
				+ extension("EditorInspectorPanel", "any", code(Panel.class), "nodeClass", Node.class.getName()));
		open(null);
		on(() -> editor.getContext().selectNode(resident("DangerToSelf")));
		on(() -> assertEquals(1, all(editor, "pluginPanel").size()));
	}

	public static class Notes implements ModelNotes {
		static int asked;

		@Override
		public List<ModelNote> notes(EditorContext context) {
			Node node = context.getModel().getDomainResidentNode("DangerToSelf");
			return Arrays.asList(new ModelNote("Missing in the file", "One node has no table.").about(node),
					new ModelNote("Missing in the file", "Two entities have no order.").with("Details", () -> asked++));
		}
	}

	@Test
	public void thePluginsNotesAreOnTheModelsPage() throws Exception {
		plugin(ID, extension("EditorModelNotes", "notes", code(Notes.class)));
		open(null);
		on(() -> editor.getController().selectModel());
		on(() -> {
			assertEquals(1, all(editor, "modelNotes").size());
			Notes.asked = 0;
			((JButton) all(editor, "noteButton1").get(0)).doClick();
			assertEquals(1, Notes.asked);
			((JButton) all(editor, "noteNode0").get(0)).doClick();
		});
		on(() -> assertSame(resident("DangerToSelf"), editor.getController().getSelectedNode()));
	}

	/** A narrow window folds the panel, so the status line says that the file is incomplete (#4794). */
	@Test
	public void aNarrowWindowSaysTheFileWasOpenedInPart() throws Exception {
		plugin(ID, extension("EditorModelNotes", "notes", code(Warnings.class)));
		open(null);
		on(() -> {
			editor.setSize(700, 700);
			editor.showModelNotes("Model.ubf"); // before the window is laid out, as on opening a file
			layOut(editor);
		});
		on(() -> assertEquals("Opened in part: Model.ubf. Details says what is missing.",
				((unbbayes.gui.StatusLine) find("statusLine")).getText()));
	}

	/** Saving over a file that was read with parts missing asks first, until a save has worked (#5022). */
	@Test
	public void aFileWithPartsMissingAsksBeforeItIsSavedOver() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		plugin(ID, extension("EditorModelNotes", "notes", code(Missing.class)));
		holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(new File("plugins").getAbsolutePath());
		holder.setUserPluginsDirectory(new File(folder.getRoot(), "plugins"));
		File file = folder.newFile("StarTrek.ubf");
		for (File one : new File("examples/mebn/StarTrek").listFiles()) {
			Files.copy(one.toPath(), new File(folder.getRoot(), one.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
		on(() -> {
			MEBNEditorWindow empty = new MEBNEditorWindow(new MultiEntityBayesianNetwork("new"), holder);
			assertNull("a new model", empty.getSaveOverQuestion(null));
			MEBNEditorWindow window = (MEBNEditorWindow) empty.openFile(file);
			assertEquals("StarTrek.ubf was read with parts missing. Save over it?", window.getSaveOverQuestion(null));
			window.getIO().save(new File(folder.getRoot(), "Other.ubf"), window.getPersistingGraph());
			assertNull("after a save that worked", window.getSaveOverQuestion(null));
			window.dispose();

			// the classic editor writes over the same file, so it asks too
			MEBNEditorWindow again = (MEBNEditorWindow) new MEBNEditorWindow(new MultiEntityBayesianNetwork("new"), holder)
					.openFile(file);
			MEBNNetworkWindow classic = again.classicWindow();
			assertEquals("StarTrek.ubf was read with parts missing. Save over it?", classic.getSaveOverQuestion(null));
			classic.getIO().save(new File(folder.getRoot(), "Third.ubf"), classic.getPersistingGraph());
			assertNull("after a save that worked", classic.getSaveOverQuestion(null));
			classic.dispose();
			again.dispose();
		});
	}

	public static class Missing implements ModelNotes {
		@Override
		public List<ModelNote> notes(EditorContext context) {
			return Collections.singletonList(new ModelNote("Missing in the file", "A state.").asMissing());
		}
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	/** A warning has a box of its own, with what is its own inside; the link for all of them is under the boxes. */
	@Test
	public void aWarningHasItsOwnBox() throws Exception {
		plugin(ID, extension("EditorModelNotes", "notes", code(Warnings.class)));
		open(null);
		on(() -> editor.showModelNotes("Model.ubf"));
		on(() -> {
			List<Component> boxes = all(editor, "noteWarning");
			assertEquals(2, boxes.size());
			assertEquals(1, all((Container) boxes.get(0), "noteNode0").size());
			assertEquals(1, all((Container) boxes.get(1), "noteButton1").size());
			assertEquals(0, all((Container) boxes.get(1), "noteButton2").size());
			assertEquals(1, all(editor, "noteButton2").size());
		});
	}

	public static class Warnings implements ModelNotes {
		@Override
		public List<ModelNote> notes(EditorContext context) {
			Node node = context.getModel().getDomainResidentNode("DangerToSelf");
			return Arrays.asList(new ModelNote("Missing in the file", "One node has no table.").about(node).asWarning(),
					new ModelNote("Missing in the file", "T0 has no place in the order.").with("Put it in order", () -> { }).asWarning(),
					ModelNote.link("Missing in the file", "Details", () -> { }));
		}
	}

	/** Has nothing for this model (#4794). */
	public static class NoPanel implements InspectorPanel {
		@Override
		public JComponent create(EditorContext context, Node node) {
			return null;
		}
	}
}
