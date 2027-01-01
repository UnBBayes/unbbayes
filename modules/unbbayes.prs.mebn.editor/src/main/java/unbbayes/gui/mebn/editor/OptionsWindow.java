package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.gui.mebn.EditorChoice;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.controller.mebn.ModelController;
import unbbayes.draw.CanvasPalette;
import unbbayes.gui.TextTabs;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.EngineBusyException;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;

/**
 * The MEBN options (#2884): the knowledge base, the algorithm that answers questions, and a few switches. It replaces the
 * classic {@link unbbayes.gui.mebn.OptionsDialog} in the new editor and has every option of it. <b>OK</b> uses what is
 * chosen; <b>Cancel</b>, Esc and the window's close button put everything back.
 * <p>
 * Make it while the engine is held: it makes a knowledge base for each one it offers.
 */
class OptionsWindow extends JDialog {

	private static final long serialVersionUID = 1L;

	private static final int WIDTH = 540, HEIGHT = 540;

	private final transient Words words;
	private final transient MEBNController controller;
	private final TextTabs tabs;
	private final ChoicePage<KnowledgeBase> bases;
	private final ChoicePage<ISSBNGenerator> algorithms;
	private final JCheckBox softEvidence;
	private final JCheckBox aliases;
	/** Null if this editor isn't installed as a plug-in, and then nothing opens models in it. */
	private final JCheckBox classic;
	/** What the check boxes do. */
	private final List<JTextArea> lines = new ArrayList<JTextArea>();
	/** Why <b>OK</b> did nothing; hidden until then. */
	private final JTextArea problem = Look.wrapped("");

