package unbbayes.gui.mebn.editor;

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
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
		removeAll();
		String heading = null;
		int number = 0;
		for (ModelNote note : new ArrayList<ModelNote>(notes.get())) {
			if (!note.getHeading().equals(heading)) {
				heading = note.getHeading();
				line(new PartPanel.Text(heading, Font.BOLD, 0, false));
			}
			line(Look.wrapped(note.getSentence()));
			Node node = note.getNode();
			if (node != null) {
				JButton link = Pause.stays(Look.link("noteNode" + number, Part.label(node, words)));
				link.addActionListener(e -> show.accept(node));
				line(link);
			}
			if (note.getButton() != null) {
				JButton button = Look.button("noteButton" + number, note.getButton(), null);
				button.getAccessibleContext().setAccessibleDescription(note.getSentence());
				button.addActionListener(e -> run.accept(note.getAction()));
				line(button);
			}
			number++;
		}
		setVisible(number > 0);
		revalidate();
	}

	private void line(JComponent part) {
		part.setAlignmentX(LEFT_ALIGNMENT);
		add(part);
		add(Box.createVerticalStrut(4));
	}
}
