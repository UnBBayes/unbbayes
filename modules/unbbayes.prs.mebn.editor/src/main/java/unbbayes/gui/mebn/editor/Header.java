package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.JToolTip;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.ViewSwitch;

/**
 * The editor's top row: which view shows, at the left, and what works on the whole model, at the right. What later pieces
 * of the editor bring is off, and its tooltip says so. In a narrow window <b>List</b> and <b>Details</b> stand around the
 * views and open what no longer fits beside the canvas.
 */
class Header extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The space at each side of a button's words, in pixels at 100%: the theme's, and less when the row is too short. */
	private static final int BESIDE_WORDS = 14, BESIDE_WORDS_TIGHT = 6;

	private final Words words;
	private boolean tight;
	/** Opens and closes the side bar; it shows only while the window is too narrow for the side bar. */
	final JToggleButton list;
	final ViewSwitch views;
	/** Opens and closes the inspector; it shows only while the window is too narrow for the inspector. */
	final JToggleButton details;
	private final Component afterList = new Gap();
	private final Component beforeDetails = new Gap();
	private final Component beforeKnowledgeBase = new Gap();
	final JButton knowledgeBase;
	final JButton more;
	final JButton ask;

	Header(Words words) {
		setLayout(new BoxLayout(this, BoxLayout.X_AXIS)); // it centres them in the row's height
		this.words = words;
		setName("editorHeader");
		views = new ViewSwitch(words.get("view"), words.get("viewModel"), words.get("viewMap"), words.get("viewBeliefs"));
		views.setNameAt(0, "viewModel");
		views.setNameAt(1, "viewMap");
		views.setNameAt(2, "viewBeliefs");
		views.setEnabledAt(2, false, words.get("beliefsLater"));
		knowledgeBase = new PlainButton();
		knowledgeBase.setName("knowledgeBase");
		more = Look.button("more", words.get("more"), null);
		more.setToolTipText(words.get("moreHint"));
		Look.opensMenu(more);
		ask = Look.button("ask", words.get("ask"), words.get("askLater"));
		Look.primary(ask);
		list = opens("list");
		details = opens("details");
		add(list);
		add(afterList);
		add(views);
		add(beforeDetails);
		add(details);
		showList(false, false);
		showDetails(false, false);
		setObservations(0);
		add(Box.createHorizontalGlue());
		for (JButton button : new JButton[] {knowledgeBase, more, ask}) {
			add(button == knowledgeBase ? beforeKnowledgeBase : new Gap());
			add(button);
		}
		applyTheme();
	}

	private JToggleButton opens(String key) {
		JToggleButton button = new JToggleButton(words.get(key));
		button.setName(key);
		button.setToolTipText(words.get(key + "Hint"));
		return button;
	}

	/** @param shown whether the side bar needs the button; @param open whether the side bar is over the canvas now */
	void showList(boolean shown, boolean open) {
		list.setVisible(shown);
		afterList.setVisible(shown);
		list.setSelected(open);
	}

	/** @param shown whether the inspector needs the button; @param open whether the inspector is over the canvas now */
	void showDetails(boolean shown, boolean open) {
		details.setVisible(shown);
		beforeDetails.setVisible(shown);
		details.setSelected(open);
	}

	/**
	 * Puts a plug-in's words on the <i>Knowledge base</i> button and turns it on. {@link #setObservations} puts the editor's own back.
	 */
	void setKnowledgeBase(String title) {
		knowledgeBase.setText(title);
		knowledgeBase.getAccessibleContext().setAccessibleName(title);
		knowledgeBase.setToolTipText(null);
		Look.opensMenu(knowledgeBase);
		knowledgeBase.setEnabled(true);
	}

	/** Says how many observations the model has. */
	void setObservations(int observations) {
		knowledgeBase.setEnabled(false); // until its menu is there (#2879)
		knowledgeBase.setIcon(null);
		knowledgeBase.setToolTipText(words.get("knowledgeBaseLater"));
		knowledgeBase.setText(observations == 0 ? words.get("knowledgeBaseEmpty")
				: words.count("knowledgeBase", observations));
		knowledgeBase.getAccessibleContext().setAccessibleName(observations == 0 ? words.get("knowledgeBaseLongEmpty")
				: words.count("knowledgeBaseLong", observations));
	}

	/**
	 * When the row is too long, the buttons get less space beside their words. When that isn't enough for all of the knowledge
	 * base's words, its button goes, and <i>More</i> has it as its first item (see {@link #isKnowledgeBaseInMore()}).
	 */
	@Override
	public void doLayout() {
		int loose = needed();
		if (tight) {
			for (AbstractButton button : narrowed()) {
				loose += button.isVisible() ? UIScale.scale(2 * (BESIDE_WORDS - BESIDE_WORDS_TIGHT)) : 0;
			}
		}
		boolean now = loose > getWidth();
		if (now != tight) {
			tight = now;
			int beside = tight ? BESIDE_WORDS_TIGHT : BESIDE_WORDS;
			for (AbstractButton button : narrowed()) {
				button.setMargin(new Insets(2, beside, 2, beside)); // the theme scales it
			}
		}
		boolean fits = needed() <= getWidth();
		knowledgeBase.setVisible(fits);
		beforeKnowledgeBase.setVisible(fits);
		((BoxLayout) getLayout()).invalidateLayout(this); // it may have read the widths already
		super.doLayout();
	}

	/** @return the width of the row with the knowledge base's button in it, also while that one isn't shown */
	private int needed() {
		int width = getInsets().left + getInsets().right;
		for (Component part : getComponents()) {
			if (part.isVisible() || part == knowledgeBase || part == beforeKnowledgeBase) {
				width += part.getPreferredSize().width;
			}
		}
		return width;
	}

	/** @return whether there is no room for the knowledge base's button, so that its words belong in <i>More</i> */
	boolean isKnowledgeBaseInMore() {
		return !knowledgeBase.isVisible();
	}

	/** The knowledge base's button isn't one of them: it goes instead. */
	private AbstractButton[] narrowed() {
		return new AbstractButton[] {list, details, more, ask};
	}

	/** The space between two buttons, from outline to outline 12 px, and 6 px while <b>List</b> says that the row is short. */
	private class Gap extends JComponent {

		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(UIScale.scale(list.isVisible() ? 2 : 8), 0); // the outlines are 2 px inside the buttons
		}

		@Override
		public Dimension getMinimumSize() {
			return getPreferredSize();
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}
	}

	/** A button that shows its words as they are, because a plug-in may write a file's name in them. */
	private static class PlainButton extends JButton {

		private static final long serialVersionUID = 1L;

		PlainButton() {
			putClientProperty("html.disable", Boolean.TRUE);
		}

		@Override
		public JToolTip createToolTip() {
			JToolTip tip = super.createToolTip();
			tip.putClientProperty("html.disable", Boolean.TRUE);
			return tip;
		}
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (ask != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.nodeFill());
		setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 0, UIScale.scale(1), 0, palette.divider()),
				BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(12), UIScale.scale(8),
						UIScale.scale(12))));
	}
}
