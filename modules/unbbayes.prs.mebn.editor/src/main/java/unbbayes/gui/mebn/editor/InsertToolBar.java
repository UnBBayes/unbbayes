package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import unbbayes.gui.WordTool;
import unbbayes.gui.WordToolBar;
import unbbayes.gui.mebn.plugin.EditorTool;
import unbbayes.util.extension.dto.INodeClassDataTransferObject;

/**
 * The bar above the canvas (#2878): <i>Select</i>, then what the user can add, then <i>More nodes</i> with the plug-ins' node
 * types, the plug-ins' own tools, and <i>Delete</i> at the right end. A tool that draws stays on until the user chooses
 * another one; <i>MFrag</i> and <i>Delete</i> act at once.
 */
class InsertToolBar extends WordToolBar {

	private static final long serialVersionUID = 1L;

	/** What a click on an empty place of the canvas does while a tool is on. */
	interface Use {
		void at(double x, double y) throws Exception;
	}

	/** The <i>Arc</i> tool: the user drags from one node to another, and a click does nothing. */
	static final Use ARC = (x, y) -> { };

	/** What the bar asks of the editor. */
	interface Host {

		/**
		 * Another tool is on.
		 *
		 * @param use null for <i>Select</i>
		 * @param hint how to use it, for the status line; null for a plug-in's own tool and for <i>Select</i>
		 */
		void choose(Use use, String hint);

		void addNode(Part kind, double x, double y) throws Exception;

		void addPluginNode(INodeClassDataTransferObject type, double x, double y) throws Exception;

		/** Uses a plug-in's own tool. */
		void use(EditorTool tool, double x, double y) throws Exception;

		void addMFrag();

		void deleteSelected();
	}

	/** Where a tool keeps its own tooltip while another one says why it is off. */
	private static final String HINT = "InsertToolBar.hint";

	private final transient Host host;
	private final Words words;
	private final ButtonGroup group = new ButtonGroup();
	private final WordTool select;
	private final WordTool more;
	private final JPopupMenu nodeTypeMenu;
	private final transient Supplier<Collection<INodeClassDataTransferObject>> nodeTypes;

	/**
	 * @param nodeTypes the node types of the plug-ins that are loaded now; asked each time the menu opens
	 * @param tools the tools that plug-ins add
	 */
	InsertToolBar(Words words, Host host, Supplier<Collection<INodeClassDataTransferObject>> nodeTypes,
			List<EditorPlugins.Added<EditorTool>> tools) {
		super(words.get("tools"));
		this.words = words;
		this.host = host;
		this.nodeTypes = nodeTypes;
		setName("tools");

		select = mode("toolSelect", new SelectIcon(), words.get("toolSelect"), null, null);
		select.setSelected(true);
		addDivider();
		add("toolMFrag", WordTool.action(new PartIcon(Part.MFRAG), words.get("kindMFrag")))
				.addActionListener(e -> host.addMFrag());
		node("toolResident", Part.RESIDENT);
		node("toolInput", Part.INPUT);
		node("toolContext", Part.CONTEXT);
		node("toolVariable", Part.VARIABLE);
		mode("toolArc", ToolIcon.ARC, words.get("toolArc"), ARC, words.get("arcHint"));
		addDivider();
		nodeTypeMenu = nodeTypeMenu();
		more = add("toolMore", WordTool.menu(null, words.get("toolMore"), nodeTypeMenu));
		group.add(more);
		for (EditorPlugins.Added<EditorTool> tool : tools) {
			mode(tool.id, tool.icon == null ? new PartIcon(Part.OTHER) : tool.icon, tool.name,
					(x, y) -> host.use(tool.code, x, y), null).putClientProperty(HINT, tool.description);
		}
		setPaused(false); // shows the tooltips
		addSpace();
		WordTool delete = add("toolDelete", WordTool.action(ToolIcon.DELETE, words.get("menuDelete")));
		delete.setLosesWordFirst(true);
		delete.addActionListener(e -> host.deleteSelected());
	}

	private void node(String name, Part kind) {
		mode(name, new PartIcon(kind), words.get(name), (x, y) -> host.addNode(kind, x, y), words.get("nodeHint", words.get(kind.key)));
	}

	private WordTool mode(String name, Icon shape, String word, Use use, String hint) {
		WordTool tool = add(name, WordTool.mode(shape, word));
		group.add(tool);
		tool.addActionListener(e -> host.choose(use, hint));
		return tool;
	}

	private WordTool add(String name, WordTool tool) {
		tool.setName(name);
		tool.putClientProperty("html.disable", Boolean.TRUE); // a plug-in's name is only text
		return addTool(tool);
	}

	/** The menu is filled when it opens, so it has the types of the plug-ins that are loaded then. */
	private JPopupMenu nodeTypeMenu() {
		JPopupMenu menu = new JPopupMenu();
		menu.setName("moreNodesMenu");
		menu.addPopupMenuListener(new PopupMenuListener() {

			@Override
			public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
				fill(menu);
			}

			@Override
			public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
				// nothing to do
			}

			@Override
			public void popupMenuCanceled(PopupMenuEvent e) {
				// nothing to do
			}
		});
		fill(menu); // its size is asked for before it opens
		return menu;
	}

	private void fill(JPopupMenu menu) {
		menu.removeAll();
		for (INodeClassDataTransferObject type : nodeTypes.get()) {
			JMenuItem item = new JMenuItem();
			item.putClientProperty("html.disable", Boolean.TRUE); // before the text, which is read at once
			item.setText(type.getName());
			item.setName("nodeType." + type.getName());
			item.setIcon(type.getIcon() == null ? new PartIcon(Part.OTHER) : type.getIcon());
			item.setToolTipText(type.getDescription());
			item.addActionListener(e -> {
				more.setSelected(true);
				host.choose((x, y) -> host.addPluginNode(type, x, y), words.get("nodeHint", type.getName()));
			});
			menu.add(item);
		}
		if (menu.getComponentCount() == 0) {
			menu.add(new JMenuItem(words.get("moreNone"))).setEnabled(false);
		}
	}

	/** Marks <i>Select</i> as the tool that is on. It doesn't tell the host. */
	void select() {
		select.setSelected(true);
	}

	/** While editing is paused only <i>Select</i> works, and the others say why. */
	void setPaused(boolean paused) {
		for (Component tool : getComponents()) {
			if (tool instanceof WordTool && tool != select) {
				WordTool button = (WordTool) tool;
				button.setEnabled(!paused);
				button.setToolTipText(paused ? words.get("editingPaused") : (String) button.getClientProperty(HINT));
			}
		}
	}

	/** @return the menu of <i>More nodes</i>, for tests */
	JPopupMenu getNodeTypeMenu() {
		return nodeTypeMenu;
	}
}
