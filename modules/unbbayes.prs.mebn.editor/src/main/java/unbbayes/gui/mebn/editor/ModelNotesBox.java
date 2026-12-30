package unbbayes.gui.mebn.editor;

import unbbayes.draw.CanvasPalette;
import com.formdev.flatlaf.ui.FlatLineBorder;
import java.awt.Insets;
import java.awt.Container;
import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JTextArea;
import javax.swing.JPanel;

import unbbayes.gui.mebn.plugin.ModelNote;
import unbbayes.prs.Node;

/** The plug-ins' notes on the model's page (#4794). A heading is written once above the notes that share it. */
class ModelNotesBox extends JPanel {

	private static final long serialVersionUID = 1L;

	private final transient Supplier<List<ModelNote>> notes;
	private final transient Consumer<Node> show;
	private final transient Consumer<Runnable> run;
	private final Words words;

	/**
	 * @param show goes to a node
	 * @param run  runs a plug-in's action, and tells if it fails
	 */
	ModelNotesBox(Supplier<List<ModelNote>> notes, Words words, Consumer<Node> show, Consumer<Runnable> run) {
		this.notes = notes;
		this.words = words;
		this.show = show;
		this.run = run;
		setName("modelNotes");
		setOpaque(false);
		setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));
		refresh();
	}

	/** Asks the plug-ins again. */
	final void refresh() {
		Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		String kept = focused != null && isAncestorOf(focused) ? focused.getName() : null; // the parts are built again
		removeAll();
		String heading = null;
		int number = 0;
		for (ModelNote note : new ArrayList<ModelNote>(notes.get())) {
			if (!note.getHeading().equals(heading)) {
				heading = note.getHeading();
				line(this, new PartPanel.Text(heading, Font.BOLD, 0, false));
			}
			Box inside = note.isWarning() ? new WarningBox() : null;
			Container place = inside == null ? this : inside;
			Node node = note.getNode();
			if (!note.getSentence().isEmpty()) {
				JTextArea sentence = Look.wrapped(note.getSentence());
				if (node == null && note.getButton() == null) { // the keyboard, and so a screen reader, gets to it
					sentence.setName("noteText" + number);
					sentence.setFocusable(true);
					sentence.getAccessibleContext().setAccessibleName(note.getHeading() + ". " + note.getSentence());
				}
				line(place, sentence);
			}
			if (node != null) {
				JButton link = Pause.stays(Look.link("noteNode" + number, Part.label(node, words)));
				link.addActionListener(e -> show.accept(node));
				line(place, link);
			}
			if (note.getButton() != null) {
				boolean alone = note.getSentence().isEmpty();
				JButton button = alone ? Pause.stays(Look.link("noteButton" + number, note.getButton()))
						: Look.button("noteButton" + number, note.getButton(), null);
				button.getAccessibleContext().setAccessibleDescription(alone ? note.getHeading() : note.getSentence());
				button.addActionListener(e -> run.accept(note.getAction()));
				line(place, button);
			}
			if (inside != null) {
				line(this, inside);
				add(Box.createVerticalStrut(8)); // 12 with the 4 of the line, so that two warnings don't read as one
			}
			number++;
		}
		setVisible(number > 0);
		revalidate();
		if (kept != null) {
			focus(this, kept);
		}
	}

	private static void focus(Container place, String name) {
		for (Component part : place.getComponents()) {
			if (name.equals(part.getName())) {
				part.requestFocusInWindow();
			} else if (part instanceof Container) {
				focus((Container) part, name);
			}
		}
	}

	private void line(Container place, JComponent part) {
		part.setAlignmentX(LEFT_ALIGNMENT);
		place.add(part);
		place.add(Box.createVerticalStrut(4));
	}

	/** A warning's own box, in the colors of the editor's notes. */
	private static final class WarningBox extends Box {

		private static final long serialVersionUID = 1L;

		private WarningBox() {
			super(BoxLayout.Y_AXIS);
			setName("noteWarning");
			setOpaque(true);
			applyTheme();
		}

		@Override
		public void updateUI() {
			super.updateUI();
			applyTheme();
		}

		private void applyTheme() {
			CanvasPalette palette = CanvasPalette.current();
			setBackground(palette.warningFill());
			setBorder(new FlatLineBorder(new Insets(8, 10, 4, 10), palette.warning(), 1, 8));
		}
	}
}
