package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;

import org.junit.Test;

import unbbayes.draw.UCanvas;
import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.util.Shortcuts;

/**
 * The View menu's zoom items and the status bar's zoom indicator (issue #59).
 */
public class ZoomMenuItemsTest {

	private static ResourceBundle bundle(Locale locale) {
		return ResourceBundle.getBundle(GuiResources.class.getName(), locale);
	}

	@Test
	public void itemsHaveTheirLabelsAndPlatformShortcuts() {
		JMenu view = new JMenu("View");
		Map<ZoomMenuItems.Command, JMenuItem> items = ZoomMenuItems.addTo(view, bundle(Locale.ENGLISH), () -> null);
		assertEquals(4, view.getItemCount());
		assertEquals("Zoom In", items.get(ZoomMenuItems.Command.ZOOM_IN).getText());
		assertEquals("Zoom Out", items.get(ZoomMenuItems.Command.ZOOM_OUT).getText());
		assertEquals("Actual Size", items.get(ZoomMenuItems.Command.ACTUAL_SIZE).getText());
		assertEquals("Zoom to Fit", items.get(ZoomMenuItems.Command.ZOOM_TO_FIT).getText());

		int menu = Shortcuts.menuMask();
		assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, menu),
				items.get(ZoomMenuItems.Command.ZOOM_IN).getAccelerator());
		assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, menu),
				items.get(ZoomMenuItems.Command.ZOOM_OUT).getAccelerator());
		assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_0, menu),
				items.get(ZoomMenuItems.Command.ACTUAL_SIZE).getAccelerator());
		assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_1, menu | InputEvent.SHIFT_DOWN_MASK),
				items.get(ZoomMenuItems.Command.ZOOM_TO_FIT).getAccelerator());
	}

	@Test
	public void portugueseLabels() {
		JMenu view = new JMenu("Exibir");
		Map<ZoomMenuItems.Command, JMenuItem> items = ZoomMenuItems.addTo(view, bundle(new Locale("pt")),
				() -> null);
		assertEquals("Ampliar", items.get(ZoomMenuItems.Command.ZOOM_IN).getText());
		assertEquals("Reduzir", items.get(ZoomMenuItems.Command.ZOOM_OUT).getText());
		assertEquals("Tamanho Real", items.get(ZoomMenuItems.Command.ACTUAL_SIZE).getText());
		assertEquals("Ajustar à Janela", items.get(ZoomMenuItems.Command.ZOOM_TO_FIT).getText());
		assertNotNull(bundle(new Locale("pt")).getString(ZoomIndicator.TOOLTIP_KEY));
	}

	@Test
	public void commandsActOnTheCanvasAndIgnoreMissingWindows() {
		UCanvas canvas = new UCanvas();
		ZoomMenuItems.perform(ZoomMenuItems.Command.ZOOM_IN, null); // no window: nothing happens
		assertNull(ZoomMenuItems.canvasOf(null));
		ZoomMenuItems.perform(ZoomMenuItems.Command.ZOOM_IN, canvas);
		assertEquals(1.1, canvas.getZoom(), 1e-9);
		ZoomMenuItems.perform(ZoomMenuItems.Command.ACTUAL_SIZE, canvas);
		assertEquals(1.0, canvas.getZoom(), 0);
		ZoomMenuItems.perform(ZoomMenuItems.Command.ZOOM_OUT, canvas);
		assertEquals(0.9, canvas.getZoom(), 1e-9);
	}

	@Test
	public void indicatorShowsTheZoomAndResetsOnClick() {
		UCanvas canvas = new UCanvas();
		ZoomIndicator indicator = new ZoomIndicator(canvas, bundle(Locale.ENGLISH));
		assertEquals("100%", indicator.getText());
		canvas.setZoom(0.5);
		assertEquals("50%", indicator.getText());
		canvas.setZoom(2.0);
		assertEquals("200%", indicator.getText());
		indicator.doClick();
		assertEquals(1.0, canvas.getZoom(), 0);
		assertEquals("100%", indicator.getText());
	}
}
