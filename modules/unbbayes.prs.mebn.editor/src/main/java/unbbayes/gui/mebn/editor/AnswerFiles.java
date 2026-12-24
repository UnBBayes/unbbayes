package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.controller.FileHistoryController;
import unbbayes.controller.PrintNet;
import unbbayes.controller.PrintPreviewer;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UCanvas;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Graph;

/** What leaves the <i>Beliefs</i> view (#2881): the network, a picture of it, a page on the printer, and the log of the question. */
final class AnswerFiles {

	/** What it asks of the editor. */
	interface Host {

		void say(String text);

		void warn(String text);

		boolean confirm(String question, String action);
	}

	/** How many pixels of a picture stand for one of the canvas, so that it is sharp in a document. */
	private static final int SHARP = 2;

	private static final List<String> PICTURES = Arrays.asList("png", "jpg", "jpeg", "gif", "bmp");

	private final Words words;
	private final Component window;
	private final Host host;
	private Function<JFileChooser, File> choose = this::ask;
	private Consumer<JDialog> open = dialog -> dialog.setVisible(true);

	/** @param window what the dialogs belong to */
	AnswerFiles(Words words, Component window, Host host) {
		this.words = words;
		this.window = window;
		this.host = host;
	}

	/** Saves the network as a Bayesian network, in the format of the name's ending. Its nodes keep the names that files and the API use. */
	void saveNetwork(Graph network, String name) {
		Map<String, BaseIO> formats = new LinkedHashMap<String, BaseIO>();
		formats.put("net", new NetIO());
		formats.put("dne", new DneIO());
		formats.put("xml", new XMLBIFIO());
		JFileChooser chooser = chooser("saveNetwork", name + ".net");
		for (Map.Entry<String, BaseIO> format : formats.entrySet()) {
			chooser.addChoosableFileFilter(
					new SimpleFileFilter(new String[] {format.getKey()}, format.getValue().getSupportedFilesDescription(false)));
		}
		chooser.setFileFilter(chooser.getChoosableFileFilters()[chooser.getChoosableFileFilters().length - formats.size()]);
		save(chooser, file -> {
			BaseIO format = formats.get(ending(file));
			if (format == null) {
				throw new IOException(words.get("saveNetworkEndings"));
			}
			format.save(file, network);
		}, "net");
	}

	/** Saves the whole network that a canvas shows, at its real size and without the grid. */
	void savePicture(UCanvas canvas, String name) {
		JFileChooser chooser = chooser("savePicture", name + ".png");
		chooser.setFileFilter(new SimpleFileFilter(PICTURES.toArray(new String[0]), words.get("pictureFiles")));
		save(chooser, file -> {
			if (!PICTURES.contains(ending(file)) || !ImageIO.write(picture(canvas), ending(file), file)) {
				throw new IOException(words.get("savePictureEndings"));
			}
		}, "png");
	}

