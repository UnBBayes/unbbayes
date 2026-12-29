package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.FontMetrics;
import java.awt.GraphicsEnvironment;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.Point;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import org.junit.After;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.ConfigurationsController;
import unbbayes.controller.MainController;
import unbbayes.gui.ExampleLibrary.Example;

/** The start page of Core 5.0 and what it does in the main window (#2992). */
public class StartPageTest {

	private static final ResourceBundle WORDS = new unbbayes.gui.resources.GuiResources();

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final List<String> done = new ArrayList<String>();
	private final List<StartPage.Recent> files = new ArrayList<StartPage.Recent>();
	private StartPage page;
	private UnBBayesFrame frame;
	private String style;
	private Configurations configurations;

	private final StartPage.Actions actions = new StartPage.Actions() {
		public void newNetwork() {
			done.add("new");
		}

		public void openFile() {
			done.add("open");
		}

		public JPopupMenu otherKinds() {
			done.add("kinds");
			return new JPopupMenu() {
				private static final long serialVersionUID = 1L;

				@Override
				public void show(Component invoker, int x, int y) {
					done.add("shown");
				}
			};
		}

		public List<StartPage.Recent> recentFiles() {
			return files;
		}

		public void openRecent(File file) {
			done.add("recent " + file.getName());
		}

		public void removeRecent(File file) {
			files.removeIf(recent -> recent.getFile().equals(file));
		}

		public void openExample(Example example) {
			done.add("example " + example.getName());
		}

		public void allExamples() {
			done.add("all");
		}

		public void gallery() {
			done.add("gallery");
		}

		public void firstNetwork() {
			done.add("first");
		}

		public void whatsNew() {
			done.add("whatsNew");
		}
	};

