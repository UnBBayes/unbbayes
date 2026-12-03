package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.io.File;
import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

import unbbayes.io.LoadWarning;

/**
 * Non-modal dialog that lists the non-fatal problems found while opening a file (issue #116), so
 * that the user can keep working on the network while reading them.
 * @see UnBBayesFrame#showLoadWarnings(unbbayes.util.extension.UnBBayesModule, File)
 */
public class LoadWarningsDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.gui.resources.GuiResources.class.getName());

	private final JTextArea textArea;

	private final JButton closeButton;

	private final JButton copyButton;

	/**
	 * Builds the dialog; it is not shown.
	 * @param owner : the main window
	 * @param file : the file that was opened
	 * @param warnings : the warnings, not empty
	 */
	public LoadWarningsDialog(Window owner, File file, List<LoadWarning> warnings) {
		super(owner, MessageFormat.format(resource.getString("loadWarningsTitle"), file.getName()),
				ModalityType.MODELESS);
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);

		JLabel header = new JLabel(MessageFormat.format(resource.getString("loadWarningsMessage"),
				file.getName(), warnings.size()), UIManager.getIcon("OptionPane.warningIcon"), JLabel.LEADING);
		header.setIconTextGap(12);

		textArea = new JTextArea(formatWarnings(warnings));
		textArea.setEditable(false);
		textArea.setLineWrap(true);
		textArea.setWrapStyleWord(true);
		textArea.setMargin(new java.awt.Insets(4, 6, 4, 6));
		textArea.setCaretPosition(0);
		textArea.setRows(Math.min(14, Math.max(6, 4 * warnings.size())));
		JScrollPane scroll = new JScrollPane(textArea);
		scroll.setPreferredSize(new Dimension(560, scroll.getPreferredSize().height));

		copyButton = new JButton(resource.getString("loadWarningsCopy"));
		copyButton.setToolTipText(resource.getString("loadWarningsCopyToolTip"));
		copyButton.addActionListener(e -> getToolkit().getSystemClipboard()
				.setContents(new StringSelection(textArea.getText()), null));
		closeButton = new JButton(resource.getString("loadWarningsClose"));
		closeButton.addActionListener(e -> dispose());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		buttons.add(copyButton);
		buttons.add(closeButton);

		JPanel content = new JPanel(new BorderLayout(0, 10));
		content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
		content.add(header, BorderLayout.NORTH);
		content.add(scroll, BorderLayout.CENTER);
		content.add(buttons, BorderLayout.SOUTH);
		setContentPane(content);
		getRootPane().setDefaultButton(closeButton);
		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);
		pack();
		setLocationRelativeTo(owner);
	}

	/**
	 * @param warnings : the warnings
	 * @return one paragraph per warning, each starting with a bullet, in the language of the GUI
	 * (issue #120)
	 * @see #formatWarnings(List, Locale)
	 */
	public static String formatWarnings(List<LoadWarning> warnings) {
		return formatWarnings(warnings, unbbayes.util.ResourceController.newInstance().getDefaultLocale());
	}

	/**
	 * @param warnings : the warnings
	 * @param locale : the language of the messages (English if there are none in that language)
	 * @return one paragraph per warning, each starting with a bullet, with the line of the warning
	 * if it is known (issue #120)
	 * @see LoadWarning#toString(Locale)
	 */
	public static String formatWarnings(List<LoadWarning> warnings, Locale locale) {
		StringBuilder text = new StringBuilder();
		for (LoadWarning warning : warnings) {
			if (text.length() > 0) {
				text.append("\n\n");
			}
			text.append("• ").append(warning.toString(locale));
		}
		return text.toString();
	}

	/** @return the text area with the warnings */
	public JTextArea getTextArea() {
		return textArea;
	}

	/** @return the button that closes the dialog */
	public JButton getCloseButton() {
		return closeButton;
	}

	/** @return the button that copies the warnings to the clipboard */
	public JButton getCopyButton() {
		return copyButton;
	}
}
