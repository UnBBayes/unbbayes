package unbbayes.gui;

import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionListener;
import java.util.ResourceBundle;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToolBar;
import javax.swing.Timer;

import com.formdev.flatlaf.FlatLaf;

import unbbayes.controller.IconController;

/**
 * The one tool bar of the main window of Core 5.0 (#2983, {@code docs/design/core-5.md}): <i>New</i>, <i>Open…</i>,
 * <i>Save</i>, <i>Undo</i> and <i>Redo</i> with words; and at the right end the plug-ins' buttons, the theme, the user guide
 * and the Assistant.
 * <p>
 * <i>Undo</i> and <i>Redo</i> do what the <i>Edit</i> menu does, for the window that is selected, and their tooltips name the
 * step. Nothing tells when a window gets a step: the editors of plug-ins have undo lists of their own. So the bar looks a few
 * times a second while it shows.
 */
final class MainToolBar extends WordToolBar {

	private static final long serialVersionUID = 1L;

	/** How often the bar looks whether there is something to undo or redo, in milliseconds. */
	private static final int LOOK_EVERY = 200;

	private final ResourceBundle words;
	/** The menu of now: it is made again when the plug-ins are loaded again. */
	private final transient Supplier<EditMenu> edit;
	private final transient BooleanSupplier hasWindow;
	/** Why the selected window can't be saved, or null. */
	private transient Supplier<String> saveOff = () -> null;
	private boolean saveOffShown;
	private final WordTool newTool, openTool, saveTool, undo, redo;
	private final JPanel plugIns;
	/** The line after the plug-ins' buttons. */
	private final Component afterPlugIns;
	private final Timer look = new Timer(LOOK_EVERY, e -> refresh());
	/** The button of the themes. Null until {@link #addThemes}: {@link #updateUI()} already runs in the constructor. */
	private WordTool themeTool;

	/**
	 * @param words   the texts of the main window
	 * @param edit    gives the <i>Edit</i> menu
	 * @param hasWindow whether a window is selected, which <i>Save</i> would save
	 * @param plugIns where the plug-ins' buttons are, see {@link #plugInsPlace()}
	 */
	MainToolBar(ResourceBundle words, Supplier<EditMenu> edit, BooleanSupplier hasWindow, JPanel plugIns) {
		super(words.getString("barName"));
		this.words = words;
		this.edit = edit;
		this.hasWindow = hasWindow;
		this.plugIns = plugIns;
		IconController icons = IconController.getInstance();
		newTool = addTool(WordTool.action(icons.getNewBNIcon(), words.getString("barNew")));
		openTool = addTool(WordTool.action(icons.getOpenIcon(), words.getString("barOpen")));
		saveTool = addTool(WordTool.action(icons.getSaveIcon(), words.getString("saveItem")));
		addDivider();
		Icon arrow = SvgIcons.lucide("undo-2");
		undo = addTool(WordTool.action(arrow, words.getString("undoItem")));
		redo = addTool(WordTool.action(arrow == null ? null : new Mirrored(arrow), words.getString("redoItem")));
		undo.addActionListener(e -> perform(EditMenu.Command.UNDO));
		redo.addActionListener(e -> perform(EditMenu.Command.REDO));
		addSpace();
		add(plugIns);
		addDivider();
		afterPlugIns = getComponent(getComponentCount() - 1);
		plugInsChanged();
	}

	/** @return a place for the plug-ins' bars, which this bar can stand in a row with its tools */
	static JPanel plugInsPlace() {
		JPanel place = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		place.setOpaque(false);
		return place;
	}

	/** @return a bar that plug-ins add buttons to, without a background, a border or a handle of its own */
	static JToolBar inPlace(JToolBar bar) {
		bar.setFloatable(false);
		bar.setOpaque(false);
		bar.setBorder(BorderFactory.createEmptyBorder());
		return bar;
	}

	void onNew(ActionListener action) {
		newTool.addActionListener(action);
	}

	void onOpen(ActionListener action) {
		openTool.addActionListener(action);
	}

	void onSave(ActionListener action) {
		saveTool.addActionListener(action);
	}

