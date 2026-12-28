package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.JToolTip;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.ViewSwitch;
import unbbayes.gui.util.Shortcuts;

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
	/** When the row is too short, its words are cut, and not the main button after them. */
	final CutButton knowledgeBase;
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
		knowledgeBase = new CutButton();
		knowledgeBase.setName("knowledgeBase");
		more = Look.button("more", words.get("more"), null);
		more.setToolTipText(words.get("moreHint"));
		Look.opensMenu(more);
		ask = Look.button("ask", words.get("ask"), null);
		ask.setToolTipText(words.get("askHint", keyText()));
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
			add(new Gap());
			add(button);
		}
		applyTheme();
	}

	/** @return the key that opens the panel, as the menus write it */
	private static String keyText() {
		int mask = Shortcuts.menuMask();
		return mask == InputEvent.META_DOWN_MASK ? "\u2318\u21a9" : InputEvent.getModifiersExText(mask) + "+Enter";
	}

	/** @param why the tooltip of <b>Ask\u2026</b> while no question can be asked; null when one can */
	void setPaused(String why) {
		ask.setEnabled(why == null);
		ask.setToolTipText(why == null ? words.get("askHint", keyText()) : why);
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

	/** Puts a plug-in's words on the <i>Knowledge base</i> button. {@link #setObservations} puts the editor's own back. */
	void setKnowledgeBase(String title) {
		knowledgeBase.setWords(title, title.length());
		knowledgeBase.getAccessibleContext().setAccessibleName(title);
	}

	/** Says how many observations the model has. */
	void setObservations(int observations) {
		String shown = observations == 0 ? words.get("knowledgeBaseEmpty") : words.count("knowledgeBase", observations);
		String number = String.valueOf(observations);
		int at = shown.indexOf(number);
		knowledgeBase.setWords(shown, at < 0 ? shown.length() : at + number.length());
		knowledgeBase.getAccessibleContext().setAccessibleName(observations == 0 ? words.get("knowledgeBaseLongEmpty")
				: words.count("knowledgeBaseLong", observations));
	}

	/**
	 * When the row is still too long with the knowledge base's words cut, the buttons get less space beside their words. That
	 * happens with wide fonts, such as those of Linux, in a window of 640 px.
	 */
	@Override
	public void doLayout() {
		int needed = getMinimumSize().width;
		if (tight) {
			for (AbstractButton button : narrowed()) {
				needed += button.isVisible() ? UIScale.scale(2 * (BESIDE_WORDS - BESIDE_WORDS_TIGHT)) : 0;
			}
		}
		boolean now = needed > getWidth();
		if (now != tight) {
			tight = now;
			int beside = tight ? BESIDE_WORDS_TIGHT : BESIDE_WORDS;
			Insets usual = UIManager.getInsets("Button.margin"); // so that they stay as high as the others
			usual = usual == null ? new Insets(2, BESIDE_WORDS, 2, BESIDE_WORDS) : usual;
			for (AbstractButton button : narrowed()) {
				button.setMargin(new Insets(usual.top, beside, usual.bottom, beside)); // the theme scales it
			}
			((BoxLayout) getLayout()).invalidateLayout(this); // it has read the widths already
		}
		super.doLayout();
		if (knowledgeBase.isSmall()) { // the row gives it all the room that is left, which is too little for its words and too much for a sign
			int spare = Math.max(0, knowledgeBase.getWidth() - knowledgeBase.getMinimumSize().width);
			knowledgeBase.setBounds(knowledgeBase.getX() + spare, knowledgeBase.getY(), knowledgeBase.getWidth() - spare,
					knowledgeBase.getHeight());
		}
	}

	/** The knowledge base's button isn't one of them: it is cut before. */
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

	/**
	 * A menu button whose words may be cut at the end, and then its tooltip has all of them. When not even what matters in them
	 * fits, such as the number of observations, it shows a cylinder in their place. It shows words as they are, because a
	 * plug-in may write a file's name in it.
	 */
	static class CutButton extends JButton {

		private static final long serialVersionUID = 1L;

		private final transient Icon arrow;
		private final transient Icon sign = Look.databaseMenu();
		private String words = "";
		/** The beginning of the words that must show. */
		private String needed = "";
		private boolean small;
		private int beside;
		private int tall;

		CutButton() {
			putClientProperty("html.disable", Boolean.TRUE);
			setToolTipText(""); // registers it for tooltips; the text is decided when one is asked for
			Look.opensMenu(this);
			arrow = getIcon();
		}

		/** @param matters how many of the letters, from the first, must show */
		void setWords(String words, int matters) {
			this.words = words;
			needed = matters < words.length() ? words.substring(0, matters) + "\u2026" : words;
			setText(small ? "" : words);
			fit();
		}

		/** @return whether it shows a cylinder and no words */
		boolean isSmall() {
			return small;
		}

		private int withArrow(String text) {
			return getFontMetrics(getFont()).stringWidth(text) + getIconTextGap() + arrow.getIconWidth();
		}

		/** @return the space beside the words; the theme leaves less beside a sign alone, so it is read while the words show */
		private int besideWords() {
			if (!small) {
				beside = getInsets().left + getInsets().right;
				tall = super.getPreferredSize().height;
			}
			return beside;
		}

		private void showSign(boolean asSign) {
			small = asSign;
			setText(small ? "" : words);
			setIcon(small ? sign : arrow);
		}

		/** Chooses between the words and the cylinder, for the width it has. */
		private void fit() {
			boolean now = getWidth() > 0 && getWidth() < besideWords() + withArrow(needed);
			if (now != small) {
				showSign(now);
			}
		}

		@Override
		public void updateUI() {
			super.updateUI();
			if (arrow != null) { // null while JButton's constructor calls this
				showSign(false);
				fit();
			}
		}

		@Override
		public void setBounds(int x, int y, int width, int height) {
			super.setBounds(x, y, width, height);
			fit();
		}

		/** The width of all the words, also while they don't show: it takes them back as soon as there is room. */
		@Override
		public Dimension getPreferredSize() {
			Dimension size = super.getPreferredSize();
			if (small) {
				size.setSize(besideWords() + withArrow(words), tall);
			}
			return size;
		}

		@Override
		public Dimension getMinimumSize() {
			// what the theme leaves beside a sign alone
			return new Dimension(UIScale.scale(12) + sign.getIconWidth(), getPreferredSize().height);
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}

		@Override
		public String getToolTipText(MouseEvent event) {
			return small || getWidth() < getPreferredSize().width ? words : null;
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
