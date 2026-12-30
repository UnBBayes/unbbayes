package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.FileExtensionIODelegator.MoreThanOneCompatibleIOException;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Graph;

/**
 * The question <i>Open as…</i>: more than one reader takes a file's extension and the content doesn't settle it (issue #2223).
 * If the chosen reader can't read the file, the question comes again with the others and says what failed.
 *
 * @since 5.0.0
 */
public final class OpenAs {

	/** What was read, and by which reader. */
	public static final class Read {
		public final BaseIO io;
		public final Graph graph;

		private Read(BaseIO io, Graph graph) {
			this.io = io;
			this.graph = graph;
		}
	}

	/** Asks which reader to use; a test answers without a window. */
	interface Question {
		/** @return one of the readers, or null if the user cancelled */
		BaseIO ask(String text, List<BaseIO> readers);
	}

	private OpenAs() {
	}

	/**
	 * @param parent the component the dialog is shown over
	 * @param file the file to read
	 * @param several the readers to choose from, and the one that failed if the content had picked it
	 * @return null if the user cancelled
	 * @throws IOException if the last reader that was left could not read the file
	 */
	public static Read read(Component parent, File file, MoreThanOneCompatibleIOException several) throws IOException {
		return read(file, several, (text, readers) -> ask(parent, text, readers));
	}

	static Read read(File file, MoreThanOneCompatibleIOException several, Question question) throws IOException {
		List<BaseIO> readers = new ArrayList<BaseIO>(several.getIOs());
		BaseIO failed = several.getFailedIO();
		Throwable reason = several.getCause();
		while (true) {
			String text = failed == null ? text("openAsMessage", file.getName())
					: text("openAsFailed", displayName(failed), file.getName(), reasonOf(reason));
			BaseIO chosen = question.ask(text, readers);
			if (chosen == null) {
				return null;
			}
			try {
				return new Read(chosen, chosen.load(file));
			} catch (IOException | RuntimeException | LinkageError e) {
				if (readers.size() == 1) {
					throw e; // nothing else to offer: the usual error message says it
				}
				readers.remove(chosen);
				failed = chosen;
				reason = e;
			}
		}
	}

	/** @return the reason without a trailing period, because the sentence around it has one */
	private static String reasonOf(Throwable reason) {
		String message = reason.getMessage() == null ? reason.getClass().getSimpleName() : reason.getMessage().trim();
		return message.endsWith(".") ? message.substring(0, message.length() - 1) : message;
	}

	/** @return a plain name for the core's readers; a plug-in's reader says its own with {@link BaseIO#getName()} */
	public static String displayName(BaseIO io) {
		if (io.getClass() == NetIO.class) {
			return text("openAsNet");
		}
		if (io.getClass() == DneIO.class) {
			return text("openAsDne");
		}
		if (io.getClass() == XMLBIFIO.class) {
			return text("openAsXmlBif");
		}
		return io.getName();
	}

	/** @return the text of the key in the current language */
	public static String text(String key, Object... values) {
		ResourceBundle words = unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
		return values.length == 0 ? words.getString(key) : MessageFormat.format(words.getString(key), values);
	}

	/** The text and one radio button for each reader; the first, which is the core's if it takes the file, is selected. */
	static JPanel panel(String text, List<BaseIO> readers, List<JRadioButton> buttons) {
		JTextArea words = new JTextArea(text, 0, 40); // not a label: a file name is never read as HTML
		words.setLineWrap(true);
		words.setWrapStyleWord(true);
		words.setEditable(false);
		words.setFocusable(false);
		words.setOpaque(false);
		words.setBorder(null);
		words.setFont(UIManager.getFont("Label.font"));
		words.setSize(words.getPreferredSize().width, Short.MAX_VALUE); // else the dialog is sized for one line
		JPanel choices = new JPanel();
		choices.setLayout(new BoxLayout(choices, BoxLayout.Y_AXIS));
		choices.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
		ButtonGroup group = new ButtonGroup();
		for (BaseIO reader : readers) {
			JRadioButton button = new JRadioButton(displayName(reader), buttons.isEmpty());
			button.putClientProperty("html.disable", Boolean.TRUE);
			group.add(button);
			buttons.add(button);
			choices.add(button);
			choices.add(Box.createVerticalStrut(2));
		}
		JPanel panel = new JPanel(new BorderLayout());
		panel.add(words, BorderLayout.NORTH);
		panel.add(choices, BorderLayout.CENTER);
		return panel;
	}

	private static BaseIO ask(Component parent, String text, List<BaseIO> readers) {
		List<JRadioButton> buttons = new ArrayList<JRadioButton>();
		JPanel panel = panel(text, readers, buttons);
		buttons.get(0).addAncestorListener(new AncestorListener() {
			@Override
			public void ancestorAdded(AncestorEvent event) {
				event.getComponent().requestFocusInWindow();
			}

			@Override
			public void ancestorRemoved(AncestorEvent event) {
			}

			@Override
			public void ancestorMoved(AncestorEvent event) {
			}
		});
		Object[] options = { text("openAsOpen"), text("openAsCancel") };
		int answer = JOptionPane.showOptionDialog(parent, panel, text("openAsTitle"), JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
		if (answer != 0) {
			return null;
		}
		for (int i = 0; i < buttons.size(); i++) {
			if (buttons.get(i).isSelected()) {
				return readers.get(i);
			}
		}
		return null;
	}
}
