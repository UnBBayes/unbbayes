package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Collectors;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** The <i>Map</i>: which cards and arrows it has, where they go, and what one can do there (#2882). */
public class MapTest {

	private static final File STAR_TREK = new File("examples/mebn/StarTrek/StarTrek.ubf");
	private static final String[] INPUTS = {"Starship_MFrag > DangerToOthers_MFrag", "Starship_MFrag > DangerToSelf_MFrag",
			"Zone_MFrag > StarshipExistence_MFrag", "Starship_MFrag > Zone_MFrag", "Zone_MFrag > Starship_MFrag",
			"Starship_MFrag > SensorReport_MFrag", "StarshipExistence_MFrag > SensorReport_MFrag"};

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;

	@Before
	public void read() throws Exception {
		model = new UbfIO().loadMebn(STAR_TREK);
	}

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

	private void open(Locale locale) throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		on(() -> {
			editor = new MEBNEditor(model, null, locale);
			editor.setSize(1280, 780);
			layOut(editor);
			button("viewMap").doClick();
			layOut(editor);
		});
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

	private AbstractButton button(String name) {
		return (AbstractButton) find(editor, name);
	}

	private static AbstractButton in(JPopupMenu menu, String name) {
		return (AbstractButton) find(menu, name);
	}

	private MFrag mfrag(String name) {
		return model.getMFragByName(name);
	}

	private MapCanvas canvas() {
		return editor.getMap().getCanvas();
	}

	private static List<String> sorted(List<String> list) {
		List<String> sorted = new ArrayList<>(list);
		Collections.sort(sorted);
		return sorted;
	}

	@Test
	public void anArrowGoesFromTheNodesHomeToWhereTheyAreInputs() {
		MTheoryMap map = new MTheoryMap(model.getDomainMFragList());
		List<String> arrows = map.arrowsAmong(map.mfrags, false).stream().map(one -> one.from.getName() + " > " + one.to.getName())
				.collect(Collectors.toList());
		assertEquals(sorted(Arrays.asList(INPUTS)), sorted(arrows));
		MTheoryMap.Arrow report = map.arrows.stream().filter(one -> !one.condition && one.from == mfrag("Starship_MFrag")
				&& one.to == mfrag("SensorReport_MFrag")).findFirst().get();
		assertEquals("several nodes share one arrow", 3, report.nodes.size());
	}

	@Test
	public void onlyAnMFragWithItsOwnNodeAsInputHasALoop() {
		MTheoryMap map = new MTheoryMap(model.getDomainMFragList());
		for (MFrag mfrag : map.mfrags) {
			String own = mfrag.getName().equals("Zone_MFrag") ? "[ZoneMD]" : mfrag.getName().equals("Starship_MFrag") ? "[DistFromOwn]" : "[]";
			assertEquals(mfrag.getName(), own, map.loopOf(mfrag).stream().map(node -> node.getName()).collect(Collectors.toList()).toString());
		}
	}

	@Test
	public void whatOnlyConditionsUseIsKnown() {
		MTheoryMap map = new MTheoryMap(model.getDomainMFragList());
		assertEquals("[SRData_MFrag, StarshipData_MFrag]", map.mfrags.stream().filter(map::isOnlyInConditions).map(MFrag::getName)
				.collect(Collectors.toList()).toString());
	}

	/** Checks what a layout promises, for any cards and arrows. */
	private static MapLayout layout(int count, int... ends) {
		List<Dimension> sizes = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			sizes.add(new Dimension(200, 60 + 25 * (i % 4)));
		}
		List<int[]> arrows = new ArrayList<>();
		for (int i = 0; i < ends.length; i += 2) {
			arrows.add(new int[] {ends[i], ends[i + 1]});
		}
		MapLayout layout = new MapLayout(sizes, arrows);
		for (int i = 0; i < count; i++) {
			assertEquals(sizes.get(i), layout.cards[i].getSize());
			for (int other = 0; other < i; other++) {
				assertFalse(layout.cards[i].intersects(layout.cards[other]));
			}
		}
		for (int i = 0; i < arrows.size(); i++) {
			assertTrue("never in one column", layout.cards[arrows.get(i)[0]].x != layout.cards[arrows.get(i)[1]].x);
			boolean right = layout.cards[arrows.get(i)[0]].x < layout.cards[arrows.get(i)[1]].x;
			int last = layout.cards[arrows.get(i)[0]].x;
			for (Point pass : layout.passes.get(i)) {
				assertTrue("it goes on in its direction", right ? pass.x > last : pass.x < last + 200);
				last = pass.x;
				for (Rectangle card : layout.cards) {
					assertFalse("it passes beside the cards", card.contains(pass));
				}
			}
		}
		return layout;
	}

	@Test
	public void theArrowsGoToTheRight() {
		MapLayout chain = layout(4, 2, 1, 1, 0, 0, 3);
		assertTrue(chain.cards[2].x < chain.cards[1].x && chain.cards[1].x < chain.cards[0].x && chain.cards[0].x < chain.cards[3].x);
		MapLayout passing = layout(3, 0, 1, 1, 2, 0, 2);
		assertEquals("one column between them: where it comes in and where it goes out", 2, passing.passes.get(2).size());
		MapLayout next = layout(4, 0, 1, 1, 2, 3, 2);
		assertEquals("nothing points to it, so it is next to what it points to", next.cards[1].x, next.cards[3].x);
		assertEquals(0, layout(0).cards.length);
		assertEquals(new Point(), layout(1).cards[0].getLocation());
	}

	@Test
	public void circlesAreLaidOutToo() {
		layout(2, 0, 1, 1, 0);
		layout(3, 0, 1, 1, 2, 2, 0);
		Random random = new Random(2882);
		for (int run = 0; run < 100; run++) {
			int count = 2 + random.nextInt(12);
			List<Integer> ends = new ArrayList<>();
			HashSet<List<Integer>> known = new HashSet<>();
			for (int i = 0; i < 2 * count; i++) {
				int from = random.nextInt(count), to = random.nextInt(count);
				if (from != to && known.add(Arrays.asList(from, to))) {
					ends.addAll(Arrays.asList(from, to));
				}
			}
			layout(count, ends.stream().mapToInt(end -> end).toArray());
		}
	}

	@Test
	public void theMapHasACardForEachMFragBesideTheSideBar() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			assertFalse("no classic window was needed", editor.getClassicViews().isMade());
			for (MFrag mfrag : model.getDomainMFragList()) {
				assertNotNull(mfrag.getName(), canvas().boundsOf(mfrag));
				assertEquals(mfrag.getResidentNodeList().size(), canvas().rowsOf(mfrag).size());
			}
			assertEquals(sorted(Arrays.asList(INPUTS)), sorted(canvas().arrows()));
			assertEquals(Arrays.asList("Used only in conditions"), canvas().captions());
			assertTrue("they sit below the others",
					canvas().boundsOf(mfrag("SRData_MFrag")).y > canvas().boundsOf(mfrag("DangerToSelf_MFrag")).getMaxY());
			assertTrue(editor.getColumns().isListOpen());
			assertFalse(editor.getColumns().isPanelOpen());
			assertEquals("8 MFrags, 17 resident nodes. Double-click an MFrag to open it.", editor.getStatus().getText());
			assertEquals("it fits, so it isn't smaller", 1, canvas().getZoom(), 0);
			assertNull("the program's Edit menu has nothing to edit here", editor.getEditableCanvas());
			button("viewModel").doClick();
			assertTrue("it is open again", editor.getColumns().isPanelOpen());
		});
	}

	/** Each line begins and ends at its cards and goes behind no other. */
	@Test
	public void noLineRunsBehindACard() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			toggle("mapLinks");
			assertEquals(16, canvas().arrows().size());
			assertTrue("each has its arrows now", canvas().captions().isEmpty());
			for (int i = 0; i < canvas().paths().size(); i++) {
				Path2D path = canvas().paths().get(i);
				for (MFrag mfrag : model.getDomainMFragList()) {
					Rectangle card = canvas().boundsOf(mfrag);
					card.grow(-2, -2);
					java.awt.geom.PathIterator points = path.getPathIterator(null, 0.5);
					double[] at = new double[6];
					Point2D last = null;
					for (; !points.isDone(); points.next()) {
						points.currentSegment(at);
						Point2D next = new Point2D.Double(at[0], at[1]);
						assertFalse(canvas().arrows().get(i) + " behind " + mfrag.getName(),
								last != null && card.intersectsLine(last.getX(), last.getY(), next.getX(), next.getY()));
						last = next;
					}
				}
			}
		});
	}

	private void toggle(String extra) {
		in(editor.getMap().showMenu(), extra).doClick();
	}

	@Test
	public void showAddsEachThingByItself() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			MFrag danger = mfrag("DangerToSelf_MFrag");
			int residents = danger.getResidentNodeList().size(), inputs = danger.getInputNodeList().size(),
					conditions = danger.getContextNodeList().size();
			assertTrue(inputs > 0 && conditions > 0);
			toggle("mapInputs");
			assertEquals(residents + inputs, canvas().rowsOf(danger).size());
			assertTrue(in(editor.getMap().showMenu(), "mapInputs").isSelected());
			toggle("mapInputs");
			toggle("mapConditions");
			assertEquals(residents + conditions, canvas().rowsOf(danger).size());
			assertEquals(INPUTS.length, canvas().arrows().size());
			toggle("mapConditions");
			toggle("mapLinks");
			assertEquals(residents, canvas().rowsOf(danger).size());
			assertTrue(canvas().arrows().toString(), canvas().arrows().contains("StarshipData_MFrag ~ DangerToSelf_MFrag"));
			toggle("mapLinks");
			assertEquals(INPUTS.length, canvas().arrows().size());
		});
	}

	@Test
	public void anMFragIsHiddenAndShownFromTheMapAndTheTree() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			MFrag zone = mfrag("Zone_MFrag");
			assertFalse(in(editor.getMap().showMenu(), "mapShowAll").isEnabled());
			in(editor.getMap().menuOf(zone), "mapHide").doClick();
			assertNull(canvas().boundsOf(zone));
			assertTrue("its arrows are gone too", canvas().arrows().stream().noneMatch(arrow -> arrow.contains("Zone_MFrag")));
			assertTrue("the model still has it", model.getDomainMFragList().contains(zone));
			assertEquals("8 MFrags (1 hidden), 17 resident nodes. Double-click an MFrag to open it.", editor.getStatus().getText());
			in(editor.getModelTree().menuOf(zone), "mapShowOne").doClick();
			assertNotNull(canvas().boundsOf(zone));
			assertEquals("8 MFrags, 17 resident nodes. Double-click an MFrag to open it.", editor.getStatus().getText());
			for (MFrag mfrag : model.getDomainMFragList()) {
				in(editor.getModelTree().menuOf(mfrag), "mapHide").doClick();
			}
			assertTrue(find(editor, "mapAllHidden").isVisible());
			assertFalse(editor.getMap().hasPicture());
			assertTrue(editor.getStatus().getText(), editor.getStatus().getText().startsWith("8 MFrags (8 hidden), "));
			in(editor.getMap().showMenu(), "mapShowAll").doClick();
			assertFalse(find(editor, "mapAllHidden").isVisible());
			assertNotNull(canvas().boundsOf(zone));
		});
	}

	/** The side bar's menu works before the Map was looked at for the first time. */
	@Test
	public void anMFragIsHiddenBeforeTheMapIsOpened() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		on(() -> {
			editor = new MEBNEditor(model, null, Locale.ENGLISH);
			MFrag zone = mfrag("Zone_MFrag"), report = mfrag("SensorReport_MFrag");
			in(editor.getModelTree().menuOf(zone), "mapHide").doClick();
			in(editor.getModelTree().menuOf(report), "mapHide").doClick();
			in(editor.getModelTree().menuOf(report), "mapShowOne").doClick();
			editor.setSize(1280, 780);
			layOut(editor);
			button("viewMap").doClick();
			layOut(editor);
			assertNull(canvas().boundsOf(zone));
			assertNotNull(canvas().boundsOf(report));
			assertEquals("8 MFrags (1 hidden), 17 resident nodes. Double-click an MFrag to open it.", editor.getStatus().getText());
		});
	}

	private void mouse(int kind, Point2D at, int clicks) {
		Point2D view = canvas().toView(at);
		canvas().dispatchEvent(new MouseEvent(canvas(), kind, 0, kind == MouseEvent.MOUSE_PRESSED ? MouseEvent.BUTTON1_DOWN_MASK : 0,
				(int) view.getX(), (int) view.getY(), clicks, false, MouseEvent.BUTTON1));
	}

	private Point2D middle(String mfrag) {
		Rectangle card = canvas().boundsOf(mfrag(mfrag));
		return new Point2D.Double(card.getCenterX(), card.getCenterY());
	}

	private void key(int code) {
		// not sent as an event: Java would send it to what has the focus, and nothing has it here
		canvas().keyPressed(new KeyEvent(canvas(), KeyEvent.KEY_PRESSED, 0, 0, code, KeyEvent.CHAR_UNDEFINED));
	}

	@Test
	public void theMapAndTheTreeSelectTogether() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			canvas().setZoom(0.5); // a click is where it shows
			mouse(MouseEvent.MOUSE_PRESSED, middle("Zone_MFrag"), 1);
		});
		on(() -> {
			assertSame(mfrag("Zone_MFrag"), canvas().getSelected());
			assertSame(mfrag("Zone_MFrag"), RowTree.elementOf(editor.getModelTree().getTree().getSelectionPath()));
			assertFalse("it doesn't take the map's room", editor.getColumns().isPanelOpen());
			assertTrue(canvas().getAccessibleContext().getAccessibleDescription().startsWith("Zone_MFrag"));
			editor.getModelTree().getCommands().open(mfrag("SensorReport_MFrag").getResidentNodeList().get(0));
		});
		on(() -> {
			assertSame("the node's MFrag", mfrag("SensorReport_MFrag"), canvas().getSelected());
			editor.getModelTree().getCommands().open(model);
		});
		on(() -> assertNull(canvas().getSelected()));
	}

	@Test
	public void aDoubleClickOpensTheMFrag() throws Exception {
		open(Locale.ENGLISH);
		on(() -> mouse(MouseEvent.MOUSE_CLICKED, middle("DangerToSelf_MFrag"), 2));
		on(() -> {
			assertTrue(button("viewModel").isSelected());
			assertSame(mfrag("DangerToSelf_MFrag"), editor.getController().getCurrentMFrag());
			assertNotNull(editor.getEditableCanvas());
		});
	}

	@Test
	public void theKeysGoFromCardToCard() throws Exception {
		open(Locale.ENGLISH);
		on(() -> editor.getModelTree().getCommands().open(mfrag("Zone_MFrag")));
		on(() -> key(KeyEvent.VK_RIGHT));
		on(() -> {
			MFrag right = canvas().getSelected();
			assertTrue(canvas().boundsOf(right).x > canvas().boundsOf(mfrag("Zone_MFrag")).getMaxX());
			key(KeyEvent.VK_LEFT);
		});
		on(() -> {
			assertSame(mfrag("Zone_MFrag"), canvas().getSelected());
			key(KeyEvent.VK_LEFT); // there is nothing further left
		});
		on(() -> {
			assertSame(mfrag("Zone_MFrag"), canvas().getSelected());
			key(KeyEvent.VK_ENTER);
		});
		on(() -> assertTrue(button("viewModel").isSelected()));
	}

	private String tip(Point2D at) {
		return canvas().getToolTipText(new MouseEvent(canvas(), MouseEvent.MOUSE_MOVED, 0, 0, (int) Math.round(at.getX()),
				(int) Math.round(at.getY()), 0, false)); // Core gives it the place at 100%
	}

	@Test
	public void anArrowAndALoopNameTheirNodes() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			int at = canvas().arrows().indexOf("Zone_MFrag > StarshipExistence_MFrag");
			Point2D begin = beginOf(canvas().paths().get(at));
			String tip = tip(new Point2D.Double(begin.getX() + 5, begin.getY()));
			assertEquals("Nodes of Zone_MFrag that are inputs of StarshipExistence_MFrag: ZoneFShips(z), ZoneEShips(z)", tip);
			Rectangle card = canvas().boundsOf(mfrag("Zone_MFrag"));
			assertNull("the card itself says what it has", tip(new Point(card.x + 20, card.y + 20)));
			int size = com.formdev.flatlaf.util.UIScale.scale(20);
			assertEquals("Uses its own nodes from an earlier step: ZoneMD(z, t)", tip(new Point(card.x + card.width - size, card.y + size + 4)));
			assertNull(tip(new Point(2, 2)));
		});
	}

	/** A screen reader gets the sentences of the tooltips, as far as the selected card has these arrows now. */
	@Test
	public void theSelectedCardSaysItsArrows() throws Exception {
		open(Locale.ENGLISH);
		on(() -> editor.getModelTree().getCommands().open(mfrag("Zone_MFrag")));
		on(() -> {
			String said = canvas().getAccessibleContext().getAccessibleDescription();
			for (String part : Arrays.asList("Zone_MFrag. ", "ZoneMD(z, t)", "Uses its own nodes from an earlier step: ",
					"Nodes of Starship_MFrag that are inputs of Zone_MFrag: ", "Nodes of Zone_MFrag that are inputs of Starship_MFrag: ",
					"Nodes of Zone_MFrag that are inputs of StarshipExistence_MFrag: ")) {
				assertTrue(said, said.contains(part));
			}
			assertFalse(said, said.contains("conditions") || said.contains("SensorReport_MFrag"));
			toggle("mapLinks");
			said = canvas().getAccessibleContext().getAccessibleDescription();
			assertTrue(said, said.contains("Nodes of StarshipData_MFrag in the conditions of Zone_MFrag: "));
		});
	}

	/** The arrows at the selected card, in both directions, have its colour; the others don't. */
	@Test
	public void theArrowsOfTheSelectedCardAreMarked() throws Exception {
		open(Locale.ENGLISH);
		on(() -> editor.getModelTree().getCommands().open(mfrag("Zone_MFrag")));
		on(() -> {
			Dimension size = canvas().getPreferredSize();
			canvas().setSize(size);
			BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
			canvas().paint(image.getGraphics());
			int accent = unbbayes.draw.CanvasPalette.current().accent().getRGB();
			for (int i = 0; i < canvas().arrows().size(); i++) {
				Rectangle line = canvas().paths().get(i).getBounds();
				boolean found = false;
				for (int x = line.x + 8; x < line.x + line.width - 8; x++) { // away from the cards, whose outline has the colour too
					for (int y = line.y; y <= line.y + line.height; y++) {
						found |= image.getRGB(x, y) == accent && canvas().paths().get(i).intersects(x - 2, y - 2, 4, 4);
					}
				}
				assertEquals(canvas().arrows().get(i), canvas().arrows().get(i).contains("Zone_MFrag"), found);
			}
		});
	}

	private static Point2D beginOf(Path2D path) {
		double[] at = new double[6];
		path.getPathIterator(null).currentSegment(at);
		return new Point2D.Double(at[0], at[1]);
	}

	@Test
	public void theMapFollowsTheModel() throws Exception {
		open(Locale.ENGLISH);
		on(() -> assertNull(editor.getModelTree().getCommands().rename(mfrag("Zone_MFrag"), "Region_MFrag")));
		on(() -> {
			assertTrue(canvas().arrows().toString(), canvas().arrows().contains("Region_MFrag > Starship_MFrag"));
			editor.getModelTree().getCommands().addMFrag();
		});
		on(() -> {
			assertEquals(9, model.getDomainMFragList().size());
			assertNotNull(canvas().boundsOf(editor.getController().getCurrentMFrag()));
			assertTrue(canvas().captions().contains("Without links to other MFrags"));
		});
	}

	/** Also what a zoom of 50% shows small is in the picture at its own size. */
	@Test
	public void thePictureHasTheWholeMap() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			canvas().setZoom(0.5);
			JComponent picture = editor.getMap().picture();
			BufferedImage marked = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_ARGB);
			assertNotNull(canvas().getSelected());
			picture.paint(marked.getGraphics());
			canvas().select(null);
			Rectangle all = canvas().getContentBounds();
			assertTrue(picture.getWidth() > all.width && picture.getHeight() > all.height);
			BufferedImage image = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_ARGB);
			picture.paint(image.getGraphics());
			int background = image.getRGB(1, 1);
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					assertEquals("the selection isn't in the picture", image.getRGB(x, y), marked.getRGB(x, y));
				}
			}
			for (MFrag mfrag : model.getDomainMFragList()) {
				Rectangle card = canvas().boundsOf(mfrag);
				int margin = (picture.getWidth() - all.width) / 2;
				assertTrue(mfrag.getName(), image.getRGB(card.x - all.x + margin, card.y - all.y + margin + card.height / 2) != background);
			}
			assertEquals("the view stays as it was", 0.5, canvas().getZoom(), 0);
		});
	}

	/** Looking around stays possible while a question is being answered. */
	@Test
	public void theMapStaysOnDuringAPause() throws Exception {
		open(new Locale("pt"));
		on(() -> {
			editor.setEditingPaused(true);
			for (String name : Arrays.asList("mapShow", "mapSavePicture", "mapZoomIn", "mapZoomOut", "mapFit")) {
				assertTrue(name, button(name).isEnabled());
			}
			JPopupMenu menu = ((RowTree) editor.getModelTree().getTree()).menuFor(mfrag("Zone_MFrag"));
			assertTrue(in(menu, "mapHide").isEnabled());
			assertFalse(in(menu, "menuDelete").isEnabled());
			editor.setEditingPaused(false);
		});
	}
}
