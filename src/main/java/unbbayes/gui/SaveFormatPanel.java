package unbbayes.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.prs.Graph;

/**
 * The list <i>Format</i> at the right of the Save window (#2223): one row for each format that can save the model and
 * says what it keeps ({@link BaseIO#getSaveSummary}), and the box that the chosen one adds.
 *
 * @since 5.0.0
 */
class SaveFormatPanel extends JScrollPane {

	private static final long serialVersionUID = 1L;

	private static final int WIDTH = 280;

	private final transient ResourceBundle texts;
	private final transient Graph graph;
	private final transient List<BaseIO> formats;
	private final transient String[] endings;
	private final List<JRadioButton> buttons = new ArrayList<JRadioButton>();
	private final List<JPanel> rows = new ArrayList<JPanel>();
	private final JLabel files = new JLabel(" ");
	private final JCheckBox box = new JCheckBox();
	/** Told when the user takes another format. */
	private transient Runnable changed = () -> { };

	/**
	 * @param io the formats of the window
	 * @return the panel with every format that can save the model; null if none of them says what it keeps, or if there is
	 *         nothing to choose: only one format, and it is the model's present one
	 */
	static SaveFormatPanel of(BaseIO io, File file, Graph graph, ResourceBundle texts) {
		if (!(io instanceof FileExtensionIODelegator) || graph == null) {
			return null;
		}
		FileExtensionIODelegator delegator = (FileExtensionIODelegator) io;
		return of(io, file, graph, texts, null);
	}

	/**
	 * As {@link #of(BaseIO, File, Graph, ResourceBundle)}, but after a refused save the list also comes up without lines,
	 * so that the format that keeps what was refused can be chosen.
	 * @param offered the class of that format, or null
	 */
	static SaveFormatPanel of(BaseIO io, File file, Graph graph, ResourceBundle texts, Class<? extends BaseIO> offered) {
		if (!(io instanceof FileExtensionIODelegator)) {
			return null;
		}
		FileExtensionIODelegator delegator = (FileExtensionIODelegator) io;
		List<BaseIO> choices = delegator.getSaveChoices(file, graph);
		BaseIO present = delegator.getPresentFormat(file);
		boolean offers = offered != null && choices.stream().anyMatch(format -> format.getFormatClass() == offered);
		if (!offers && choices.stream().allMatch(format -> line(format, graph).isEmpty())
				|| choices.size() == 1 && (present == null || choices.get(0) == present)) {
			return null;
		}
		return new SaveFormatPanel(choices, present, delegator.getSupportedFileExtensions(false), graph, texts);
	}

	/** @return the format's line, empty if it has none */
	private static String line(BaseIO format, Graph graph) {
		String line = format.getSaveSummary(graph);
		return line == null ? "" : line;
	}

