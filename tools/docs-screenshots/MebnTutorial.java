import java.awt.Component;
import java.awt.Container;
import java.awt.event.InputEvent;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JList;
import javax.swing.JTree;
import javax.swing.ListModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "A first MEBN model and query" ({@code docs/tutorials/mebn.md}), issue #420 (#443). Run it
 * with the MEBN plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the one the
 * page describes, through the same menus, buttons and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-mtheory.png}: File &gt; Open, {@code StarTrek.ubf}; the DangerToSelf MFrag chosen in the
 * MTheory tree;</li>
 * <li>{@code 02-kb-loaded.png}: Load Knowledge Base, {@code KnowledgeBase_Situation1.plm}, and the message that
 * it loaded;</li>
 * <li>{@code 03-findings.png}: the findings pane, with the findings of StarshipClass the file holds;</li>
 * <li>{@code 04-query-node.png}: Execute Query, the random variable DangerToSelf chosen;</li>
 * <li>{@code 05-query-arguments.png}: its arguments, ST0 and T0;</li>
 * <li>{@code 06-ssbn.png}: the situation-specific Bayesian network (SSBN) the query builds, compiled;</li>
 * <li>{@code 07-new-finding.png}: Return to edit mode, a new finding StarshipClass(ST3) = Freighter;</li>
 * <li>{@code 08-ssbn-freighter.png}: the same query again, with the new finding.</li>
 * </ol>
 * Arguments: output folder, the MTheory ({@code StarTrek.ubf}); the knowledge base is
 * {@code KnowledgeBase_Situation1.plm} in the same folder.
 * <p>
 * The MEBN buttons have icons and no text, and their tooltips change with the language, so the scenario finds
 * them by their place in the plug-in's panels (classes looked up by name). It uses only core classes and
 * reflection, so it compiles without the plug-in's jar.
 */
public final class MebnTutorial {