	@After
	public void close() throws Throwable {
		if (frame != null) {
			EdtTestSupport.runOnEdt(() -> {
				frame.dispose();
				ConfigurationsController.getInstance().setConfigurations(configurations);
			});
			if (style == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, style);
			}
		}
	}

	private static List<Example> examples(int count) {
		List<Example> examples = new ArrayList<Example>();
		for (int i = 1; i <= count; i++) {
			examples.add(new Example(new File(i + ".net"), "Example " + i, "What is it?", i));
		}
		return examples;
	}

	/** Makes the page, and waits until it knows which files are gone. */
	private void show(List<Example> examples) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			page = new StartPage(examples, actions, WORDS, Locale.ENGLISH);
			page.setSize(1280, 700);
			layOut(page);
		});
		settle();
	}

	private static void settle() throws Throwable {
		for (int i = 0; i < 10; i++) { // the search for the files is in the background
			Thread.sleep(30);
			EdtTestSupport.settle();
		}
	}

	private static void layOut(Container c) {
		c.doLayout();
		for (Component child : c.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private static void collect(Container in, List<Component> into) {
		for (Component c : in.getComponents()) {
			into.add(c);
			if (c instanceof Container) {
				collect((Container) c, into);
			}
		}
	}

	private static PartButton part(Container in, String word) {
		List<Component> all = new ArrayList<Component>();
		collect(in, all);
		for (Component c : all) {
			if (c instanceof PartButton && word.equals(((PartButton) c).getText())) {
				return (PartButton) c;
			}
		}
		return null;
	}

	private static boolean hasLabel(Container in, String key) {
		List<Component> all = new ArrayList<Component>();
		collect(in, all);
		return all.stream().anyMatch(c -> c instanceof JLabel && WORDS.getString(key).equals(((JLabel) c).getText()));
	}

	private void click(String word) throws Throwable {
		EdtTestSupport.runOnEdt(() -> part(page, word).doClick(0));
	}

	/** The line at the bottom is there only while it has something to say, and its link works once (#4558). */
	@Test
	public void theLineAtTheBottomSaysWhatWasChanged() throws Throwable {
		show(examples(2));
		EdtTestSupport.runOnEdt(() -> {
			StatusLine line = (StatusLine) named(page, "startNews");
			assertEquals("nothing to say", WORDS.getString("statusReadyLabel"), line.getText());
			page.setNews("6 plug-ins were changed.", "Show", () -> done.add("show"));
			assertEquals("6 plug-ins were changed.", line.getText());
			((javax.swing.JButton) named(line, "statusAction")).doClick(0);
			assertEquals(WORDS.getString("statusReadyLabel"), line.getText());
			page.setNews("1 plug-in was changed.", "Show", () -> done.add("show"));
			page.setNews(null, "Show", () -> done.add("show"));
			assertEquals(WORDS.getString("statusReadyLabel"), line.getText());
			assertFalse(named(line, "statusAction").isVisible());
		});
		assertEquals(java.util.Collections.singletonList("show"), done);
	}

	private static Component named(Container in, String name) {
		List<Component> all = new ArrayList<Component>();
		collect(in, all);
		return all.stream().filter(c -> name.equals(c.getName())).findFirst().orElse(null);
	}

	@Test
	public void eachPartDoesWhatItSays() throws Throwable {
		files.add(new StartPage.Recent(folder.newFile("mine.net"), System.currentTimeMillis()));
		show(examples(8));
		for (String key : new String[] { "startNewNetwork", "startOpenFile", "startOtherKinds", "startAll", "startFirstNetwork",
				"startWhatsNew" }) {
			click(WORDS.getString(key));
		}
		click("mine.net");
		click("Example 2");
		assertEquals(Arrays.asList("new", "open", "kinds", "shown", "all", "first", "whatsNew", "recent mine.net",
				"example Example 2"), done);
		assertNotNull(part(page, "Example 6"));
		assertNull("only the first six", part(page, "Example 7"));
		assertEquals("What is it? 2 nodes",
				part(page, "Example 2").getAccessibleContext().getAccessibleDescription());
	}

	@Test
	public void withoutRecentFilesThereIsNoSuchPart() throws Throwable {
		show(examples(1));
		assertFalse(hasLabel(page, "startRecent"));
		files.add(new StartPage.Recent(folder.newFile("mine.net"), 0));
		EdtTestSupport.runOnEdt(() -> { // it reads them again each time it comes to the front
			page.setVisible(false);
			page.setVisible(true);
		});
		assertTrue(hasLabel(page, "startRecent"));
		assertEquals("no day when it isn't known", "mine.net",
				part(page, "mine.net").getAccessibleContext().getAccessibleName());
	}

	@Test
	public void withoutExamplesItOffersTheGallery() throws Throwable {
		show(Collections.emptyList());
		assertTrue(hasLabel(page, "exampleNoneTitle"));
		assertNull(part(page, WORDS.getString("startAll")));
		click(WORDS.getString("fileOpenFromGallery"));
		assertEquals(Arrays.asList("gallery"), done);
	}

	@Test
	public void aFileThatIsGoneIsOffAndCanBeRemoved() throws Throwable {
		File gone = new File(folder.getRoot(), "gone.net");
		files.add(new StartPage.Recent(gone, System.currentTimeMillis()));
		files.add(new StartPage.Recent(folder.newFile("here.net"), System.currentTimeMillis()));
		show(examples(1));
		PartButton row = part(page, "gone.net");
		assertFalse(row.isEnabled());
		assertEquals(gone.getPath(), row.getToolTipText());
		assertEquals("gone.net, no longer there", row.getAccessibleContext().getAccessibleName());
		assertTrue(part(page, "here.net").isEnabled());
		assertEquals("here.net, Today", part(page, "here.net").getAccessibleContext().getAccessibleName());
		PartButton remove = part(page, WORDS.getString("startRemove"));
		assertTrue(remove.isVisible());
		assertEquals("Remove gone.net from the list", remove.getAccessibleContext().getAccessibleName());
		EdtTestSupport.runOnEdt(() -> remove.doClick(0));
		assertNull(part(page, "gone.net"));
		assertNotNull(part(page, "here.net"));
	}

	/** Beside each other in a wide window, below in a narrow one; nothing is cut or lies over something else. */
	@Test
	public void thePartsFitTheWindow() throws Throwable {
		for (int i = 0; i < 7; i++) {
			files.add(new StartPage.Recent(folder.newFile("a file with a name that is much too long for its row " + i + ".net"), 1));
		}
		show(examples(6));
		for (int width : new int[] { 1600, 1280, 820, 500, 360 }) {
			EdtTestSupport.runOnEdt(() -> {
				page.setSize(width, 700);
				layOut(page);
				layOut(page); // the scroll bar can come and take some of the width
				List<Component> all = new ArrayList<Component>();
				collect(page, all);
				List<Component> parts = new ArrayList<Component>();
				for (Component c : all) {
					if ((c instanceof PartButton || c instanceof JLabel) && c.isVisible()) {
						parts.add(c);
					}
				}
				Component one = part(page, "Example 1"), start = part(page, WORDS.getString("startNewNetwork"));
				assertEquals(width + "", width >= 820, one.getX() > start.getX() + start.getWidth());
				for (Component a : parts) {
					assertTrue(width + ": " + a, a.getX() >= 0 && a.getX() + a.getWidth() <= a.getParent().getWidth()
							&& a.getY() + a.getHeight() <= a.getParent().getHeight());
					for (Component b : parts) {
						assertTrue(width + ": " + a + " over " + b, a == b || !a.getBounds().intersects(b.getBounds()));
					}
				}
			});
		}
		int rows = 0;
		List<Component> all = new ArrayList<Component>();
		collect(page, all);
		for (Component c : all) {
			rows += c instanceof PartButton && ((PartButton) c).getText().startsWith("a file") ? 1 : 0;
		}
		assertEquals(StartPage.RECENT, rows);
	}

	/** On macOS the words were drawn wider than they were measured, so they began left of the headings. */
	@Test
	public void linksBeginWhereTheirColumnDoes() throws Throwable {
		Assume.assumeFalse("needs fonts of a display", GraphicsEnvironment.isHeadless());
		javax.swing.LookAndFeel before = javax.swing.UIManager.getLookAndFeel();
		EdtTestSupport.runOnEdt(() -> {
			try {
				com.formdev.flatlaf.FlatLightLaf.setup();
				PartButton link = new StartPage.Link("Your first network, in 10 minutes", javax.accessibility.AccessibleRole.HYPERLINK, () -> { });
				link.setSize(link.getPreferredSize());
				java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(link.getWidth(), link.getHeight(),
						java.awt.image.BufferedImage.TYPE_INT_ARGB);
				link.paint(image.createGraphics());
				int first = 0;
				while (isEmpty(image, first)) {
					first++;
				}
				int last = image.getWidth() - 1;
				while (isEmpty(image, last)) {
					last--;
				}
				int side = com.formdev.flatlaf.util.UIScale.scale(StartPage.Link.SIDE);
				assertEquals(side, first, 2);
				assertEquals(side, image.getWidth() - 1 - last, 2);
			} finally {
				try {
					javax.swing.UIManager.setLookAndFeel(before);
				} catch (javax.swing.UnsupportedLookAndFeelException e) {
					throw new IllegalStateException(e);
				}
			}
		});
	}

	private static boolean isEmpty(java.awt.image.BufferedImage image, int x) {
		for (int y = 0; y < image.getHeight(); y++) {
			if (image.getRGB(x, y) >>> 24 > 60) {
				return false;
			}
		}
		return true;
	}

	@Test
	public void theDayIsShort() {
		LocalDate today = LocalDate.of(2027, 1, 1);
		long noon = today.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), day = 24L * 60 * 60 * 1000;
		ResourceBundle pt = new unbbayes.gui.resources.GuiResources_pt();
		Locale brazil = new Locale("pt", "BR");
		assertEquals("Today", StartPage.day(noon, today, ZoneOffset.UTC, WORDS, Locale.ENGLISH));
		assertEquals("Today", StartPage.day(noon + 5 * day, today, ZoneOffset.UTC, WORDS, Locale.ENGLISH));
		assertEquals("Ontem", StartPage.day(noon - day, today, ZoneOffset.UTC, pt, brazil));
		assertEquals("Dec 18, 2026", StartPage.day(noon - 14 * day, today, ZoneOffset.UTC, WORDS, Locale.ENGLISH));
		assertEquals("18 dez 2026", StartPage.day(noon - 14 * day, today, ZoneOffset.UTC, pt, brazil));
		assertEquals("Jan 1", StartPage.day(noon, today.plusDays(9), ZoneOffset.UTC, WORDS, Locale.ENGLISH));
		assertEquals("", StartPage.day(0, today, ZoneOffset.UTC, WORDS, Locale.ENGLISH));
	}

	@Test
	public void longTextsWrapAndLongNamesAreCutInTheMiddle() {
		JLabel label = new JLabel();
		FontMetrics metrics = label.getFontMetrics(PartButton.font(0, 12));
		String text = "Which heart defect explains the findings?";
		List<String> lines = StartPage.wrap(metrics, text, metrics.stringWidth(text) / 2);
		assertTrue(lines.size() > 1);
		assertEquals(text, String.join(" ", lines));
		assertEquals(Collections.singletonList(text), StartPage.wrap(metrics, text, metrics.stringWidth(text)));
		String cut = StartPage.cut(metrics, "a-model-with-a-long-name-version-2.net", metrics.stringWidth("a-model-with-a-long"));
		assertTrue(cut, cut.startsWith("a-mod") && cut.contains("\u2026") && cut.endsWith("2.net"));
		assertEquals("a.net", StartPage.cut(metrics, "a.net", 500));
	}

	/** The days are kept with the settings, and settings of an earlier version have none. */
	@Test
	public void theSettingsKnowWhenAFileWasOpened() throws Exception {
		Configurations settings = new Configurations();
		settings.getPreviewOpenFiles().add("old.net"); // as an earlier version left it
		assertEquals(0, settings.getPreviewOpenedAt("old.net"));
		long before = System.currentTimeMillis();
		settings.addPreviewFile("new.net");
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		new ObjectOutputStream(bytes).writeObject(settings);
		Configurations read = (Configurations) new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
		assertTrue(read.getPreviewOpenedAt("new.net") >= before);
		assertEquals(0, read.getPreviewOpenedAt("old.net"));
		assertEquals(Arrays.asList("old.net", "new.net"), read.getPreviewOpenFiles());
	}

	/** The file that was added first may be the one that somebody works on every day. */
	@Test
	public void theFileOpenedLongestAgoLeavesTheList() {
		Configurations settings = new Configurations();
		for (int i = 0; i < 10; i++) {
			settings.addPreviewFile(i + ".net");
		}
		settings.addPreviewFile("0.net");
		assertEquals("no file is there twice", 10, settings.getPreviewOpenFiles().size());
		settings.addPreviewFile("new.net");
		assertEquals(Arrays.asList("2.net", "3.net", "4.net", "5.net", "6.net", "7.net", "8.net", "9.net", "0.net", "new.net"),
				settings.getPreviewOpenFiles());
		assertEquals(0, settings.getPreviewOpenedAt("1.net"));
		assertTrue(settings.getPreviewOpenedAt("0.net") > 0);
	}

	/** An example isn't a recent file. With a full list, it pushed one out for a moment, which came back without its day. */
	@Test
	public void whatIsNoRecentFileLeavesTheDays() {
		Configurations settings = new Configurations();
		for (int i = 0; i < 10; i++) {
			settings.addPreviewFile(i + ".net");
		}
		List<String> before = new ArrayList<String>(settings.getPreviewOpenFiles());
		long day = settings.getPreviewOpenedAt("0.net");
		Runnable recentFiles = settings.rememberPreviewFiles();
		settings.addPreviewFile("example.net");
		recentFiles.run();
		assertEquals(before, settings.getPreviewOpenFiles());
		assertEquals(day, settings.getPreviewOpenedAt("0.net"));
		assertEquals(0, settings.getPreviewOpenedAt("example.net"));
	}

	// ---- in the main window

	private void openFrame(String window) throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		style = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, window);
		EdtTestSupport.runOnEdt(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			configurations = ConfigurationsController.getInstance().getConfigurations();
			ConfigurationsController.getInstance().setConfigurations(new Configurations());
		});
		EdtTestSupport.settle();
	}

	private <T extends Component> T find(Class<T> type) {
		List<Component> all = new ArrayList<Component>();
		collect(frame.getContentPane(), all);
		return all.stream().filter(type::isInstance).map(type::cast).findFirst().orElse(null);
	}

	private static File asia() throws Exception {
		return new File(StartPageTest.class.getResource("/testCases/asia.net").toURI());
	}

	@Test
	public void savingActsOnNothingWhileTheStartPageShows() throws Throwable {
		openFrame("new");
		assertNull(find(StartArea.class));
		WindowTabs tabs = find(WindowTabs.class);
		StartPage start = find(StartPage.class);
		assertTrue(tabs.isStartShown());
		StartPage.Actions does = frame.new StartActions();
		EdtTestSupport.runOnEdt(() -> does.openRecent(asia()));
		EdtTestSupport.settle();
		assertFalse(tabs.isStartShown());
		assertNotNull(frame.getSelectedWindow());
		assertEquals(asia(), does.recentFiles().get(0).getFile());
		assertTrue(does.recentFiles().get(0).getOpenedAt() > 0);
		EdtTestSupport.runOnEdt(tabs::showStart);
		EdtTestSupport.settle();
		assertNull(frame.getSelectedWindow());
		assertNotNull(part(start, "asia.net"));
		EdtTestSupport.runOnEdt(() -> {
			frame.saveSelectedWindow(false); // would ask for a place, or write the file
			does.removeRecent(asia());
			assertTrue(does.recentFiles().isEmpty());
			JPopupMenu kinds = does.otherKinds();
			JMenuItem more = (JMenuItem) kinds.getComponent(kinds.getComponentCount() - 1);
			assertEquals(GraphPane.text("startMorePlugIns"), more.getText());
		});
	}

	/** The manager itself goes online, so another stands in its place. */
	@Test
	public void morePluginsOpensThePluginManagerAtThatView() throws Throwable {
		openFrame("new");
		List<Boolean> opened = new ArrayList<Boolean>();
		EdtTestSupport.runOnEdt(() -> {
			frame.pluginManager = opened::add;
			JPopupMenu kinds = frame.new StartActions().otherKinds();
			((JMenuItem) kinds.getComponent(kinds.getComponentCount() - 1)).doClick(0);
			menuItem(frame.getJMenuBar(), "managePlugins").doClick(0);
		});
		assertEquals("the start page at More plug-ins, the menu at Installed", Arrays.asList(true, false), opened);
	}

	private static JMenuItem menuItem(javax.swing.MenuElement in, String name) {
		if (name.equals(in.getComponent().getName())) {
			return (JMenuItem) in;
		}
		for (javax.swing.MenuElement each : in.getSubElements()) {
			JMenuItem found = menuItem(each, name);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void anExampleOpensAsACopyInATabOfItsOwn() throws Throwable {
		openFrame("new");
		StartPage.Actions does = frame.new StartActions();
		EdtTestSupport.runOnEdt(() -> does.openExample(new Example(asia(), "Chest clinic", "?")));
		EdtTestSupport.settle();
		NetworkWindow window = (NetworkWindow) frame.getSelectedWindow();
		assertNull(window.getFile());
		assertTrue(window.getTitle(), window.getTitle().startsWith("Chest clinic"));
		assertTrue(does.recentFiles().isEmpty());
	}

	@Test
	public void aDroppedFileOpensInANewTabAndTextIsLeftAlone() throws Throwable {
		openFrame("new");
		assertNotNull(frame.getDropTarget());
		drop(new java.awt.datatransfer.StringSelection("some text"), false);
		assertNull(frame.getSelectedWindow());
		File file = asia();
		drop(filesWith(file), true);
		assertEquals(file, ((NetworkWindow) frame.getSelectedWindow()).getFile());
		assertFalse(frame.getGlassPane().isVisible());
	}

	/** The window takes no other input then either. */
	@Test
	public void nothingOpensWhileADialogWaits() throws Throwable {
		openFrame("new");
		javax.swing.JDialog[] dialog = new javax.swing.JDialog[1];
		EdtTestSupport.runOnEdt(() -> {
			dialog[0] = new javax.swing.JDialog(frame, "", true);
			dialog[0].setSize(80, 60);
			javax.swing.SwingUtilities.invokeLater(() -> dialog[0].setVisible(true)); // it blocks there, not here
		});
		EdtTestSupport.settle();
		try {
			assertTrue(dialog[0].isShowing());
			drop(filesWith(asia()), false);
			assertNull(frame.getSelectedWindow());
		} finally {
			EdtTestSupport.runOnEdt(() -> dialog[0].dispose());
		}
	}

	private static Transferable filesWith(File file) {
		return new Transferable() {
			public DataFlavor[] getTransferDataFlavors() {
				return new DataFlavor[] { DataFlavor.javaFileListFlavor };
			}

			public boolean isDataFlavorSupported(DataFlavor flavor) {
				return DataFlavor.javaFileListFlavor.equals(flavor);
			}

			public Object getTransferData(DataFlavor flavor) {
				return Collections.singletonList(file);
			}
		};
	}

	private void drop(Transferable what, boolean taken) throws Throwable {
		List<Boolean> accepted = new ArrayList<Boolean>();
		EdtTestSupport.runOnEdt(() -> {
			DropTarget target = frame.getGlassPane().getDropTarget();
			frame.getGlassPane().setVisible(true);
			target.drop(new DropTargetDropEvent(target.getDropTargetContext(), new Point(5, 5), DnDConstants.ACTION_COPY,
					DnDConstants.ACTION_COPY) {
				private static final long serialVersionUID = 1L;

				@Override
				public boolean isDataFlavorSupported(DataFlavor flavor) {
					return what.isDataFlavorSupported(flavor);
				}

				@Override
				public Transferable getTransferable() {
					return what;
				}

				@Override
				public void acceptDrop(int action) {
					accepted.add(true);
				}

				@Override
				public void rejectDrop() {
					accepted.add(false);
				}

				@Override
				public void dropComplete(boolean success) {
					assertTrue(success);
				}
			});
		});
		EdtTestSupport.settle();
		assertEquals(Collections.singletonList(taken), accepted);
	}

	@Test
	public void withoutTheSettingTheStartAreaStays() throws Throwable {
		openFrame("classic");
		assertNull(find(StartPage.class));
		assertNotNull(find(StartArea.class));
		assertNull(frame.getDropTarget());
	}

	/** A card keeps room for a picture if its row has one (#4513), and says the same to a screen reader. */
	@Test
	public void aPictureMakesItsRowHigher() throws Throwable {
		ExamplePicture picture = ExamplePicture.of(new org.json.JSONObject("{\"nodes\": [[1, 1, \"c\"]], \"arcs\": []}"));
		List<Example> examples = examples(6);
		examples.set(1, new Example(new File("2.net"), "Example 2", "What is it?", 2, picture));
		EdtTestSupport.runOnEdt(() -> {
			page = new StartPage(examples, actions, WORDS, Locale.ENGLISH);
			page.setSize(1200, 900);
			for (java.awt.Component part : new java.awt.Component[] {page, page.getComponent(0)}) {
				part.doLayout();
				part.validate();
			}
			javax.swing.JScrollPane scroll = (javax.swing.JScrollPane) page.getComponent(0);
			scroll.doLayout();
			scroll.getViewport().doLayout();
			((java.awt.Container) scroll.getViewport().getView()).doLayout();
			Component first = null, second = null, fourth = null;
			for (Component part : ((java.awt.Container) scroll.getViewport().getView()).getComponents()) {
				String name = part.getAccessibleContext().getAccessibleName();
				first = "Example 1".equals(name) ? part : first;
				second = "Example 2".equals(name) ? part : second;
				fourth = "Example 4".equals(name) ? part : fourth;
			}
			assertEquals(first.getHeight(), second.getHeight());
			assertTrue("the row without a picture stays low", first.getHeight() > fourth.getHeight() + 150);
			assertEquals("What is it? 2 nodes", second.getAccessibleContext().getAccessibleDescription());
		});
	}

}
