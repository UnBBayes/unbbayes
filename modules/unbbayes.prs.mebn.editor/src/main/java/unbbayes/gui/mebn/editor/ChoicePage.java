package unbbayes.gui.mebn.editor;

import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

/**
 * A tab of the options that asks for one of several things (#2884): each has a name, a line that says what it does, and the
 * settings of the chosen one are below them.
 */
class ChoicePage<T> extends OptionStack {

	private static final long serialVersionUID = 1L;

	private final transient Words words;
	private final JLabel question;
	private final transient Map<OptionChoice<T>, JRadioButton> buttons = new LinkedHashMap<OptionChoice<T>, JRadioButton>();
	private final List<JTextArea> lines = new ArrayList<JTextArea>();
	private final JLabel settingsTitle = Look.plain("");
	/** Holds the panel of the chosen one, which can come from a plug-in. */
	private final OptionStack settings = new OptionStack();
	private transient OptionChoice<T> selected;
	private boolean picked;

	/** @param choices at least one, in their order */
	ChoicePage(Words words, String question, List<OptionChoice<T>> choices) {
		this.words = words;
		this.question = new JLabel(question);
		add(this.question, 0, 0);
		ButtonGroup group = new ButtonGroup();
		for (OptionChoice<T> choice : choices) {
			JRadioButton button = new JRadioButton();
			button.putClientProperty("html.disable", Boolean.TRUE);
			button.setText(choice.name);
			button.setName(choice.id);
			button.setOpaque(false);
			button.addActionListener(e -> {
				picked = true;
				select(choice);
			});
			group.add(button);
			buttons.put(choice, button);
			add(button, buttons.size() == 1 ? 10 : 8, 0);
			if (choice.line != null) {
				JTextArea line = Look.wrapped(choice.line);
				line.setName(choice.id + ".line");
				line.addMouseListener(new MouseAdapter() { // the line belongs to the button, as a label would
					@Override
					public void mouseClicked(MouseEvent e) {
						button.doClick(0);
					}
				});
				lines.add(line);
				add(line, 1, 23);
			}
		}
		settingsTitle.setName("settingsTitle");
		settings.setName("settings");
		add(settingsTitle, 18, 0);
		add(settings, 8, 0);
		applyTheme();
		select(choices.get(0));
	}

	/** Chooses one and shows its settings. */
	final void select(OptionChoice<T> choice) {
		buttons.get(choice).setSelected(true);
		if (choice != selected) {
			selected = choice;
			showSettings();
		}
	}

	/**
	 * Chooses the one that is in use: this very one, or else the one of the same type, as the classic dialog does. The type is
	 * told by its name, because a plug-in that was loaded again brings a new class (#3281).
	 */
	void selectInUse(T engine) {
		OptionChoice<T> same = null;
		for (OptionChoice<T> choice : buttons.keySet()) {
			if (choice.getEngine() == engine) {
				select(choice);
				return;
			}
			if (same == null && choice.getEngine() != null && choice.getEngine().getClass().getName().equals(engine.getClass().getName())) {
				same = choice;
			}
		}
		if (same != null) {
			select(same);
		}
	}

	/** @return whether the user chose one, also the one already chosen, since {@link #forgetPick()} */
	boolean isPicked() {
		return picked;
	}

	void forgetPick() {
		picked = false;
	}

	OptionChoice<T> getSelected() {
		return selected;
	}

	/** @return whether any of them has settings */
	boolean hasSettings() {
		return buttons.keySet().stream().anyMatch(OptionChoice::hasSettings);
	}

	private void showSettings() {
		settings.removeAll();
		JComponent panel = null;
		try {
			panel = selected.getPanel();
		} catch (RuntimeException | LinkageError e) {
			e.printStackTrace();
			panel = Look.wrapped(words.get("settingsFailed", selected.name));
			Look.theme(panel, Font.PLAIN, 0, false);
		}
		if (panel != null) {
			if (panel instanceof JScrollPane) {
				panel.setBorder(BorderFactory.createEmptyBorder()); // the page scrolls
			}
			panel.setVisible(true); // the classic dialog hides a panel that it takes away
			SwingUtilities.updateComponentTreeUI(panel); // the theme can have changed while it wasn't in a window
			settings.add(panel, 0, 0);
		}
		settingsTitle.setText(selected.settingsTitle);
		settingsTitle.setVisible(panel != null);
		settings.setVisible(panel != null);
		revalidate();
		repaint();
	}

	/**
	 * Uses what is written in the panel of the chosen one.
	 *
	 * @return whether it took its settings
	 */
	boolean commitSelected() {
		return commit(selected);
	}

	/** Uses what is written in the other panels too, as the classic dialog does. One that refuses keeps what it had. */
	void commitOthers() {
		for (OptionChoice<T> choice : buttons.keySet()) {
			if (choice != selected && !commit(choice)) {
				discard(choice);
			}
		}
	}

	private static boolean commit(OptionChoice<?> choice) {
		try {
			choice.commit();
			return true;
		} catch (RuntimeException | LinkageError e) {
			e.printStackTrace();
			return false;
		}
	}

	/** Gives the chosen one the focus. A screen reader then reads its name and this problem. */
	void focusSelected(String problem) {
		describe(problem);
		buttons.get(selected).requestFocusInWindow();
	}

	/** What a screen reader says after a name: its line, and for the chosen one the problem first, if there is one. */
	void describe(String problem) {
		buttons.forEach((choice, button) -> button.getAccessibleContext().setAccessibleDescription(
				problem == null || choice != selected ? choice.line : choice.line == null ? problem : problem + " " + choice.line));
	}

	/** Puts back every setting that was changed and not used. */
	void discard() {
		buttons.keySet().forEach(ChoicePage::discard);
	}

	private static void discard(OptionChoice<?> choice) {
		try {
			choice.discard();
		} catch (RuntimeException | LinkageError e) {
			e.printStackTrace(); // the others are put back all the same
		}
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (settings != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		Look.theme(question, Font.BOLD, 0, false);
		Look.theme(settingsTitle, Font.BOLD, 0, false);
		for (JRadioButton button : buttons.values()) {
			Look.theme(button, Font.BOLD, 0, false);
		}
		for (JTextArea line : lines) {
			Look.theme(line, Font.PLAIN, -0.5f, true);
		}
	}
}
