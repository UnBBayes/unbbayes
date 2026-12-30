package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.io.File;
import java.util.Map;

import javax.swing.JInternalFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.draw.UCanvas;
import unbbayes.gui.ZoomMenuItems;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.ResourceController;

/** Zoom, <i>Fit</i> and the legend of the MFrag canvas, and the <i>View</i> menu in front of a MEBN window (#4744). */
public class CanvasZoomTest {

	private static final File STAR_TREK = new File("examples/mebn/StarTrek/StarTrek.ubf");

	private MEBNEditorWindow window;
	private MEBNEditor editor;
	private JInternalFrame front;
	private JMenu view;
	private Map<ZoomMenuItems.Command, JMenuItem> items;

	private interface Step {
		void run() throws Exception;
	}

	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		if (failed[0] != null) {
			throw new AssertionError(failed[0].getMessage(), failed[0]);
		}
		SwingUtilities.invokeAndWait(() -> { }); // what the step left for later
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private static Component find(Container in, String name) {
		for (Component child : in.getComponents()) {
			Component found = name.equals(child.getName()) ? child : child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private void open(MultiEntityBayesianNetwork model, int width, int height) throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		on(() -> {
			window = new MEBNEditorWindow(model);
			editor = window.getEditor();
			editor.setSize(width, height);
			layOut(editor);
			front = window;
			view = new JMenu("View");
			items = ZoomMenuItems.addTo(view, ResourceController.newInstance()
					.getBundle(unbbayes.gui.resources.GuiResources.class.getName()), () -> front);
		});
	}

	private void choose(ZoomMenuItems.Command command) throws Exception {
		on(() -> items.get(command).doClick(0));
	}

	private String status() {
		return ((unbbayes.gui.StatusLine) find(editor, "statusLine")).getValue();
	}

	private void assertTheMenuZooms() throws Exception {
		UCanvas shown = editor.getZoomCanvas();
		assertNotNull(shown);
		choose(ZoomMenuItems.Command.ACTUAL_SIZE);
		assertEquals(1.0, shown.getZoom(), 1e-9);
		choose(ZoomMenuItems.Command.ZOOM_IN);
		assertTrue(shown.getZoom() > 1.0);
		assertEquals(Math.round(shown.getZoom() * 100) + "%", status());
		choose(ZoomMenuItems.Command.ZOOM_OUT);
		assertEquals(1.0, shown.getZoom(), 1e-9);
		choose(ZoomMenuItems.Command.ZOOM_OUT);
		assertTrue(shown.getZoom() < 1.0);
		choose(ZoomMenuItems.Command.ZOOM_TO_FIT);
		assertEquals(Math.round(shown.getZoom() * 100) + "%", status());
	}

	@Test
	public void theViewMenuZoomsModelMapAndBeliefs() throws Exception {
		open(new UbfIO().loadMebn(STAR_TREK), 1400, 800);
		UCanvas mfrag = editor.getZoomCanvas();
		assertTheMenuZooms();
		on(() -> ((javax.swing.AbstractButton) find(editor, "viewMap")).doClick(0));
		UCanvas map = editor.getZoomCanvas();
		assertTrue(map != mfrag);
		assertTheMenuZooms();
		on(() -> editor.getHeader().views.setSelectedIndex(2));
		assertTrue(editor.getZoomCanvas() != map && editor.getZoomCanvas() != mfrag);
		assertTheMenuZooms();
	}

	@Test
	public void theItemsAreOffOnlyWhileThereIsNoCanvas() throws Exception {
		open(new MultiEntityBayesianNetwork("Empty"), 1400, 800);
		assertNull(editor.getZoomCanvas());
		assertNull(status());
		on(() -> view.setSelected(true));
		items.values().forEach(item -> assertFalse(item.isEnabled()));
		on(() -> view.setSelected(false));
		items.values().forEach(item -> assertTrue("a disabled item would not take its key", item.isEnabled()));
	}

	@Test
	public void theCanvasHasZoomButtonsAndALegendThatHidesWhenLow() throws Exception {
		open(new UbfIO().loadMebn(STAR_TREK), 1400, 800);
		Component legend = find(editor, "canvasLegend");
		assertTrue(legend.isVisible());
		UCanvas canvas = editor.getZoomCanvas();
		double before = canvas.getZoom();
		Container corner = legend.getParent();
		on(() -> ((javax.swing.AbstractButton) find(corner, "zoomIn")).doClick(0));
		assertTrue(canvas.getZoom() > before);
		on(() -> {
			corner.setSize(corner.getWidth(), 399);
			corner.doLayout();
		});
		assertFalse(legend.isVisible());
	}

	@Test
	public void theWheelWithTheMenuKeyZoomsTheMFragCanvas() throws Exception {
		open(new UbfIO().loadMebn(STAR_TREK), 1400, 800);
		UCanvas canvas = editor.getZoomCanvas();
		double before = canvas.getZoom();
		int key = java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMask() == java.awt.Event.META_MASK
				? java.awt.event.InputEvent.META_DOWN_MASK : java.awt.event.InputEvent.CTRL_DOWN_MASK;
		on(() -> canvas.dispatchEvent(new java.awt.event.MouseWheelEvent(canvas, java.awt.event.MouseEvent.MOUSE_WHEEL,
				System.currentTimeMillis(), key, 200, 200, 0, false, java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, -1)));
		assertTrue(canvas.getZoom() > before);
		assertEquals(Math.round(canvas.getZoom() * 100) + "%", status());
	}

	@Test
	public void theLegendHidesWhileANodeIsUnderIt() throws Exception {
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(STAR_TREK);
		model.setCurrentMFrag(model.getMFragByName("DangerToSelf_MFrag"));
		open(model, 1280, 780);
		choose(ZoomMenuItems.Command.ZOOM_TO_FIT);
		assertTrue("DangerToSelf_MFrag leaves it room", painted().isVisible());

		MultiEntityBayesianNetwork other = new UbfIO().loadMebn(STAR_TREK);
		MFrag tall = other.getMFragByName("DangerToSelf_MFrag");
		for (int i = 0; i < 12; i++) {
			unbbayes.prs.mebn.ResidentNode node = new unbbayes.prs.mebn.ResidentNode("Tall" + i, tall);
			node.setPosition(300, 500 + i * 120);
			tall.addResidentNode(node);
		}
		other.setCurrentMFrag(tall);
		open(other, 1280, 780);
		choose(ZoomMenuItems.Command.ZOOM_TO_FIT);
		assertFalse("a tall MFrag after Fit", painted().isVisible());
	}

	/** The legend, after the canvas was painted as on the screen. */
	private Component painted() throws Exception {
		Component legend = find(editor, "canvasLegend");
		on(() -> {
			Container corner = legend.getParent();
			java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(corner.getWidth(), corner.getHeight(),
					java.awt.image.BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = image.createGraphics();
			corner.printAll(g);
			g.dispose();
		});
		on(() -> { });
		return legend;
	}

	@Test
	public void fitShowsAllOfALargeMFrag() throws Exception {
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(STAR_TREK);
		MFrag large = model.getDomainMFragList().get(0);
		for (int i = 0; i < 24; i++) {
			unbbayes.prs.mebn.ResidentNode node = new unbbayes.prs.mebn.ResidentNode("Extra" + i, large);
			node.setPosition(100 + (i % 6) * 320, 700 + (i / 6) * 300);
			large.addResidentNode(node);
		}
		model.setCurrentMFrag(large);
		open(model, 1400, 800);
		choose(ZoomMenuItems.Command.ZOOM_TO_FIT);
		UCanvas canvas = editor.getZoomCanvas();
		JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, canvas);
		on(() -> {
			assertTrue("a large MFrag needs a smaller zoom", canvas.getZoom() < 1.0);
			Rectangle shown = viewport.getViewRect();
			int nodes = 0;
			for (Node node : large.getNodes()) {
				int x = (int) (node.getPosition().x * canvas.getZoom());
				int y = (int) (node.getPosition().y * canvas.getZoom());
				assertTrue(node.getName() + " at " + x + "," + y + " is not in " + shown, shown.contains(x, y));
				nodes++;
			}
			assertTrue(nodes >= 20);
		});
	}
}
