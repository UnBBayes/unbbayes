import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.function.Predicate;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Helpers for screenshots of plug-in tutorials (#443), whose steps go through menus, file choosers and modal
 * dialogs.
 * <p>
 * A modal dialog blocks the code that opens it, so every click that may open one is sent with
 * {@link SwingUtilities#invokeLater} ({@link #clickLater}); the scenario then waits for the dialog with
 * {@link #waitForDialog}. A dialog is a window of its own, which {@link Shots#shoot} does not paint, so
 * {@link #shootWithDialog} paints the main window and then the dialog, with a plain title bar, centred on it,
 * the way the reader sees it.
 */
final class Dialogs {

	/** How long to wait for a dialog before giving up, in milliseconds. */
	private static final int TIMEOUT = 60_000;

	private Dialogs() {
	}

	/**
	 * Finds a menu item of the main window's menu bar by its text, at any depth. Plug-ins name their items in
	 * their {@code plugin.xml} or their resources, so give the text of each language the scenario runs in.
	 *
	 * @param frame the main window
	 * @param texts the item's text, e.g. {@code Learning}, or its texts in several languages, tried in turn
	 * @return the item
	 * @throws IllegalStateException if no item has one of these texts; the message lists the menus' items
	 */
	static JMenuItem menuItem(JFrame frame, String... texts) {
		JMenuBar bar = frame.getJMenuBar();
		for (String text : texts) {
			for (int i = 0; i < bar.getMenuCount(); i++) {
				JMenuItem found = find(bar.getMenu(i), text);
				if (found != null) {
					return found;
				}
			}
		}
		StringBuilder all = new StringBuilder();
		for (int i = 0; i < bar.getMenuCount(); i++) {
			JMenu menu = bar.getMenu(i);
			all.append(menu.getText()).append(": ");
			for (int j = 0; j < menu.getItemCount(); j++) {
				all.append(menu.getItem(j) == null ? "-" : menu.getItem(j).getText()).append(", ");
			}
			all.append("\n");
		}
		throw new IllegalStateException("no menu item " + String.join(" or ", texts) + "; the menus have\n" + all);
	}

	private static JMenuItem find(JMenu menu, String text) {
		if (menu == null) {
			return null;
		}
		for (int i = 0; i < menu.getItemCount(); i++) {
			JMenuItem item = menu.getItem(i);
			if (item instanceof JMenu) {
				JMenuItem inner = find((JMenu) item, text);
				if (inner != null) {
					return inner;
				}
			} else if (item != null && text.equals(item.getText())) {
				return item;
			}
		}
		return null;
	}

	/** Clicks a button or menu item later on the event thread, so a modal dialog it opens doesn't block. */
	static void clickLater(AbstractButton button) {
		SwingUtilities.invokeLater(button::doClick);
	}

	/**
	 * Waits until a dialog is showing that contains a component with the given text (a label, a button, a
	 * check box...) or has it as its title.
	 *
	 * @param text the text to look for
	 * @return the dialog
	 * @throws Exception if no such dialog appears within a minute
	 */
	static JDialog waitForDialog(String text) throws Exception {
		return waitForDialog(text, w -> text.equals(((JDialog) w).getTitle()) || hasText(w, text));
	}

	/**
	 * Waits until a message box ({@link javax.swing.JOptionPane}) is showing, for steps where another dialog
	 * with the same button text is open behind it (the sample size dialog of the sampling plug-ins, #552).
	 *
	 * @return the message box
	 * @throws Exception if none appears within a minute
	 */
	static JDialog waitForMessage() throws Exception {
		return waitForDialog("a message", w -> component((Container) w, javax.swing.JOptionPane.class) != null);
	}

	/**
	 * Waits until a dialog is showing that contains a file chooser.
	 *
	 * @return the dialog
	 * @throws Exception if none appears within a minute
	 */
	static JDialog waitForFileChooser() throws Exception {
		return waitForDialog("a file chooser", w -> component((Container) w, JFileChooser.class) != null);
	}

	/**
	 * Waits until a dialog of the given class is showing, for dialogs whose texts change with the language.
	 *
	 * @param simpleName the dialog's class name without its package, e.g. {@code LearningPNEditionDialog}
	 * @return the dialog
	 * @throws Exception if none appears within a minute
	 */
	static JDialog waitForDialogOfClass(String simpleName) throws Exception {
		return waitForDialog(simpleName, w -> w.getClass().getSimpleName().equals(simpleName));
	}

	/**
	 * Waits until a dialog is showing that holds a component of the given class and is not {@code other}, for plain
	 * {@code JDialog}s a plug-in fills with its own panel (the probability tables of PRM - RU, #2384), one after
	 * the other.
	 *
	 * @param simpleName the class name of the component inside, without its package, e.g. {@code PrmTable}
	 * @param other a dialog to skip (the previous one, still disposing), or null
	 * @return the dialog
	 * @throws Exception if none appears within a minute
	 */
	static JDialog waitForDialogContaining(String simpleName, JDialog other) throws Exception {
		return waitForDialog("a " + simpleName, w -> w != other && componentOfClass((Container) w, simpleName) != null);
	}

	/**
	 * Finds a component by its class name, for the classes of a plug-in, which are not on the scenarios' class path.
	 *
	 * @param root where to look
	 * @param simpleName the class name without its package
	 * @return the first such component under {@code root}, depth first, or null
	 */
	static Component componentOfClass(Container root, String simpleName) {
		for (Component c : root.getComponents()) {
			if (c.getClass().getSimpleName().equals(simpleName)) {
				return c;
			}
			if (c instanceof Container) {
				Component found = componentOfClass((Container) c, simpleName);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static JDialog waitForDialog(String what, Predicate<Window> match) throws Exception {
		long end = System.currentTimeMillis() + TIMEOUT;
		while (System.currentTimeMillis() < end) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (Window w : Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing() && match.test(w)) {
						found[0] = (JDialog) w;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no dialog with " + what + " appeared");
	}

	/**
	 * Chooses a file in a file chooser dialog, as typing its name and clicking Open does.
	 *
	 * @param dialog the dialog, from {@link #waitForFileChooser()}
	 * @param file the file to choose
	 * @throws Exception if the dialog has no file chooser
	 */
	static void chooseFile(JDialog dialog, File file) throws Exception {
		JFileChooser chooser = component(dialog, JFileChooser.class);
		Shots.onEdt(() -> {
			chooser.setCurrentDirectory(file.getAbsoluteFile().getParentFile());
			chooser.setSelectedFile(file.getAbsoluteFile());
		});
		SwingUtilities.invokeLater(chooser::approveSelection);
	}

	/**
	 * Clicks the button with the given text in a dialog, later on the event thread (it may open the next
	 * dialog).
	 *
	 * @param dialog the dialog
	 * @param text the button's text, e.g. {@code Ok}
	 */
	static void click(Container dialog, String text) {
		click(dialog, new String[] { text });
	}

	/**
	 * Clicks the first button that has one of the texts, for buttons whose text changes with the language
	 * (the Learning windows read theirs from EN/PT bundles, #492).
	 *
	 * @param dialog the dialog
	 * @param texts  the button's text in each language, e.g. {@code "No", "N\u00e3o"}
	 */
	static void click(Container dialog, String... texts) {
		for (String text : texts) {
			AbstractButton button = button(dialog, text);
			if (button != null) {
				clickLater(button);
				return;
			}
		}
		throw new IllegalStateException("no button " + java.util.Arrays.toString(texts) + " in " + dialog);
	}

	/**
	 * @param root where to look
	 * @param text the button's text
	 * @return the first button (or check box, radio button) with that text, or null
	 */
	static AbstractButton button(Container root, String text) {
		for (Component c : root.getComponents()) {
			if (c instanceof AbstractButton && text.equals(((AbstractButton) c).getText())) {
				return (AbstractButton) c;
			}
			if (c instanceof Container) {
				AbstractButton inner = button((Container) c, text);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}

	/**
	 * @param root where to look
	 * @param type the component class
	 * @return the first component of that class, or null
	 */
	static <T> T component(Container root, Class<T> type) {
		for (Component c : root.getComponents()) {
			if (type.isInstance(c)) {
				return type.cast(c);
			}
			if (c instanceof Container) {
				T inner = component((Container) c, type);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}

	private static boolean hasText(Component c, String text) {
		if (c instanceof JLabel && text.equals(((JLabel) c).getText())
				|| c instanceof AbstractButton && text.equals(((AbstractButton) c).getText())) {
			return true;
		}
		if (c instanceof Container) {
			for (Component child : ((Container) c).getComponents()) {
				if (hasText(child, text)) {
					return true;
				}
			}
		}
		return false;
	}

	/** Height of the title bar drawn above a dialog, in window points. */
	private static final int TITLE_BAR = 26;

	/**
	 * Paints the main window, then the dialog centred on it with a title bar and a thin border, into
	 * {@code dir/name}.
	 *
	 * @param frame the main window
	 * @param dialog the dialog showing over it
	 * @param dir the folder of the images
	 * @param name the file name
	 * @throws Exception if the image cannot be written
	 */
	static void shootWithDialog(JFrame frame, JDialog dialog, File dir, String name) throws Exception {
		shootWithWindow(frame, dialog.getRootPane(), dialog.getTitle(), dir, name);
	}

	/**
	 * Paints the main window, then a second top-level window (a {@link JFrame} some plug-ins use instead of
	 * a dialog) centred on it, as {@link #shootWithDialog} does for dialogs.
	 *
	 * @param frame the main window
	 * @param window the other window showing over it
	 * @param dir the folder of the images
	 * @param name the file name
	 * @throws Exception if the image cannot be written
	 */
	static void shootWithFrame(JFrame frame, JFrame window, File dir, String name) throws Exception {
		shootWithWindow(frame, window.getRootPane(), window.getTitle(), dir, name);
	}

	/**
	 * Waits until a top-level window (not a dialog) of the given class is showing.
	 *
	 * @param simpleName the window's class name without its package, e.g. {@code MCParametersPane}
	 * @return the window
	 * @throws Exception if none appears within a minute
	 */
	static JFrame waitForFrameOfClass(String simpleName) throws Exception {
		long end = System.currentTimeMillis() + TIMEOUT;
		while (System.currentTimeMillis() < end) {
			JFrame[] found = new JFrame[1];
			Shots.onEdt(() -> {
				for (Window w : Window.getWindows()) {
					if (w instanceof JFrame && w.isShowing() && w.getClass().getSimpleName().equals(simpleName)) {
						found[0] = (JFrame) w;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no window " + simpleName + " appeared");
	}

	/** Paints the main window and, centred on it, the root pane of another window with a title bar. */
	private static void shootWithWindow(JFrame frame, JRootPane inner, String windowTitle, File dir, String name)
			throws Exception {
		Shots.settle();
		Shots.onEdt(() -> {
			try {
				double s = Shots.SCALE;
				JRootPane root = frame.getRootPane();
				BufferedImage image = new BufferedImage((int) (root.getWidth() * s), (int) (root.getHeight() * s),
						BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
				g.scale(s, s);
				root.printAll(g);

				int w = inner.getWidth(), h = inner.getHeight();
				int x = Math.max(0, (root.getWidth() - w) / 2);
				int y = Math.max(0, (root.getHeight() - h - TITLE_BAR) / 2);
				Color panel = UIManager.getColor("Panel.background");
				boolean dark = panel != null && panel.getRed() + panel.getGreen() + panel.getBlue() < 384;
				// shadow, title bar, border
				g.setColor(new Color(0, 0, 0, dark ? 120 : 50));
				g.fillRoundRect(x - 2, y - 1, w + 8, h + TITLE_BAR + 8, 12, 12);
				g.setColor(dark ? new Color(0x3c3f41) : new Color(0xe8e8e8));
				g.fillRect(x, y, w, TITLE_BAR);
				g.setColor(dark ? new Color(0xdddddd) : new Color(0x333333));
				g.setFont(g.getFont().deriveFont(Font.BOLD, 13f));
				String title = windowTitle == null ? "" : windowTitle;
				int tw = g.getFontMetrics().stringWidth(title);
				g.drawString(title, x + (w - tw) / 2, y + 18);
				Graphics2D content = (Graphics2D) g.create(x, y + TITLE_BAR, w, h);
				inner.printAll(content);
				content.dispose();
				g.setColor(dark ? new Color(0x555555) : new Color(0xaaaaaa));
				g.drawRect(x, y, w - 1, h + TITLE_BAR - 1);
				g.dispose();
				dir.mkdirs();
				ImageIO.write(image, "png", new File(dir, name));
				System.out.println("wrote " + new File(dir, name));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
	}
}
