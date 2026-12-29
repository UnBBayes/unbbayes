package unbbayes.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.gui.util.Shortcuts;

/**
 * The row above <i>Beliefs</i> in the window of Core 5.0 (#2989): <i>Model · Beliefs</i>, <i>More</i> and <i>Clear evidence</i>. It
 * takes the place of today's row of icons and presses its buttons, which are out of sight, as {@link ModelHeader} does.
 */
final class BeliefsHeader extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int MODEL = 0;
	private static final int BELIEFS = 1;

	private OpenCopyAction openCopy;

	BeliefsHeader(PNCompilationPane pane, NetworkBeliefs beliefs, ResourceBundle words) {
		setName("beliefsHeader");
		setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
		int side = UIScale.scale(12);
		int above = UIScale.scale(6);
		setBorder(BorderFactory.createEmptyBorder(above, side, above, side));

		ViewSwitch views = new ViewSwitch(words.getString("modelView"), words.getString("viewModel"), words.getString("viewBeliefs"));
		views.setNameAt(MODEL, "beliefsToModel");
		views.setNameAt(BELIEFS, "beliefsView");
		views.setSelectedIndex(BELIEFS);
		views.addChangeListener(e -> {
			if (views.getSelectedIndex() == MODEL) {
				views.setSelectedIndex(BELIEFS); // this row is only in Beliefs
				pane.getEditMode().doClick(0);
			}
		});

		JButton more = new JButton(words.getString("modelMore"), new ModelHeader.MenuArrow());
		more.setName("beliefsMore");
		more.setHorizontalTextPosition(SwingConstants.LEADING);
		more.setIconTextGap(UIScale.scale(8));
		MenuClicks.open(more, () -> {
			JPopupMenu menu = menu(pane, beliefs, words);
			menu.addPopupMenuListener(new ModelHeader.Outline(more));
			Dimension size = menu.getPreferredSize();
			menu.show(more, more.getWidth() - size.width, more.getHeight()); // its right side under the button's
			return menu;
		});

		JButton clear = new JButton(words.getString("clearEvidence"));
		clear.setName("clearEvidence");
		clear.setEnabled(false);
		clear.addActionListener(e -> pane.getReset().doClick(0));
		beliefs.addListener(() -> clear.setEnabled(!beliefs.getUpdates().getObservations().isEmpty()));

		JToggleButton list = toggle("modelList", "modelListHint", words), details = toggle("columnsDetails", "columnsDetailsHint", words);
		EditorColumns columns = beliefs.getColumns();
		list.addActionListener(e -> columns.setListOpen(list.isSelected()));
		details.addActionListener(e -> columns.setPanelOpen(details.isSelected()));
		Component afterList = Box.createHorizontalStrut(UIScale.scale(10)), afterDetails = Box.createHorizontalStrut(UIScale.scale(10));
		Runnable follow = () -> { // they show only while the window is too narrow for the list and the panel
			list.setVisible(columns.isListFolded());
			afterList.setVisible(columns.isListFolded());
			list.setSelected(columns.isListOpen());
			details.setVisible(columns.isPanelFolded());
			afterDetails.setVisible(columns.isPanelFolded());
			details.setSelected(columns.isPanelOpen());
		};
		columns.addChangeListener(e -> follow.run());
		follow.run();

		add(list);
		add(afterList);
		add(views);
		add(Box.createHorizontalGlue());
		add(details);
		add(afterDetails);
		add(more);
		add(Box.createHorizontalStrut(UIScale.scale(10)));
		add(clear);
	}

	private static JToggleButton toggle(String key, String hint, ResourceBundle words) {
		JToggleButton button = new JToggleButton(words.getString(key));
		button.setName(key.equals("modelList") ? "beliefsList" : "beliefsDetails");
		button.setToolTipText(words.getString(hint));
		return button;
	}

	/** @return a new menu <i>More</i>, whose entries are on or off as fits now */
	JPopupMenu menu(PNCompilationPane pane, NetworkBeliefs beliefs, ResourceBundle words) {
		JPopupMenu menu = new JPopupMenu();
		JCheckBoxMenuItem atOnce = new JCheckBoxMenuItem(words.getString("moreAtOnce"), beliefs.getUpdates().isAtOnce());
		atOnce.setName("moreAtOnce");
		atOnce.addActionListener(e -> beliefs.getUpdates().setAtOnce(atOnce.isSelected()));
		boolean changing = beliefs.getUpdates().isNetworkChanging();
		if (changing) {
			atOnce.setEnabled(false);
			atOnce.setToolTipText(words.getString("moreAtOnceNot"));
		}
		menu.add(atOnce);
		ModelHeader.item(menu, "moreUpdateNow", words, Shortcuts.menuKey(KeyEvent.VK_ENTER), () -> pane.getPropagate().doClick(0))
				.setEnabled(beliefs.getUpdates().isOutOfDate() && !changing); // then the line above the cards has the button, and no key
		menu.addSeparator();
		ModelHeader.item(menu, "morePutCardsBack", words, null, beliefs::putCardsBack).setEnabled(beliefs.getCanvas().hasMovedCards());
		ModelHeader.item(menu, "moreFilter", words, Shortcuts.menuKey(KeyEvent.VK_L), beliefs::showFilter);
		if (beliefs.hasTabs()) {
			if (openCopy == null) {
				openCopy = beliefs.newOpenCopy();
			}
			openCopy.refresh();
			menu.add(new JMenuItem(openCopy)).setName("moreOpenCopy");
		}
		menu.addSeparator();
		ModelHeader.item(menu, "moreHowCalculated", words, null, () -> pane.getLog().doClick(0));
		if (beliefs.canShowJunctionTree()) {
			ModelHeader.item(menu, "moreJunctionTree", words, null, beliefs::showJunctionTree);
		}
		menu.addSeparator();
		boolean canPrint = beliefs.canPrint();
		ModelHeader.item(menu, "filePrint", words, Shortcuts.menuKey(KeyEvent.VK_P), () -> beliefs.print(false)).setEnabled(canPrint);
		ModelHeader.item(menu, "filePicture", words, null, () -> beliefs.print(true)).setEnabled(canPrint);
		if (beliefs.hasOptions()) {
			menu.addSeparator();
			ModelHeader.item(menu, "moreOptions", words, null, beliefs::showOptions);
		}
		return menu;
	}
}
