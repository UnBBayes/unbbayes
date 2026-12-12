package unbbayes.gui.util;

import java.awt.Component;
import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.net.URI;
import java.util.ResourceBundle;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.BoxLayout;

import unbbayes.util.Debug;
import unbbayes.util.DocsLinks;
import unbbayes.util.ResourceController;

/**
 * Opens a documentation page in the system browser (issue #449). This replaced the old
 * JavaHelp window.
 * <p>
 * When no browser can be opened (no desktop support, a headless JVM, or the browser
 * call fails), a dialog shows the address in a text field so the user can copy it. In a
 * headless JVM the address is logged instead, since no dialog can be shown.
 * <p>
 * The browser call and the fallback are interfaces so tests can check which path runs
 * without opening a real browser or a real dialog.
 */
public final class DocsBrowser {

	/** Opens an address in a browser. */
	public interface Opener {
		/**
		 * @param uri the page to open
		 * @return {@code true} if a browser was asked to open it
		 * @throws Exception if the browser call failed
		 */
		boolean open(URI uri) throws Exception;
	}

	/** What to do when no browser could open the page. */
	public interface Fallback {
		/**
		 * @param parent the component that asked for help (may be {@code null})
		 * @param uri the page that could not be opened
		 */
		void show(Component parent, URI uri);
	}

	/** Opens pages with {@link Desktop#browse(URI)} when the platform supports it. */
	public static final Opener DESKTOP = new Opener() {
		public boolean open(URI uri) throws Exception {
			if (GraphicsEnvironment.isHeadless() || !Desktop.isDesktopSupported()) {
				return false;
			}
			Desktop desktop = Desktop.getDesktop();
			if (!desktop.isSupported(Desktop.Action.BROWSE)) {
				return false;
			}
			desktop.browse(uri);
			return true;
		}
	};

	/** Shows the address in a dialog, or logs it when the JVM is headless. */
	public static final Fallback DIALOG = new Fallback() {
		public void show(Component parent, URI uri) {
			if (GraphicsEnvironment.isHeadless()) {
				Debug.println(DocsBrowser.class, "Documentation: " + uri);
				return;
			}
			ResourceBundle resource = ResourceController.newInstance().getBundle(
					unbbayes.gui.resources.GuiResources.class.getName());
			JOptionPane.showMessageDialog(parent, addressPanel(resource.getString("docsNotOpened"), uri),
					resource.getString("docsNotOpenedTitle"), JOptionPane.INFORMATION_MESSAGE);
		}
	};

	private DocsBrowser() {
		// static helpers only
	}

	/**
	 * Opens the page for the given window in the system browser, or shows its address.
	 *
	 * @param parent the window that asked for help; its class picks the page
	 *            ({@link DocsLinks#forWindow(String, java.util.Locale)})
	 */
	public static void openFor(Component parent) {
		String className = parent == null ? null : parent.getClass().getName();
		open(parent, DocsLinks.forWindow(className,
				ResourceController.newInstance().getDefaultLocale()), DESKTOP, DIALOG);
	}

	/**
	 * Opens a page with the opener, and runs the fallback if it could not.
	 *
	 * @param parent the component that asked (passed on to the fallback)
	 * @param uri the page
	 * @param opener how to open it
	 * @param fallback what to do when the opener returns {@code false} or throws
	 * @return {@code true} if the opener opened the page
	 */
	public static boolean open(Component parent, URI uri, Opener opener, Fallback fallback) {
		try {
			if (opener.open(uri)) {
				return true;
			}
		} catch (Exception e) {
			// e.g. no default browser registered; the user still gets the address
			Debug.println(DocsBrowser.class, "Could not open " + uri, e);
		}
		fallback.show(parent, uri);
		return false;
	}

	/**
	 * A message above a read-only, selectable text field holding the address.
	 *
	 * @param message the explanation shown above the address
	 * @param uri the address
	 * @return the panel for the dialog
	 */
	static JPanel addressPanel(String message, URI uri) {
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		JLabel label = new JLabel(message);
		label.setAlignmentX(Component.LEFT_ALIGNMENT);
		JTextField address = new JTextField(uri.toString());
		address.setEditable(false);
		address.setAlignmentX(Component.LEFT_ALIGNMENT);
		// selected up front, so one copy shortcut takes the whole address
		address.selectAll();
		panel.add(label);
		panel.add(address);
		return panel;
	}
}
