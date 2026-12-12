package unbbayes.gui.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import org.junit.Test;

/**
 * Tests {@link DocsBrowser}: the browser is tried first, and the address is shown when it
 * can't be used (#449). No real browser or dialog is opened.
 */
public class DocsBrowserTest {

	private static final URI PAGE = URI.create("https://unbbayes.github.io/unbbayes/");

	/** Records the pages the fallback was asked to show. */
	private static final class RecordingFallback implements DocsBrowser.Fallback {
		final List<URI> shown = new ArrayList<URI>();
		Component parent;

		public void show(Component parent, URI uri) {
			this.parent = parent;
			shown.add(uri);
		}
	}

	/** When the browser opens the page, no fallback is shown. */
	@Test
	public void openedPagesNeedNoFallback() {
		final List<URI> opened = new ArrayList<URI>();
		RecordingFallback fallback = new RecordingFallback();
		boolean result = DocsBrowser.open(null, PAGE, new DocsBrowser.Opener() {
			public boolean open(URI uri) {
				opened.add(uri);
				return true;
			}
		}, fallback);
		assertTrue(result);
		assertEquals(1, opened.size());
		assertEquals(PAGE, opened.get(0));
		assertTrue(fallback.shown.isEmpty());
	}

	/** When the platform has no browser support, the fallback shows the address. */
	@Test
	public void noBrowserShowsTheAddress() {
		RecordingFallback fallback = new RecordingFallback();
		JLabel parent = new JLabel();
		boolean result = DocsBrowser.open(parent, PAGE, new DocsBrowser.Opener() {
			public boolean open(URI uri) {
				return false;
			}
		}, fallback);
		assertFalse(result);
		assertEquals(1, fallback.shown.size());
		assertEquals(PAGE, fallback.shown.get(0));
		assertSame(parent, fallback.parent);
	}

	/** When the browser call fails, the fallback shows the address instead of an error. */
	@Test
	public void aFailingBrowserShowsTheAddress() {
		RecordingFallback fallback = new RecordingFallback();
		boolean result = DocsBrowser.open(null, PAGE, new DocsBrowser.Opener() {
			public boolean open(URI uri) throws Exception {
				throw new java.io.IOException("no default browser");
			}
		}, fallback);
		assertFalse(result);
		assertEquals(1, fallback.shown.size());
		assertNull(fallback.parent);
	}

	/** The dialog's address field is read-only and selected, ready to copy. */
	@Test
	public void theAddressFieldIsReadOnlyAndSelected() {
		JPanel panel = DocsBrowser.addressPanel("message", PAGE);
		JTextField field = null;
		for (Component c : panel.getComponents()) {
			if (c instanceof JTextField) {
				field = (JTextField) c;
			}
		}
		if (field == null) {
			fail("no address field in " + panel);
		}
		assertFalse(field.isEditable());
		assertEquals(PAGE.toString(), field.getText());
		assertEquals(PAGE.toString(), field.getSelectedText());
	}

	/** The JavaHelp library is gone from the core (#449); the help window can't come back by accident. */
	@Test
	public void javaHelpIsNotOnTheClasspath() {
		try {
			Class.forName("javax.help.HelpSet");
			fail("javax.help.HelpSet is still on the classpath");
		} catch (ClassNotFoundException expected) {
			// the dependency was removed
		}
	}
}
