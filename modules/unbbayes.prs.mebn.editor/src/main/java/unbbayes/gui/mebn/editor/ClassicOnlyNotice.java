package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * A line under the header that says that a plug-in works only in the classic editor. The user is told once for each plug-in: after
 * <i>Dismiss</i> it doesn't come back, also not in the next window or after a restart.
 */
class ClassicOnlyNotice extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Remembers which plug-ins the user has dismissed. Tests use another one, so that they leave the user's alone. */
	static Preferences dismissed = Preferences.userNodeForPackage(ClassicOnlyNotice.class).node("classicOnlyDismissed");

	private final JTextArea text;
	/** Null when nothing can open the classic editor. */
	final JButton open;
	final JButton dismiss;

	/**
	 * @param names       what the user knows the plug-in by: its name, or those of what it adds
	 * @param openClassic opens the model in the classic editor; null if nothing can
	 * @param gone        takes this line out of the editor
	 */
	ClassicOnlyNotice(Words words, String id, List<String> names, Runnable openClassic, Runnable gone) {
		super(new BorderLayout());
		setName("classicOnly");
		text = Look.wrapped(words.get(names.size() == 1 ? "classicOnlyOne" : "classicOnlyMany", String.join(", ", names)));
		open = Look.button("openClassic", words.get("openClassic"), null);
		dismiss = Look.button("dismiss", words.get("dismiss"), null);
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIScale.scale(8), 0));
		buttons.setOpaque(false);
		if (openClassic != null) {
			open.addActionListener(e -> openClassic.run());
			buttons.add(open);
		}
		dismiss.addActionListener(e -> {
			dismissed.putBoolean(key(id), true);
			gone.run();
		});
		buttons.add(dismiss);
		// two lines can stand under each other: a screen reader says which plug-in a button is about
		open.getAccessibleContext().setAccessibleDescription(text.getText());
		dismiss.getAccessibleContext().setAccessibleDescription(text.getText());
		add(text, BorderLayout.CENTER);
		add(buttons, BorderLayout.EAST);
		applyTheme();
	}

	/** @return whether the user has dismissed the line about this plug-in */
	static boolean isDismissed(String id) {
		return dismissed.getBoolean(key(id), false);
	}

	/** Forgets what was dismissed; for the tests. */
	static void forget() throws BackingStoreException {
		dismissed.clear();
	}

	/** A key can't be longer than this; the end of an id is what tells two plug-ins apart. */
	private static String key(String id) {
		return id.substring(Math.max(0, id.length() - Preferences.MAX_KEY_LENGTH));
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (text != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.canvas());
		setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 0, UIScale.scale(1), 0, palette.divider()),
				BorderFactory.createEmptyBorder(UIScale.scale(6), UIScale.scale(12), UIScale.scale(6),
						UIScale.scale(4))));
		// the text is in the middle of the buttons' height, as long as it is one line
		text.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(5), 0, 0, UIScale.scale(12)));
		Look.theme(text, Font.PLAIN, 0, false);
	}
}