	/** One button for the three themes. */
	void addThemes(ActionListener light, ActionListener dark, ActionListener system) {
		JPopupMenu menu = new JPopupMenu();
		ThemeItems.addTo(menu, words, light, dark, system);
		themeTool = addTool(WordTool.menu(IconController.getInstance().getMetalIcon(), words.getString("barThemeLight"), menu)
				.shapeOnly());
		themeTool.setName("barTheme");
		showTheme();
	}

	/** A change of the theme, from this button's menu or from <i>View</i>, comes through here. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (themeTool != null) {
			showTheme();
		}
	}

	/**
	 * Gives the theme's button the shape and the words of what the window is now: a sun in light, a moon in dark (#4688).
	 * It goes by the window and never asks the system, which UnBBayes does only at the start and when <i>Match System</i>
	 * is chosen.
	 */
	private void showTheme() {
		boolean dark = FlatLaf.isLafDark();
		IconController icons = IconController.getInstance();
		themeTool.setIcon(dark ? icons.getMotifIcon() : icons.getMetalIcon());
		String key = Theme.shown() == Theme.SYSTEM ? (dark ? "barThemeSystemDark" : "barThemeSystemLight")
				: dark ? "barThemeDark" : "barThemeLight";
		themeTool.setText(words.getString(key));
		themeTool.getAccessibleContext().setAccessibleName(words.getString(key));
	}

	void addGuide(ActionListener action) {
		addTool(WordTool.action(IconController.getInstance().getHelpIcon(), words.getString("helpItem")).shapeOnly())
				.addActionListener(action);
	}

	/** Adds a tool with a word, after a line, that does what {@code button} does. */
	void addAtTheEnd(AbstractButton button) {
		WordTool tool = WordTool.action(button.getIcon(), button.getAccessibleContext().getAccessibleName());
		tool.setToolTipText(button.getToolTipText());
		tool.addActionListener(e -> button.doClick(0));
		addDivider();
		addTool(tool);
	}

	/** @param reason why the selected window can't be saved, or null when it can; see {@code UnBBayesModule.SAVE_OFF} */
	void setSaveOff(Supplier<String> reason) {
		saveOff = reason;
	}

	/** Call it when plug-ins were loaded: the line after their buttons shows only if there are any. */
	void plugInsChanged() {
		boolean any = false;
		for (Component bar : plugIns.getComponents()) {
			any |= bar.isVisible();
		}
		plugIns.setVisible(any);
		afterPlugIns.setVisible(any);
	}

	private void perform(EditMenu.Command command) {
		edit.get().perform(command);
		refresh();
	}

	/** Switches <i>Save</i>, <i>Undo</i> and <i>Redo</i> on or off, and names the steps. */
	void refresh() {
		String off = saveOff.get();
		saveTool.setEnabled(hasWindow.getAsBoolean() && off == null);
		if (off != null || saveOffShown) {
			saveTool.setToolTipText(off);
			saveOffShown = off != null;
		}
		refresh(undo, EditMenu.Command.UNDO);
		refresh(redo, EditMenu.Command.REDO);
	}

	private void refresh(WordTool tool, EditMenu.Command command) {
		EditMenu menu = edit.get();
		boolean on = menu != null && menu.canPerform(command);
		tool.setEnabled(on);
		String step = on ? menu.nameNow(command) : menu != null && command == EditMenu.Command.UNDO && menu.isNetworkUpdated() ? words.getString("undoNotUpdate") : null;
		step = tool.getText().equals(step) ? null : step;
		if (step == null ? tool.getToolTipText() != null : !step.equals(tool.getToolTipText())) {
			tool.setToolTipText(step);
		}
	}

	@Override
	public void addNotify() {
		super.addNotify();
		refresh();
		look.start();
	}

	@Override
	public void removeNotify() {
		look.stop();
		super.removeNotify();
	}

	/** An icon seen in a mirror: Lucide's redo arrow is its undo arrow the other way round. */
	private static final class Mirrored implements Icon {

		private final Icon icon;

		private Mirrored(Icon icon) {
			this.icon = icon;
		}

		@Override
		public int getIconWidth() {
			return icon.getIconWidth();
		}

		@Override
		public int getIconHeight() {
			return icon.getIconHeight();
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D mirrored = (Graphics2D) g.create();
			mirrored.translate(2 * x + getIconWidth(), 0);
			mirrored.scale(-1, 1);
			icon.paintIcon(c, mirrored, x, y);
			mirrored.dispose();
		}
	}
}
