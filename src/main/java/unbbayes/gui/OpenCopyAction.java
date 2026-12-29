package unbbayes.gui;

import java.awt.event.ActionEvent;
import java.text.MessageFormat;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.Action;

/**
 * <i>Open a copy</i>, for the menu <i>More</i> of Core 5.0 (#2991). Call {@link #refresh()} each time the menu opens: it turns the
 * action off, with the reason as its tooltip, if the network has parts that can't be copied. While the network calculates it is off too.
 */
final class OpenCopyAction extends AbstractAction {

	private static final long serialVersionUID = 1L;

	/** The tooltip names this many parts, so that it fits on the screen. */
	private static final int NAMED = 5;

	private final transient ResourceBundle words = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private final NetworkWindow window;

	OpenCopyAction(NetworkWindow window) {
		this.window = window;
		putValue(NAME, words.getString("openCopy"));
		refresh();
	}

	void refresh() {
		if (window.isCompiling()) {
			allow(false, null);
			return;
		}
		say(NetworkCopy.getLostParts(window));
	}

	private void say(List<String> lost) {
		String names = String.join(", ", lost.subList(0, Math.min(NAMED, lost.size()))) + (lost.size() > NAMED ? ", …" : "");
		allow(lost.isEmpty(), lost.isEmpty() ? null : MessageFormat.format(words.getString("openCopyNotPossible"), names));
	}

	private void allow(boolean enabled, String reason) {
		setEnabled(enabled);
		putValue(Action.SHORT_DESCRIPTION, reason);
	}

	@Override
	public void actionPerformed(ActionEvent e) {
		if (window.isCompiling() || window.getUnbbayesFrame() == null) {
			return;
		}
		try {
			window.getUnbbayesFrame().openCopy(window);
		} catch (NetworkCopy.PartsLostException lost) { // not known before, because only Core's nodes were there
			say(lost.getParts());
			window.setStatus((String) getValue(Action.SHORT_DESCRIPTION));
		}
	}
}
