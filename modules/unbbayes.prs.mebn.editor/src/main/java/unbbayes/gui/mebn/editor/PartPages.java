package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.KeyboardFocusManager;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import unbbayes.gui.PartKeys;

/**
 * What the inspector shows about the model, an MFrag or a node (#2878): the first page, or in its place the one that edits its
 * arguments, its states or what it copies. It stays while the same element is selected.
 */
class PartPages extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Makes a page. */
	interface Maker<N> {

		PartPanel make(N node, Words words, NodeEdits edits, PartHost host, Runnable back);
	}

	private final Words words;
	private final transient NodeEdits edits;
	private final transient PartHost host;
	private final NodePanel first;
	private PartPanel page;
	/** The control on the first page that opened the page, for the way back. */
	private String openedFrom;

	/** @param plugin the panel that a plug-in has for the node, or null */
	PartPages(Object element, Words words, NodeEdits edits, PartHost host, JComponent plugin) {
		super(new BorderLayout());
		this.words = words;
		this.edits = edits;
		this.host = host;
		setOpaque(false);
		first = new NodePanel(element, words, edits, host, this, plugin);
		page = first;
		add(first, BorderLayout.CENTER);
	}

	Object getElement() {
		return first.getElement();
	}

	/** @return the page that is shown */
	PartPanel getPage() {
		return page;
	}

	/** @return the title of a page, or null for the first one, which has the element's kind */
	String getTitle() {
		return page == first ? null : words.get(page.getTitleKey());
	}

	<N> void open(Maker<N> maker, N node) {
		Component from = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		openedFrom = from == null ? null : from.getName();
		show(maker.make(node, words, edits, host, this::back));
		Component control = PartKeys.firstControl(page);
		if (control != null) {
			control.requestFocusInWindow();
		}
	}

	/** Goes to the first page. */
	void back() {
		if (page != first) {
			first.refresh();
			show(first);
			if (openedFrom != null) {
				first.focusOn(openedFrom, 0);
			}
		}
	}

	private void show(PartPanel next) {
		remove(page);
		page = next;
		add(page, BorderLayout.CENTER);
		host.nameInspector(getTitle());
		revalidate();
		repaint();
	}

	/** Opens the colours on the first page, with the focus on them. */
	void openAppearance() {
		back();
		first.getAppearance().setOpen(true);
		first.getAppearance().getFirst().requestFocusInWindow();
	}

	/** Reads the model again. The focus stays on the same control, also when its button was made again. */
	void refresh() {
		Component focus = page.focused();
		int at = focus == null ? 0 : page.placeOf(focus);
		page.refresh();
		revalidate();
		repaint();
		if (focus != null && !SwingUtilities.isDescendingFrom(focus, page)) {
			page.focusOn(focus.getName(), at);
		}
	}
}
