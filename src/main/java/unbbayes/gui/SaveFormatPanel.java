package unbbayes.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Rectangle;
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
	 * @return the panel, or null where there is nothing to choose: fewer than two formats with a line, unless the only
	 *         one isn't the model's present format
	 */
	static SaveFormatPanel of(BaseIO io, File file, Graph graph, ResourceBundle texts) {
		if (!(io instanceof FileExtensionIODelegator) || graph == null) {
			return null;
		}
		FileExtensionIODelegator delegator = (FileExtensionIODelegator) io;
		List<BaseIO> said = new ArrayList<BaseIO>();
		for (BaseIO format : delegator.getSaveChoices(file, graph)) {
			String line = format.getSaveSummary(graph);
			if (line != null && !line.isEmpty()) {
				said.add(format);
			}
		}
		BaseIO present = delegator.getPresentFormat();
		if (said.isEmpty() || said.size() == 1 && (present == null || said.get(0) == present)) {
			return null;
		}
		return new SaveFormatPanel(said, present, delegator.getSupportedFileExtensions(false), graph, texts);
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
			String line = format.getSaveSummary(graph);
			if (format == present) {
				line = texts.getString("saveFormatAsOpened") + " " + line;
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
			add(row, sentence(line));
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
		}
		files.setText(text);
		String option = chosen.getSaveOption(graph);
		box.setText(option == null ? " " : "<html><body style='width:" + scaled(WIDTH * 2 / 3) + "px'>" + escape(option));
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
