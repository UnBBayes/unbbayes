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
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.UIManager;

import unbbayes.controller.ConfigurationsController;
import unbbayes.draw.CanvasPalette;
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

	/** Asks which reader to use, or null to cancel; a test answers without a window. */
	public interface Question {
		BaseIO ask(String text, List<BaseIO> readers);

		/** The reader that reads the file now, to be selected when the user asks to choose again. */
		default void inUse(BaseIO reader) {
		}

		/** @return whether the user wants the last choice kept for the file */
		default boolean remember() {
			return true;
		}
	}

	private OpenAs() { }

	/**
	 * @param several the readers to choose from, and the one that failed if the content had picked it
	 * @return null if the user cancelled
	 * @throws IOException if the last reader that was left could not read the file
	 */
	public static Read read(Component parent, File file, MoreThanOneCompatibleIOException several) throws IOException {
		return read(file, several, dialog(parent));
	}

	/** @return the question as a dialog over the component */
	public static Question dialog(Component parent) {
		JCheckBox remember = new JCheckBox(text("openAsRemember"), true);
		return new Question() {
			private BaseIO inUse;

			@Override
			public void inUse(BaseIO reader) {
				inUse = reader;
			}

			@Override
			public BaseIO ask(String text, List<BaseIO> readers) {
				return OpenAs.ask(parent, text, readers, inUse, remember);
			}

			@Override
			public boolean remember() {
				return remember.isSelected();
			}
		};
	}

	/** As {@link #read(Component, File, MoreThanOneCompatibleIOException)}, with another way to ask. */
	public static Read read(File file, MoreThanOneCompatibleIOException several, Question question) throws IOException {
		List<BaseIO> readers = new ArrayList<BaseIO>(several.getIOs());
		BaseIO failed = several.getFailedIO();
		Throwable reason = several.getCause();
		question.inUse(several.getCurrentIO());
		while (true) {
			String text = failed == null ? text("openAsMessage", file.getName())
					: text(readers.size() == 1 ? "openAsFailedOne" : "openAsFailed", displayName(failed), file.getName(), reasonOf(reason));
			BaseIO chosen = question.ask(text, readers);
			if (chosen == null) {
				return null;
			}
			try {
				Graph graph = chosen.load(file);
				Configurations settings = ConfigurationsController.getInstance().getConfigurations();
				settings.setReader(file.toString(), question.remember() ? chosen.getReaderId() : null);
				settings.setReaderInUse(file.toString(), chosen.getReaderId());
				return new Read(chosen, graph);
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

	/** @return ": reason", without its period; nothing if the error only has a class name to show */
	private static String reasonOf(Throwable reason) {
		String message = reason.getMessage();
		if (message == null || message.trim().isEmpty() || reason.getCause() != null && message.equals(reason.getCause().toString())) {
			return "";
		}
		return ": " + (message.endsWith(".") ? message.substring(0, message.length() - 1) : message);
	}

	/** @return a plain name for the core's readers; a plug-in's reader says its own with {@link BaseIO#getName()} */
	public static String displayName(BaseIO io) {
		String key = io.getClass() == NetIO.class ? "openAsNet" : io.getClass() == DneIO.class ? "openAsDne"
				: io.getClass() == XMLBIFIO.class ? "openAsXmlBif" : null;
		return key == null ? io.getName() : text(key);
	}

	/** @return the text of the key in the current language */
	public static String text(String key, Object... values) {
		ResourceBundle words = unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
		return values.length == 0 ? words.getString(key) : MessageFormat.format(words.getString(key), values);
	}

	/**
	 * The text and one radio button for each reader. The one in use is selected, else the first, which is the core's if
	 * it takes the file.
	 */
	static JPanel panel(String text, List<BaseIO> readers, BaseIO inUse, List<JRadioButton> buttons) {
		JTextArea words = new JTextArea(text, 0, 40); // not a label: a file name is never read as HTML
		words.setLineWrap(true);
		words.setWrapStyleWord(true);
		words.setEditable(false);
		words.setFocusable(false);
		words.setOpaque(false);
		words.setFont(UIManager.getFont("Label.font"));
		words.setSize(words.getPreferredSize().width, Short.MAX_VALUE); // else the dialog is sized for one line
		JPanel choices = new JPanel();
		choices.setLayout(new BoxLayout(choices, BoxLayout.Y_AXIS));
		choices.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
		ButtonGroup group = new ButtonGroup();
		for (BaseIO reader : readers) {
			JRadioButton button = new JRadioButton(displayName(reader), readers.contains(inUse) ? reader == inUse : buttons.isEmpty());
			button.putClientProperty("html.disable", Boolean.TRUE);
			group.add(button);
			buttons.add(button);
			choices.add(button);
		}
		selected(buttons).getAccessibleContext().setAccessibleDescription(text); // the text can't have the focus
		JPanel panel = new JPanel(new BorderLayout());
		panel.add(words, BorderLayout.NORTH);
		panel.add(choices, BorderLayout.CENTER);
		return panel;
	}

	static JRadioButton selected(List<JRadioButton> buttons) {
		for (JRadioButton button : buttons) {
			if (button.isSelected()) {
				return button;
			}
		}
		return buttons.get(0);
	}

	/** The check box, apart from the choices because it says something about all of them, and how to choose again. */
	static JPanel below(JCheckBox remember) {
		JPanel below = new JPanel(new BorderLayout());
		below.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
		below.add(remember, BorderLayout.NORTH);
		JLabel again = new JLabel(text("openAsAgain"));
		again.setForeground(CanvasPalette.current().mutedText());
		Icon box = UIManager.getIcon("CheckBox.icon");
		int indent = remember.getInsets().left + (box == null ? 0 : box.getIconWidth()) + remember.getIconTextGap();
		again.setBorder(BorderFactory.createEmptyBorder(2, indent, 0, 0)); // under the box's words
		below.add(again, BorderLayout.SOUTH);
		remember.getAccessibleContext().setAccessibleDescription(again.getText());
		return below;
	}

	private static BaseIO ask(Component parent, String text, List<BaseIO> readers, BaseIO inUse, JCheckBox remember) {
		List<JRadioButton> buttons = new ArrayList<JRadioButton>();
		JPanel panel = panel(text, readers, inUse, buttons);
		panel.add(below(remember), BorderLayout.SOUTH);
		Object[] options = { text("openAsOpen"), text("openAsCancel") };
		JOptionPane pane = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION, null, options, options[0]) {
			@Override
			public void selectInitialValue() {
				selected(buttons).requestFocusInWindow(); // the selected choice, not a button, has the keyboard
			}
		};
		JDialog dialog = pane.createDialog(parent, text("openAsTitle"));
		dialog.setVisible(true);
		dialog.dispose();
		if (pane.getValue() != options[0]) {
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