	/** @param controller has the options that are in use, and gets the new ones */
	OptionsWindow(Window owner, Words words, EditorPlugins plugins, MEBNController controller) {
		super(owner, words.get("optionsTitle"), Dialog.ModalityType.APPLICATION_MODAL);
		this.words = words;
		this.controller = controller;
		setName("mebnOptions");
		bases = new ChoicePage<KnowledgeBase>(words, words.get("baseQuestion"), OptionChoice.knowledgeBases(words, plugins, controller));
		algorithms = new ChoicePage<ISSBNGenerator>(words, words.get("algorithmQuestion"), OptionChoice.algorithms(words, plugins));
		OptionStack others = new OptionStack();
		softEvidence = addSwitch(others, "optionSoftEvidence", 0);
		aliases = addSwitch(others, "optionAliases", 12);
		classic = EditorChoice.installed() == null ? null : addSwitch(others, "optionClassicEditor", 12);

		tabs = new TextTabs(words.get("optionsTitle"));
		tabs.setName("optionTabs");
		addTab("tabKnowledgeBase", bases);
		addTab("tabAlgorithm", algorithms);
		addTab("tabMiscellaneous", others);

		JPanel content = new Themed();
		content.add(tabs, BorderLayout.CENTER);
		content.add(buttons(), BorderLayout.SOUTH);
		setContentPane(content);
		setSize(UIScale.scale(new Dimension(WIDTH, HEIGHT)));
		setMinimumSize(UIScale.scale(new Dimension(460, 300)));
		setLocationRelativeTo(owner);

		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				cancel();
			}
		});
		getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
		getRootPane().getActionMap().put("cancel", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				cancel();
			}
		});
		showInUse();
	}

	private void addTab(String key, OptionStack page) {
		page.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(16), UIScale.scale(18), UIScale.scale(10), UIScale.scale(18)));
		JScrollPane scroll = new JScrollPane(page, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		tabs.addTab(words.get(key), scroll);
		tabs.setNameAt(tabs.getTabCount() - 1, key);
	}

	/** Adds a check box with a line below it, from the keys <code>key</code> and <code>key + "Line"</code>. */
	private JCheckBox addSwitch(OptionStack page, String key, int above) {
		JCheckBox box = new JCheckBox(words.get(key));
		box.setName(key);
		box.setOpaque(false);
		JTextArea line = Look.wrapped(words.get(key + "Line"));
		box.getAccessibleContext().setAccessibleDescription(line.getText());
		page.add(box, above, 0);
		page.add(line, 1, 23);
		lines.add(line);
		return box;
	}

	private JComponent buttons() {
		JButton ok = Look.button("ok", words.get("ok"), null);
		ok.addActionListener(e -> ok());
		Look.primary(ok);
		getRootPane().setDefaultButton(ok);
		JButton cancel = Look.button("cancel", words.get("cancel"), null);
		cancel.addActionListener(e -> cancel());
		JPanel row = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIScale.scale(8), 0));
		row.setOpaque(false);
		row.add(cancel);
		row.add(ok);
		problem.setName("problem");
		problem.setVisible(false);
		JPanel both = new JPanel(new BorderLayout(0, UIScale.scale(8)));
		both.setName("buttons");
		both.setOpaque(false);
		both.add(problem, BorderLayout.NORTH);
		both.add(row, BorderLayout.CENTER);
		return both;
	}

	/** Shows the options that are in use. Call it each time before the window is shown. */
	/** Shows the knowledge base's page, with the keyboard in this field of its settings (#5024). */
	void goTo(String field) {
		tabs.setSelectedIndex(0);
		javax.swing.SwingUtilities.invokeLater(() -> { // once the window is on the screen
			Component found = named(this, field);
			if (found != null) {
				found.requestFocusInWindow();
			}
		});
	}

	private static Component named(java.awt.Container container, String name) {
		for (Component part : container.getComponents()) {
			if (name.equals(part.getName())) {
				return part;
			}
			Component inside = part instanceof java.awt.Container ? named((java.awt.Container) part, name) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	final void showInUse() {
		KnowledgeBase base = controller.getModelController().getKnowledgeBaseInUse();
		if (base != null) { // null: none was needed yet
			bases.selectInUse(base);
		}
		bases.forgetPick();
		algorithms.selectInUse(controller.getSSBNGenerator());
		softEvidence.setSelected(controller.isToIncludeSoftEvidences());
		aliases.setSelected(controller.isPolymorphismEnabled());
		if (classic != null) {
			classic.setSelected(EditorChoice.isClassic());
		}
		say(null);
	}

	/** Uses what is chosen and closes the window, or says why it can't and stays open. */
	private void ok() {
		try {
			if (!useChoices()) {
				return;
			}
		} catch (EngineBusyException e) {
			tabs.setSelectedIndex(0);
			say(e.getMessage()); // it says what is using the engine
			bases.focusSelected(e.getMessage());
			return;
		}
		controller.setSSBNGenerator(algorithms.getSelected().getEngine());
		controller.setToIncludeSoftEvidences(softEvidence.isSelected());
		controller.setPolymorphismEnabled(aliases.isSelected());
		if (classic != null) {
			EditorChoice.setClassic(classic.isSelected());
		}
		setVisible(false);
	}

	/**
	 * Uses the knowledge base and the settings. What can be refused comes first, and the settings of the ones that aren't
	 * chosen last, so after a refusal <b>Cancel</b> can still put them back. The default algorithm refuses nothing, so its
	 * settings are never used in vain. A plug-in can't take back settings that it has accepted: a knowledge base with
	 * settings keeps them if the algorithm then refuses its own.
	 * <p>
	 * The engine is held for the whole change: when it is busy, nothing changes (#2959). It isn't needed when the same
	 * knowledge base stays and none has settings, so the algorithm can be changed while another model is answering.
	 *
	 * @return false if something was refused; the window then says what
	 */
	private boolean useChoices() {
		ModelController model = controller.getModelController();
		KnowledgeBase now = model.getKnowledgeBaseInUse();
		// the one in use stays unless the user chose: a model can be opened with one that is none of these very objects (#4794)
		KnowledgeBase chosen = now == null || bases.isPicked() ? bases.getSelected().getEngine() : now;
		boolean same = !bases.hasSettings() && chosen == now;
		try (EngineLock.Hold hold = same ? null : model.holdForKnowledgeBase()) {
			if (!bases.commitSelected()) {
				return refused(0, bases, "settingsRefused");
			}
			if (!same) {
				try {
					controller.setKnowledgeBase(chosen);
				} catch (RuntimeException | LinkageError e) {
					e.printStackTrace();
					model.setKnowledgeBase(now); // the new one couldn't be filled
					return refused(0, bases, "baseFailed");
				}
			}
			if (!algorithms.commitSelected()) {
				model.setKnowledgeBase(now);
				return refused(1, algorithms, "settingsRefused");
			}
			bases.commitOthers();
			algorithms.commitOthers();
			return true;
		}
	}

	/** Says what was refused, on its tab. The chosen one gets the focus, so a screen reader reads the reason too. */
	private boolean refused(int tab, ChoicePage<?> page, String key) {
		String text = words.get(key, page.getSelected().name);
		tabs.setSelectedIndex(tab);
		say(text);
		page.focusSelected(text);
		return false;
	}

	/** Shows a text above the buttons; null for none. */
	private void say(String text) {
		bases.describe(null);
		algorithms.describe(null);
		problem.setText(text);
		problem.setVisible(text != null);
		if (text != null) {
			problem.setSize(getContentPane().getWidth() - UIScale.scale(36), 1); // it wraps at the window's width
			problem.getAccessibleContext().setAccessibleDescription(text);
		}
		getContentPane().revalidate();
		getContentPane().repaint();
	}

	private void cancel() {
		bases.discard();
		algorithms.discard();
		setVisible(false); // showInUse() puts the rest back
	}

	TextTabs getTabs() {
		return tabs;
	}

	/**
	 * Gives the classic editor the options that are in use here, before it takes the model over.
	 *
	 * @param used    this editor's options
	 * @param shown   the classic views' controller, which has the switches that only they use; null if there are none
	 * @param classic the classic window's controller
	 */
	static void handOver(ModelController used, MEBNController shown, MEBNController classic) {
		classic.setSSBNGenerator(used.getSSBNGenerator());
		classic.getModelController().setKnowledgeBase(used.getKnowledgeBaseInUse()); // filled when it is needed, as always
		classic.setPolymorphismEnabled(used.isPolymorphismEnabled());
		if (shown != null) {
			classic.setToIncludeSoftEvidences(shown.isToIncludeSoftEvidences());
		}
	}

	/** The window's content, in the colours of the theme. */
	private class Themed extends JPanel {

		private static final long serialVersionUID = 1L;

		Themed() {
			super(new BorderLayout());
			applyTheme();
		}

		@Override
		protected void addImpl(Component part, Object place, int index) {
			super.addImpl(part, place, index);
			applyTheme();
		}

		@Override
		public void updateUI() {
			super.updateUI();
			applyTheme();
		}

		private void applyTheme() {
			for (JTextArea line : lines) {
				Look.theme(line, Font.PLAIN, -0.5f, true);
			}
			for (Component part : getComponents()) {
				if ("buttons".equals(part.getName())) {
					((JComponent) part).setBorder(BorderFactory.createCompoundBorder(
							BorderFactory.createMatteBorder(UIScale.scale(1), 0, 0, 0, CanvasPalette.current().divider()),
							BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(18), UIScale.scale(14), UIScale.scale(18))));
					Look.theme(problem, Font.PLAIN, 0, false);
				}
			}
		}
	}
}
