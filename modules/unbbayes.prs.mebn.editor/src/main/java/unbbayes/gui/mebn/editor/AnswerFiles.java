package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

import javax.imageio.ImageIO;
import java.util.zip.CRC32;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import javax.swing.UIManager;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.prs.mebn.ssbn.NumberNetwork;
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

	private static final int BYTES_OF_A_PIXEL = 4;

	/** A picture for a paper: the page it is made for, 16.5 by 21 cm in points, its dots per inch and its most pixels. */
	private static final double PAGE_WIDTH = 468, PAGE_HEIGHT = 600, PRINT_DPI = 300, POINTS_OF_AN_INCH = 72;
	private static final long MOST_PIXELS = 40_000_000;

	/** Marks a picture of the Map, which goes into papers. */
	private static final String FOR_PAPER = "forPaper";

	private static final List<String> PICTURES = Arrays.asList("png", "jpg", "jpeg", "gif", "bmp");

	private final Words words;
	private final Component window;
	private final Host host;
	private Function<JFileChooser, File> choose = this::ask;
	private Consumer<JDialog> open = dialog -> dialog.setVisible(true);
	private LongSupplier room = AnswerFiles::freeMemory;

	private Encoder encode = ImageIO::write;

	/** Writes an image to a file, as {@link ImageIO#write(java.awt.image.RenderedImage, String, File)} does. */
	interface Encoder {
		/** @return false if there is no writer for this ending */
		boolean write(BufferedImage image, String ending, File file) throws IOException;
	}

	/** @param window what the dialogs belong to */
	AnswerFiles(Words words, Component window, Host host) {
		this.words = words;
		this.window = window;
		this.host = host;
	}

	/** Saves the network as a Bayesian network, in the format of the name's ending. Its nodes keep the names that files and the API use. */
	void saveNetwork(Graph network, String name, NumberNetwork numbers) {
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
			if (numbers == null) {
				format.save(file, network);
				return;
			}
			String warning = numbers.save(format, file, network); // right only with all its observed numbers entered (#4212)
			if (warning != null) {
				SwingUtilities.invokeLater(() -> showText(words.get("saveNetwork"), warning, name));
			}
		}, "net");
	}

	/** Saves the whole network that a canvas shows, at its real size and without the grid. */
	void savePicture(UCanvas canvas, String name) {
		savePicture(pictureOf(canvas, 0), name);
	}

	/**
	 * Asks for a file and saves what a component paints in it.
	 *
	 * @param picture has the size of the picture, and doesn't have to be on the screen
	 * @param name    a name for the file
	 */
	void savePicture(JComponent picture, String name) {
		JFileChooser chooser = chooser("savePicture", name + ".png");
		chooser.setFileFilter(new SimpleFileFilter(PICTURES.toArray(new String[0]), words.get("pictureFiles")));
		save(chooser, file -> {
			if (!PICTURES.contains(ending(file))) {
				throw new IOException(words.get("savePictureEndings"));
			}
			writePicture(picture, file);
		}, "png");
	}

	/**
	 * Paints the picture and writes it beside the file first, so that a write that fails, for lack of memory or anything
	 * else, leaves no broken file and keeps the one that was to be replaced (#3889).
	 */
	private void writePicture(JComponent picture, File file) throws IOException {
		BufferedImage painted = paint(picture);
		boolean dated = isForPaper(picture) && ending(file).equals("png");
		Path target = file.exists() ? file.toPath().toRealPath() : file.toPath().toAbsolutePath(); // a link stays a link
		Path part = Files.createTempFile(target.getParent(), "picture", ".part");
		try {
			boolean written;
			try {
				written = encode.write(painted, ending(file), part.toFile());
			} catch (OutOfMemoryError e) { // some formats need a second copy of the picture
				throw tooLarge(picture, e);
			}
			if (!written) {
				throw new IOException(words.get("savePictureEndings"));
			}
			if (dated) { // so that a word processor gives it the width of the page
				writeDotsPerInch(part, painted.getWidth() * POINTS_OF_AN_INCH / (picture.getWidth() * onPage(picture)));
			}
			try {
				Files.move(part, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(part);
		}
	}

	/**
	 * @param margin how much room to leave around the nodes
	 * @return what paints all the nodes of a canvas at 100%, whatever its zoom and wherever it is scrolled to, without the dots behind them
	 */
	static JComponent pictureOf(UCanvas canvas, int margin) {
		boolean map = canvas instanceof FullCanvas || canvas instanceof MapCanvas; // light and on white in any theme
		Rectangle all = canvas.getContentBounds();
		JComponent picture = new JComponent() {

			private static final long serialVersionUID = 1L;

			@Override
			public void paint(Graphics g) {
				// the palette follows the window's background, so a picture of the Map says that it is white while it is painted
				Object window = map ? UIManager.put("Panel.background", Color.WHITE) : null;
				boolean opaque = canvas.isOpaque(); // or the canvas fills itself with the colour of the theme that the window has
				if (map) {
					canvas.setOpaque(false);
				}
				try {
					paintCanvas(g);
				} finally {
					if (map) {
						UIManager.put("Panel.background", window);
						canvas.setOpaque(opaque);
					}
				}
			}

			private void paintCanvas(Graphics g) {
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setColor(map ? Color.WHITE : CanvasPalette.current().canvas());
				g2.fillRect(0, 0, getWidth(), getHeight());
				canvas.setGridSuppressed(true);
				try {
					canvas.runAtActualSize(() -> {
						Rectangle now = canvas.getContentBounds(); // Beliefs puts its cards in the middle, which is elsewhere at another zoom
						g2.translate(margin - now.x, margin - now.y);
						g2.setClip(now.x - margin, now.y - margin, getWidth(), getHeight());
						if (canvas instanceof FullCanvas) {
							((FullCanvas) canvas).paintUnmarked(g2);
						} else if (canvas instanceof MapCanvas) {
							((MapCanvas) canvas).paintUnmarked(g2);
						} else {
							canvas.paintAtActualSize(g2);
						}
					});
				} finally {
					canvas.setGridSuppressed(false);
					g2.dispose();
				}
			}
		};
		picture.setSize(all.width + 2 * margin, all.height + 2 * margin);
		if (map) {
			picture.putClientProperty(FOR_PAPER, Boolean.TRUE);
		}
		return picture;
	}

	/** Paints a picture sharp if there is memory for it, and else at its own size. */
	private BufferedImage paint(JComponent picture) throws IOException {
		long pixels = Math.min(room.getAsLong() / BYTES_OF_A_PIXEL, Integer.MAX_VALUE - 8); // the most that an array can have
		long own = (long) picture.getWidth() * picture.getHeight();
		if (own > pixels) {
			throw tooLarge(picture, null);
		}
		double sharp = own * SHARP * SHARP <= pixels ? SHARP : 1;
		if (isForPaper(picture)) { // at least 300 dots per inch on a page, as far as the pixels go
			sharp = Math.max(SHARP, PRINT_DPI / POINTS_OF_AN_INCH * onPage(picture));
			sharp = Math.min(sharp, Math.sqrt((double) Math.min(pixels, MOST_PIXELS) / own));
		}
		try {
			BufferedImage painted = new BufferedImage((int) (picture.getWidth() * sharp), (int) (picture.getHeight() * sharp),
					BufferedImage.TYPE_INT_RGB);
			Graphics2D g = painted.createGraphics();
			g.scale(sharp, sharp);
			picture.paint(g);
			g.dispose();
			return painted;
		} catch (OutOfMemoryError e) { // the memory that is free doesn't have to be in one piece
			throw tooLarge(picture, e);
		}
	}

	private IOException tooLarge(JComponent picture, Throwable cause) {
		return new IOException(words.get("pictureTooLarge", words.number(picture.getWidth()), words.number(picture.getHeight())), cause);
	}

	/** @return how many bytes a picture may have: half of what the program can still get, because it goes on working */
	private static long freeMemory() {
		Runtime program = Runtime.getRuntime();
		return (program.maxMemory() - program.totalMemory() + program.freeMemory()) / 2;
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

	private static boolean isForPaper(JComponent picture) {
		return Boolean.TRUE.equals(picture.getClientProperty(FOR_PAPER));
	}

	/** @return how many points one pixel of the drawing is when the picture fills the page */
	private static double onPage(JComponent picture) {
		return Math.min(PAGE_WIDTH / picture.getWidth(), PAGE_HEIGHT / picture.getHeight());
	}

	/** Adds the chunk that says a PNG's dots per inch, after the header, which is always the first 33 bytes. */
	private static void writeDotsPerInch(Path png, double dpi) throws IOException {
		byte[] plain = Files.readAllBytes(png);
		int perMetre = (int) Math.ceil(dpi / 0.0254), header = 33;
		byte[] type = { 'p', 'H', 'Y', 's' };
		ByteBuffer chunk = ByteBuffer.allocate(21);
		chunk.putInt(9).put(type).putInt(perMetre).putInt(perMetre).put((byte) 1);
		CRC32 check = new CRC32();
		check.update(chunk.array(), 4, 13);
		chunk.putInt((int) check.getValue());
		try (OutputStream out = Files.newOutputStream(png)) {
			out.write(plain, 0, header);
			out.write(chunk.array());
			out.write(plain, header, plain.length - header);
		}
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

	/** Changes what writes the picture, for tests. */
	void setEncoder(Encoder encode) {
		this.encode = encode;
	}

	/** Says how many bytes a picture may have, for tests. */
	void setRoom(LongSupplier room) {
		this.room = room;
	}

	/** Gets the dialogs instead of the screen, for tests. */
	void setOpen(Consumer<JDialog> open) {
		this.open = open;
	}
}