	private MebnTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code StarTrek.ubf}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			run(args);
		} catch (Throwable t) {
			// UnBBayes keeps threads alive: end the JVM, or a failed step would hang the capture
			t.printStackTrace();
			System.exit(1);
		}
	}

	/** The steps; see the class comment. */
	private static void run(String[] args) throws Exception {
		File out = new File(args[0]);
		File mtheory = new File(args[1]);
		File kb = new File(mtheory.getParentFile(), "KnowledgeBase_Situation1.plm");
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open, the MTheory; then the DangerToSelf MFrag in the MTheory tree
		JInternalFrame window = openMTheory(frame, mtheory);
		selectInTree(window, "MTheoryTree", "DangerToSelf_MFrag");
		Shots.shoot(frame, out, "01-mtheory.png");

		// 2. Load Knowledge Base (first button of the KB tool bar), the findings file, and the message
		Dialogs.clickLater(buttons(find(window, "DefaultKBToolBar")).get(0));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), kb);
		JDialog loaded = waitForMessage("Knowledge Base was successfully loaded",
				"Base de conhecimento carregado com sucesso");
		Dialogs.shootWithDialog(frame, loaded, out, "02-kb-loaded.png");
		Dialogs.click(loaded, "OK");
		Shots.settle();

		// 3. The findings pane (fifth tab button), StarshipClass selected: the findings the file holds. The pane
		// shares the left column with the description: drag the divider down to see it all.
		showFindingsPane(window);
		Shots.onEdt(() -> {
			for (Component c : allOf(find(window, "MEBNEditionPane"), javax.swing.JSplitPane.class)) {
				javax.swing.JSplitPane s = (javax.swing.JSplitPane) c;
				if (s.getOrientation() == javax.swing.JSplitPane.VERTICAL_SPLIT
						&& findOrNull(s, "DescriptionPane", false) != null) {
					s.setDividerLocation(0.8);
				}
			}
		});
		Shots.settle();
		selectInList(find(find(window, "MEBNEditionPane"), "RandomVariableFindingEdtitionPane"), "StarshipClass");
		Shots.shoot(frame, out, "03-findings.png");

		// 4. Execute Query (first button of the global tool bar): the random variable
		query(frame, window, out, "04-query-node.png", "05-query-arguments.png", "DangerToSelf", "ST0", "T0");
		waitForSsbn(window);
		Shots.shoot(frame, out, "06-ssbn.png");

		// 5. Return to edit mode (the pencil of the SSBN tool bar), the findings pane: StarshipClass, edit,
		// ST3 = Freighter, add
		AbstractButton editMode = (AbstractButton) field(find(window, "SSBNCompilationPane"), "editMode");
		Shots.onEdt(editMode::doClick);
		Shots.settle();
		showFindingsPane(window);
		Container findings = find(find(window, "MEBNEditionPane"), "RandomVariableFindingEdtitionPane");
		selectInList(findings, "StarshipClass");
		// the list's tool bar: an empty panel, Edit finding, Remove finding, an empty panel
		AbstractButton edit = buttons(ownToolBar(find(findings, "RandomVariableListPane"))).get(0);
		Shots.onEdt(edit::doClick);
		Shots.settle();
		Container argumentPane = find(findings, "FindingArgumentPane");
		List<JComboBox<?>> combos = combos(argumentPane);
		// the argument (a Starship), then the state
		Shots.onEdt(() -> {
			selectItem(combos.get(0), "ST3");
			selectItem(combos.get(combos.size() - 1), "Freighter");
		});
		Shots.shoot(frame, out, "07-new-finding.png");
		// the edition pane's tool bar: an empty panel, Back, Add finding, an empty panel
		AbstractButton add = buttons(ownToolBar(find(findings, "RandomVariableInstanceEditionPane"))).get(1);
		Shots.onEdt(add::doClick);
		Shots.settle();

		// 6. The same query again
		query(frame, window, null, null, null, "DangerToSelf", "ST0", "T0");
		waitForSsbn(window);
		Shots.shoot(frame, out, "08-ssbn-freighter.png");

		Shots.quit();
	}

	/**
	 * Opens an MTheory with File &gt; Open and maximizes its window.
	 *
	 * @param frame the main window
	 * @param file the {@code .ubf} file
	 * @return the MTheory's window
	 * @throws Exception if it does not open
	 */
	static JInternalFrame openMTheory(UnBBayesFrame frame, File file) throws Exception {
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), file);
		JInternalFrame window = waitForWindow(frame, "MEBNNetworkWindow");
		Shots.onEdt(() -> {
			try {
				window.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.settle();
		return window;
	}

	/**
	 * Runs a query through the Execute Query dialog: the random variable, the arrow to the arguments, the
	 * arguments, then the Execute button. Returns once the dialog's Execute button is clicked; see
	 * {@link #waitForSsbn}.
	 *
	 * @param frame the main window
	 * @param window the MTheory's window
	 * @param out the folder of the images
	 * @param shotNode file name of the picture of the first page, or null for none
	 * @param shotArguments file name of the picture of the second page, or null for none
	 * @param node the random variable (resident node), e.g. {@code DangerToSelf}
	 * @param arguments its arguments, entity instances such as {@code ST0}, in order
	 * @throws Exception if a step fails
	 */
	static void query(UnBBayesFrame frame, JInternalFrame window, File out, String shotNode, String shotArguments,
			String node, String... arguments) throws Exception {
		Dialogs.clickLater(buttons(find(window, "ToolBarGlobalOptions")).get(0));
		JDialog dialog = Dialogs.waitForDialogOfClass("QueryPanel");
		selectInList(dialog, node);
		if (shotNode != null) {
			Dialogs.shootWithDialog(frame, dialog, out, shotNode);
		}
		// first page's tool bar: an empty label, Close, Next
		List<AbstractButton> first = buttons(ownToolBar(dialog.getContentPane()));
		Shots.onEdt(() -> first.get(first.size() - 1).doClick());
		Shots.settle();
		List<JComboBox<?>> combos = combos(dialog);
		Shots.onEdt(() -> {
			for (int i = 0; i < arguments.length; i++) {
				selectItem(combos.get(i), arguments[i]);
			}
			dialog.pack();
		});
		if (shotArguments != null) {
			Dialogs.shootWithDialog(frame, dialog, out, shotArguments);
		}
		// second page's tool bar: an empty label, Back, Close, Execute
		List<AbstractButton> second = buttons(ownToolBar(dialog.getContentPane()));
		Dialogs.clickLater(second.get(second.size() - 1));
	}

	/** @return the value of a private field of a plug-in object, for buttons that have no text */
	static Object field(Object owner, String name) {
		try {
			java.lang.reflect.Field f = owner.getClass().getDeclaredField(name);
			f.setAccessible(true);
			return f.get(owner);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("no field " + name + " in " + owner.getClass().getName(), e);
		}
	}

	/**
	 * @param pane a panel with a tool bar of its own at its edge
	 * @return that tool bar, a direct child (deeper tool bars belong to other parts, and scroll bars have
	 *         buttons too)
	 */
	static Container ownToolBar(Container pane) {
		for (Component c : pane.getComponents()) {
			if (c instanceof javax.swing.JToolBar) {
				return (Container) c;
			}
		}
		throw new IllegalStateException("no tool bar in " + pane.getClass().getName());
	}

	/** Clicks the fifth button above the left column, Show findings editing pane. */
	private static void showFindingsPane(JInternalFrame window) throws Exception {
		Shots.onEdt(() -> buttonsOfClass(find(window, "MEBNEditionPane"), "ButtonTab").get(4).doClick());
		Shots.settle();
	}

	/** @return every component of that class under {@code root}, depth first */
	private static List<Component> allOf(Container root, Class<?> type) {
		List<Component> list = new ArrayList<Component>();
		for (Component c : root.getComponents()) {
			if (type.isInstance(c)) {
				list.add(c);
			}
			if (c instanceof Container) {
				list.addAll(allOf((Container) c, type));
			}
		}
		return list;
	}

	/**
	 * Waits for a message dialog showing one of the texts (one per language).
	 *
	 * @param texts the message in each language the scenario runs in
	 * @return the dialog
	 * @throws Exception if none appears within a minute
	 */
	static JDialog waitForMessage(String... texts) throws Exception {
		for (int i = 0; i < 300; i++) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (java.awt.Window w : java.awt.Window.getWindows()) {
					for (String text : texts) {
						if (w instanceof JDialog && w.isShowing() && hasText(w, text)) {
							found[0] = (JDialog) w;
						}
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no message " + String.join(" or ", texts));
	}

	/** Waits until the window shows the SSBN (its compilation pane is visible) and the query dialog is gone. */
	static void waitForSsbn(JInternalFrame window) throws Exception {
		for (int i = 0; i < 600; i++) {
			boolean[] done = new boolean[1];
			Shots.onEdt(() -> {
				Container ssbn = find(window, "SSBNCompilationPane");
				boolean dialogOpen = false;
				for (java.awt.Window w : java.awt.Window.getWindows()) {
					dialogOpen |= w.isShowing() && w.getClass().getSimpleName().equals("QueryPanel");
				}
				done[0] = ssbn != null && ssbn.isShowing() && !dialogOpen;
			});
			if (done[0]) {
				Shots.settle();
				return;
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("the SSBN did not appear");
	}

	/** Waits for an internal window of the given class (without package) to be the selected one. */
	static JInternalFrame waitForWindow(UnBBayesFrame frame, String simpleName) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] selected = new JInternalFrame[1];
			Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
			if (selected[0] != null && selected[0].getClass().getSimpleName().equals(simpleName)) {
				Shots.settle();
				return selected[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no " + simpleName + " opened");
	}

	/**
	 * @param root where to look
	 * @param simpleName a class name without its package, e.g. {@code DefaultKBToolBar}
	 * @return the first component of that class that is showing (panes are rebuilt and old copies stay
	 *         hidden), else the first one, depth first
	 * @throws IllegalStateException if there is none
	 */
	static Container find(Container root, String simpleName) {
		Container found = findOrNull(root, simpleName, true);
		if (found == null) {
			found = findOrNull(root, simpleName, false);
		}
		if (found == null) {
			throw new IllegalStateException("no " + simpleName + " in " + root.getClass().getSimpleName());
		}
		return found;
	}

	private static Container findOrNull(Container root, String simpleName, boolean showing) {
		for (Component c : root.getComponents()) {
			if (c instanceof Container) {
				if (c.getClass().getSimpleName().equals(simpleName) && (!showing || c.isShowing())) {
					return (Container) c;
				}
				Container inner = findOrNull((Container) c, simpleName, showing);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}

	/** @return the buttons under {@code root}, depth first, in the order they are laid out */
	static List<AbstractButton> buttons(Container root) {
		List<AbstractButton> list = new ArrayList<AbstractButton>();
		for (Component c : root.getComponents()) {
			if (c instanceof AbstractButton) {
				list.add((AbstractButton) c);
			} else if (c instanceof Container && !(c instanceof JComboBox)) {
				list.addAll(buttons((Container) c));
			}
		}
		return list;
	}

	/** @return the buttons of the given class (without package) under {@code root}, depth first */
	static List<AbstractButton> buttonsOfClass(Container root, String simpleName) {
		List<AbstractButton> list = new ArrayList<AbstractButton>();
		for (AbstractButton b : buttons(root)) {
			if (b.getClass().getSimpleName().equals(simpleName)) {
				list.add(b);
			}
		}
		return list;
	}

	/** @return the combo boxes under {@code root}, depth first */
	@SuppressWarnings("unchecked")
	static List<JComboBox<?>> combos(Container root) {
		List<JComboBox<?>> list = new ArrayList<JComboBox<?>>();
		for (Component c : root.getComponents()) {
			if (c instanceof JComboBox) {
				list.add((JComboBox<?>) c);
			} else if (c instanceof Container) {
				list.addAll(combos((Container) c));
			}
		}
		return list;
	}

	/** Chooses the item whose text is {@code text} (an entity instance or a state), as a user does. */
	static void selectItem(JComboBox<?> combo, String text) {
		for (int i = 0; i < combo.getItemCount(); i++) {
			Object item = combo.getItemAt(i);
			if (item != null && (text.equals(item.toString()) || item.toString().startsWith(text + " "))) {
				combo.setSelectedIndex(i);
				return;
			}
		}
		List<Object> items = new ArrayList<Object>();
		for (int i = 0; i < combo.getItemCount(); i++) {
			items.add(combo.getItemAt(i));
		}
		throw new IllegalStateException("no item " + text + " in a combo box with " + items);
	}

	/**
	 * Selects, in the first list under {@code root}, the random variable (resident node) of that name, as a
	 * click on it does. The lists hold resident nodes, or wrappers with {@code getResidentNode()}.
	 */
	static void selectInList(Container root, String nodeName) throws Exception {
		JList<?> list = (JList<?>) Dialogs.component(root, JList.class);
		Shots.onEdt(() -> {
			ListModel<?> model = list.getModel();
			for (int i = 0; i < model.getSize(); i++) {
				if (nodeName.equals(nameOf(model.getElementAt(i)))) {
					list.setSelectedIndex(i);
					list.ensureIndexIsVisible(i);
					return;
				}
			}
			throw new IllegalStateException("no " + nodeName + " in the list");
		});
		Shots.settle();
	}

	/** @return the name of a resident node, or of the node a list wrapper holds */
	private static String nameOf(Object element) {
		try {
			Object node = element;
			try {
				Method wrapped = element.getClass().getMethod("getResidentNode");
				wrapped.setAccessible(true);
				node = wrapped.invoke(element);
			} catch (NoSuchMethodException notAWrapper) {
				// a resident node itself
			}
			return ((unbbayes.prs.Node) node).getName();
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Double-clicks the tree node with that text in the tree of the given class. The MTheory tree reacts to
	 * mouse presses, not to selection, so two clicks are sent at the node's place.
	 */
	private static void selectInTree(Container root, String treeClass, String text) throws Exception {
		JTree tree = (JTree) find(root, treeClass);
		Shots.onEdt(() -> {
			TreeNode top = (TreeNode) tree.getModel().getRoot();
			TreePath path = pathTo(new TreePath(top), top, text);
			if (path == null) {
				throw new IllegalStateException("no " + text + " in the tree");
			}
			tree.scrollPathToVisible(path);
			java.awt.Rectangle r = tree.getPathBounds(path);
			int x = r.x + r.width / 2, y = r.y + r.height / 2;
			long now = System.currentTimeMillis();
			for (int clicks = 1; clicks <= 2; clicks++) {
				for (int id : new int[] { java.awt.event.MouseEvent.MOUSE_PRESSED,
						java.awt.event.MouseEvent.MOUSE_RELEASED, java.awt.event.MouseEvent.MOUSE_CLICKED }) {
					// the tree compares getModifiers() with BUTTON1_MASK
					tree.dispatchEvent(new java.awt.event.MouseEvent(tree, id, now, InputEvent.BUTTON1_MASK, x, y,
							clicks, false, java.awt.event.MouseEvent.BUTTON1));
				}
			}
		});
		Shots.settle();
	}

	private static TreePath pathTo(TreePath path, TreeNode node, String text) {
		Object value = node instanceof DefaultMutableTreeNode ? ((DefaultMutableTreeNode) node).getUserObject() : node;
		if (value != null && text.equals(value.toString())) {
			return path;
		}
		for (int i = 0; i < node.getChildCount(); i++) {
			TreeNode child = node.getChildAt(i);
			TreePath found = pathTo(path.pathByAddingChild(child), child, text);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** @return whether a component under {@code c} shows exactly this text (a label or a button) */
	private static boolean hasText(Component c, String text) {
		if (c instanceof javax.swing.JLabel && text.equals(((javax.swing.JLabel) c).getText())
				|| c instanceof AbstractButton && text.equals(((AbstractButton) c).getText())) {
			return true;
		}
		if (c instanceof Container) {
			for (Component child : ((Container) c).getComponents()) {
				if (hasText(child, text)) {
					return true;
				}
			}
		}
		return false;
	}
}