	private SaveFormatPanel(List<BaseIO> formats, BaseIO present, String[] endings, Graph graph, ResourceBundle texts) {
		this.formats = formats;
		this.endings = endings;
		this.graph = graph;
		this.texts = texts;
		JPanel body = new Body();
		body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
		body.setBorder(BorderFactory.createEmptyBorder(0, scaled(8), 0, scaled(4)));
		JLabel heading = new JLabel(texts.getString("saveFormat"));
		heading.setFont(heading.getFont().deriveFont(Font.BOLD));
		add(body, heading);
		body.getAccessibleContext().setAccessibleName(heading.getText());
		ButtonGroup group = new ButtonGroup();
		for (BaseIO format : formats) {
			String line = line(format, graph);
			if (format == present) {
				line = (texts.getString("saveFormatPresent") + " " + line).trim();
			}
			JRadioButton button = new JRadioButton(OpenAs.displayName(format));
			button.setFont(button.getFont().deriveFont(Font.BOLD));
			button.setOpaque(false);
			button.getAccessibleContext().setAccessibleDescription(line);
			button.addActionListener(e -> update(true));
			group.add(button);
			buttons.add(button);
			JPanel row = new JPanel() {
				private static final long serialVersionUID = 1L;

				@Override
				public Dimension getMaximumSize() {
					return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
				}
			};
			row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
			add(row, button);
			MouseAdapter press = new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					button.doClick(0);
				}
			};
			row.addMouseListener(press);
			if (!line.isEmpty()) {
				JTextArea sentence = sentence(line);
				sentence.addMouseListener(press);
				add(row, sentence);
			}
			rows.add(row);
			body.add(Box.createVerticalStrut(scaled(6)));
			add(body, row);
		}
		body.add(Box.createVerticalStrut(scaled(8)));
		files.setForeground(CanvasPalette.current().mutedText());
		add(body, files);
		box.setSelected(true);
		add(body, box);
		body.add(Box.createVerticalGlue());
		setViewportView(body);
		setBorder(null);
		setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		setPreferredSize(new Dimension(scaled(WIDTH), scaled(240)));
		buttons.get(Math.max(0, formats.indexOf(present))).setSelected(true);
		update(false);
	}

	/** Chooses the format of this class, if it is listed. */
	void choose(Class<? extends BaseIO> format) {
		for (int i = 0; i < formats.size(); i++) {
			if (formats.get(i).getFormatClass() == format) {
				buttons.get(i).setSelected(true);
				update(false);
				return;
			}
		}
	}

	/** As wide as the panel, so that lines wrap, and as tall as it needs, so that the panel scrolls. */
	private static class Body extends JPanel implements Scrollable {

		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return scaled(16);
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	private static void add(JPanel parent, javax.swing.JComponent child) {
		child.setAlignmentX(Component.LEFT_ALIGNMENT);
		parent.add(child);
	}

	/** @return the line in the secondary colour, wrapped to the panel and never cut */
	private static JTextArea sentence(String line) {
		JTextArea text = new JTextArea(line);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setEditable(false);
		text.setFocusable(false);
		text.setOpaque(false);
		text.setForeground(CanvasPalette.current().mutedText());
		text.setBorder(BorderFactory.createEmptyBorder(0, scaled(26), scaled(2), 0));
		text.setSize(scaled(WIDTH - 16), Short.MAX_VALUE); // so that its height is that of the wrapped lines
		return text;
	}

	/** @return the sentence about the files, as it is set in the label */
	String filesText() {
		return files.getText();
	}

	/** @return the sentence about the files, as a screen reader gets it */
	String filesSaid() {
		return files.getAccessibleContext().getAccessibleName();
	}

	/** Paints the chosen row and fits the sentence about the files and the box to the format. */
	private void update(boolean byTheUser) {
		BaseIO chosen = getChosen();
		for (int i = 0; i < rows.size(); i++) {
			boolean on = formats.get(i) == chosen;
			rows.get(i).setOpaque(on);
			rows.get(i).setBackground(on ? CanvasPalette.current().selectionFill() : null);
		}
		List<File> written = chosen.getFilesWritten(fileFor(new File("model")), graph);
		String text = " ";
		if (written.size() == 2) {
			text = MessageFormat.format(texts.getString("saveFormatTwoFiles"), ending(written.get(0)), ending(written.get(1)));
		} else if (written.size() == 3) {
			text = MessageFormat.format(texts.getString("saveFormatThreeFiles"), ending(written.get(0)), ending(written.get(1)),
					ending(written.get(2)));
		}
		// HTML, so that a long sentence wraps as the box's does
		files.setText(written.size() < 2 ? " " : "<html><body style='width:" + scaled(WIDTH * 2 / 3) + "px'>" + escape(text));
		// a screen reader gets the sentence, not the markup
		files.getAccessibleContext().setAccessibleName(text.trim());
		String option = chosen.getSaveOption(graph);
		box.setText(option == null ? " " : "<html><body style='width:" + scaled(WIDTH * 2 / 3) + "px'>" + escape(option));
		box.getAccessibleContext().setAccessibleName(option == null ? "" : option);
		box.setVisible(option != null);
		repaint();
		if (byTheUser) {
			changed.run();
		}
	}

	private static String ending(File file) {
		int dot = file.getName().lastIndexOf('.');
		return dot < 0 ? file.getName() : file.getName().substring(dot);
	}

	private static String escape(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;");
	}

	private static int scaled(int pixels) {
		return UIScale.scale(pixels);
	}

	void onChange(Runnable listener) {
		changed = listener;
	}

	BaseIO getChosen() {
		for (int i = 0; i < buttons.size(); i++) {
			if (buttons.get(i).isSelected()) {
				return formats.get(i);
			}
		}
		return formats.get(0);
	}

	/** @return the file with an ending that the chosen format writes */
	File fileFor(File typed) {
		return FileExtensionIODelegator.withEnding(typed, getChosen(), endings);
	}

	/**
	 * @return the name as typed, with the chosen format's ending where it has another format's; a name without an ending,
	 *         and no name, stay as they are
	 */
	String renamed(String typed) {
		if (typed == null || typed.isEmpty()) {
			return typed;
		}
		File name = new File(typed);
		boolean hasEnding = false;
		for (String ending : endings) {
			hasEnding |= typed.toLowerCase().endsWith("." + ending.replaceFirst("^\\*?\\.", "").toLowerCase());
		}
		return hasEnding ? fileFor(name).getPath() : typed;
	}

	/** Tells the chosen format about its box, just before it saves. */
	void applyOption() {
		if (getChosen().getSaveOption(graph) != null) {
			getChosen().setSaveOption(box.isSelected());
		}
	}

	/** The box is ticked again for the next save. */
	void resetOption() {
		if (getChosen().getSaveOption(graph) != null) {
			getChosen().setSaveOption(true);
		}
	}
}
