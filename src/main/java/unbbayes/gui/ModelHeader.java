package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Line2D;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.gui.util.Shortcuts;

/**
 * The row above <i>Model</i> in the window of Core 5.0 (#2985): <i>Model · Beliefs</i>, <i>More</i> and <i>See beliefs</i>. It
 * takes the place of today's row of icons and presses its buttons, which are out of sight, as {@link ModelTools} does.
 */
final class ModelHeader extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int MODEL = 0;
	private static final int BELIEFS = 1;

	/** Opens and closes the list of the nodes; it shows only while the window is too narrow for the list. */
	private final JToggleButton list;
	private final Component afterList = Box.createHorizontalStrut(UIScale.scale(10));
	/** Opens and closes the panel; it shows only while the window is too narrow for it, as in Beliefs (#4851). */
	private final JToggleButton details;
	private final Component afterDetails = Box.createHorizontalStrut(UIScale.scale(10));
	private final ViewSwitch views;
	private final JButton more;
	/** The look of a default button, for a button that isn't the real one. */
	static final String MAIN_CHOICE = "background:$Button.default.background;foreground:$Button.default.foreground;"
			+ "borderColor:$Button.default.borderColor;hoverBackground:$Button.default.hoverBackground;"
			+ "pressedBackground:$Button.default.pressedBackground";

	private final JButton seeBeliefs;
	private OpenCopyAction openCopy;

	ModelHeader(PNEditionPane pane, NetworkWindow window, ResourceBundle words) {
		setName("modelHeader");
		setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
		int side = UIScale.scale(12);
		int above = UIScale.scale(6);
		setBorder(BorderFactory.createEmptyBorder(above, side, above, side));
		AbstractButton compile = pane.getBtnCompile();

		list = new JToggleButton(words.getString("modelList"));
		list.setName("modelList");
		list.setToolTipText(words.getString("modelListHint"));
		list.setVisible(false);
		afterList.setVisible(false);

		details = new JToggleButton(words.getString("columnsDetails"));
		details.setName("modelDetails");
		details.setToolTipText(words.getString("columnsDetailsHint"));
		details.setVisible(false);
		afterDetails.setVisible(false);

		views = new ViewSwitch(words.getString("modelView"), words.getString("viewModel"), words.getString("viewBeliefs"));
		views.setNameAt(MODEL, "viewModel");
		views.setNameAt(BELIEFS, "viewBeliefs");
		views.addChangeListener(e -> {
			if (views.getSelectedIndex() == BELIEFS) {
				views.setSelectedIndex(MODEL); // this row is only in Model, and stays there if the network can't be compiled
				compile.doClick(0);
			}
		});

		more = new JButton(words.getString("modelMore"), new MenuArrow());
		more.setName("modelMore");
		more.setHorizontalTextPosition(SwingConstants.LEADING);
		more.setIconTextGap(UIScale.scale(8));
		MenuClicks.open(more, () -> {
			JPopupMenu menu = menu(pane, window, words);
			menu.addPopupMenuListener(new Outline(more));
			Dimension size = menu.getPreferredSize();
			menu.show(more, more.getWidth() - size.width, more.getHeight()); // its right side under the button's
			return menu;
		});

		seeBeliefs = new JButton(words.getString("seeBeliefs"));
		seeBeliefs.setName("seeBeliefs");
		// the look of a default button, for the main choice; not made the real one, which would take Enter from the window
		seeBeliefs.putClientProperty("FlatLaf.style", MAIN_CHOICE);
		seeBeliefs.addActionListener(e -> compile.doClick(0));

		add(list);
		add(afterList);
		add(views);
		add(Box.createHorizontalGlue());
		add(details);
		add(afterDetails);
		add(more);
		add(Box.createHorizontalStrut(UIScale.scale(10)));
		add(seeBeliefs);
		Runnable follow = () -> followCompile(compile, window, words);
		compile.addPropertyChangeListener("enabled", e -> follow.run());
		compile.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentShown(ComponentEvent e) {
				follow.run();
			}

			@Override
			public void componentHidden(ComponentEvent e) {
				follow.run();
			}
		});
		follow.run();
	}

	/**
	 * Makes the buttons <i>List</i> and <i>Details</i> open the list and the panel of these columns when there is no room
	 * for them beside the canvas.
	 */
	void follow(EditorColumns columns) {
		list.addActionListener(e -> columns.setListOpen(list.isSelected()));
		details.addActionListener(e -> columns.setPanelOpen(details.isSelected()));
		Runnable follow = () -> {
			list.setVisible(columns.isListFolded());
			afterList.setVisible(columns.isListFolded());
			list.setSelected(columns.isListOpen());
			details.setVisible(columns.isPanelFolded());
			afterDetails.setVisible(columns.isPanelFolded());
			details.setSelected(columns.isPanelOpen());
		};
		columns.addChangeListener(e -> follow.run());
		follow.run();
	}

	/** Makes <i>See beliefs</i> the main choice, or not: not while a line says why it would end the same way. */
	void setSeeBeliefsMain(boolean main) {
		seeBeliefs.putClientProperty("FlatLaf.style", main ? MAIN_CHOICE : null);
	}

	/** OOBN and MSBN hide the button in their windows, where a network alone has no beliefs; then nothing here leads to them. */
	private void followCompile(AbstractButton compile, NetworkWindow window, ResourceBundle words) {
		boolean empty = !compile.isEnabled() && window.getSingleEntityNetwork().getNodeCount() == 0;
		seeBeliefs.setToolTipText(words.getString(empty ? "seeBeliefsEmpty" : "seeBeliefsHint"));
		seeBeliefs.setVisible(compile.isVisible());
		views.setVisible(compile.isVisible());
		seeBeliefs.setEnabled(compile.isEnabled());
		views.setEnabledAt(BELIEFS, compile.isEnabled(), seeBeliefs.getToolTipText());
	}

	/** @return a new menu <i>More</i>, whose entries are on and off, there or not, as today's buttons are now */
	JPopupMenu menu(PNEditionPane pane, NetworkWindow window, ResourceBundle words) {
		JPopupMenu menu = new JPopupMenu();
		press(menu, "moreAccuracy", pane.getBtnEvaluate(), words);
		press(menu, "moreGroups", pane.getBtnHierarchy(), words);
		JMenuItem filter = item(menu, "moreFilter", words, Shortcuts.menuKey(KeyEvent.VK_L),
				() -> window.getGraphPane().new SearchNodeKeyManager().showFilterFromMenu());
		filter.setVisible(pane.getBtnFilterNodes().isVisible());
		filter.setEnabled(pane.getBtnFilterNodes().isEnabled());
		press(menu, "moreCanvasSize", pane.getBtnResizeCanvas(), words);
		if (openCopy == null) {
			openCopy = new OpenCopyAction(window);
		}
		if (window.getUnbbayesFrame() != null) { // else the window is a part of a plug-in's own, and a copy would have no place
			openCopy.refresh();
			menu.add(new JMenuItem(openCopy)).setName("moreOpenCopy");
		}
		menu.addSeparator();
		boolean canPrint = PrintChoice.canPrint(window);
		item(menu, "filePrint", words, Shortcuts.menuKey(KeyEvent.VK_P),
				() -> PrintChoice.ask(SwingUtilities.getWindowAncestor(this), window, false, words)).setEnabled(canPrint);
		item(menu, "filePicture", words, null,
				() -> PrintChoice.ask(SwingUtilities.getWindowAncestor(this), window, true, words)).setEnabled(canPrint);
		if (pane.getBtnGlobalOption().isVisible()) { // a plug-in can hide it
			menu.addSeparator();
			item(menu, "moreOptions", words, null, window::showOptions)
					.setEnabled(pane.getBtnGlobalOption().isEnabled() && OptionsDialog.canOpen(window));
		}
		return menu;
	}

	private static void press(JPopupMenu menu, String key, AbstractButton today, ResourceBundle words) {
		JMenuItem item = item(menu, key, words, null, () -> today.doClick(0));
		item.setVisible(today.isVisible());
		item.setEnabled(today.isEnabled());
	}

	static JMenuItem item(JPopupMenu menu, String key, ResourceBundle words, KeyStroke keys, Runnable action) {
		JMenuItem item = new JMenuItem(words.getString(key));
		item.setName(key);
		item.setAccelerator(keys);
		item.addActionListener(e -> action.run());
		menu.add(item);
		return item;
	}

	/** Outlines <i>More</i> in blue while its menu is open: the rule of the design for every button with a menu. */
	static final class Outline implements PopupMenuListener {

		private final JButton more;

		Outline(JButton more) {
			this.more = more;
		}

		@Override
		public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
			more.putClientProperty("FlatLaf.style", "borderColor:$Component.focusedBorderColor;"
					+ "hoverBorderColor:$Component.focusedBorderColor;focusedBorderColor:$Component.focusedBorderColor");
		}

		@Override
		public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
			more.putClientProperty("FlatLaf.style", null);
		}

		@Override
		public void popupMenuCanceled(PopupMenuEvent e) {
			// popupMenuWillBecomeInvisible comes too
		}
	}

	/** An arrow that points down, in the colour of the text. */
	static final class MenuArrow implements Icon {

		@Override
		public void paintIcon(Component c, Graphics g0, int x, int y) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g.translate(x, y);
			g.scale(UIScale.scale(1f), UIScale.scale(1f));
			g.setColor(c.getForeground());
			g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(new Line2D.Double(1, 1.5, 4.5, 5));
			g.draw(new Line2D.Double(4.5, 5, 8, 1.5));
			g.dispose();
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(9);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(6);
		}
	}
}