	private static BufferedImage picture(UCanvas canvas) {
		Rectangle bounds = canvas.getContentBounds();
		BufferedImage picture = new BufferedImage(bounds.width * SHARP, bounds.height * SHARP, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = picture.createGraphics();
		g.setColor(CanvasPalette.current().canvas());
		g.fillRect(0, 0, picture.getWidth(), picture.getHeight());
		g.scale(SHARP, SHARP);
		g.translate(-bounds.x, -bounds.y);
		g.setClip(bounds);
		canvas.setGridSuppressed(true);
		try {
			canvas.paintAtActualSize(g);
		} finally {
			canvas.setGridSuppressed(false);
			g.dispose();
		}
		return picture;
	}

	private interface Writer {
		void write(File file) throws IOException;
	}

	/** @param ending what a name without an ending gets */
	private void save(JFileChooser chooser, Writer writer, String ending) {
		File file = choose.apply(chooser);
		if (file == null) {
			return;
		}
		if (ending(file).isEmpty()) {
			file = new File(file.getParentFile(), file.getName() + "." + ending);
		}
		if (file.exists() && !host.confirm(words.get("replaceFile", file.getName()), words.get("replace"))) {
			return;
		}
		try {
			writer.write(file);
		} catch (IOException | RuntimeException e) {
			e.printStackTrace();
			host.warn(words.get("saveFailedFile", file.getName(), e.getMessage() == null ? e : e.getMessage()));
			return;
		}
		if (file.getParentFile() != null) {
			FileHistoryController.getInstance().setCurrentDirectory(file.getParentFile());
		}
		host.say(words.get("fileSaved", file.getName()));
	}

	private static String ending(File file) {
		int dot = file.getName().lastIndexOf('.');
		return dot < 0 ? "" : file.getName().substring(dot + 1).toLowerCase(Locale.ROOT);
	}

	/** @param name a name for the file, which can have signs that a file's name can't */
	private JFileChooser chooser(String key, String name) {
		JFileChooser chooser = new JFileChooser(FileHistoryController.getInstance().getCurrentDirectory());
		chooser.setName(key + "File");
		chooser.setDialogTitle(words.get(key).replace("\u2026", ""));
		chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), name.replaceAll("[\\\\/:*?\"<>|(), ]+", "_").replace("_.", ".")));
		return chooser;
	}

	private File ask(JFileChooser chooser) {
		return chooser.showSaveDialog(window) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
	}

	/** Opens today's preview, from which the network is printed. */
	void print(UCanvas canvas, String title) {
		JDialog dialog = dialog(words.get("print"), new PrintPreviewer(new PrintNet(title, canvas, canvas.getContentBounds(), new PageFormat()), 0));
		dialog.setSize(UIScale.scale(720), UIScale.scale(540));
		dialog.setLocationRelativeTo(window);
		open.accept(dialog);
	}

	/**
	 * Opens a window with a text, such as the log of a question, with <b>Copy</b> and <b>Save…</b>.
	 *
	 * @param name a name for the file
	 */
	void showText(String title, String shown, String name) {
		JTextArea text = new JTextArea(shown, 28, 90);
		text.setName("answerText");
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setEditable(false);
		text.setCaretPosition(0);
		JButton copy = Look.button("copyText", words.get("copy"), null);
		copy.addActionListener(e -> copy(shown));
		JButton save = Look.button("saveText", words.get("saveText"), null);
		save.addActionListener(e -> save(chooser("saveText", name + ".txt"),
				file -> Files.write(file.toPath(), shown.getBytes(StandardCharsets.UTF_8)), "txt"));
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		buttons.add(copy);
		buttons.add(save);
		JPanel content = new JPanel(new BorderLayout());
		content.setPreferredSize(new Dimension(UIScale.scale(760), UIScale.scale(520)));
		content.add(new JScrollPane(text), BorderLayout.CENTER);
		content.add(buttons, BorderLayout.SOUTH);
		show(title, content);
	}

	/**
	 * Opens a window of its own, beside which the answer can still be used. Esc closes it.
	 *
	 * @return the window
	 */
	JDialog show(String title, JComponent content) {
		JDialog dialog = dialog(title, content);
		dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);
		dialog.pack();
		dialog.setLocationRelativeTo(window);
		open.accept(dialog);
		return dialog;
	}

	void copy(String text) {
		StringSelection copied = new StringSelection(text);
		Toolkit.getDefaultToolkit().getSystemClipboard().setContents(copied, copied);
	}

	private JDialog dialog(String title, Component content) {
		JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(window), title.replace("\u2026", ""));
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		dialog.add(content);
		return dialog;
	}

	/** Answers instead of the file dialog, for tests. */
	void setChoose(Function<JFileChooser, File> choose) {
		this.choose = choose;
	}

	/** Gets the dialogs instead of the screen, for tests. */
	void setOpen(Consumer<JDialog> open) {
		this.open = open;
	}
}
