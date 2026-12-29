package unbbayes.gui.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import javax.accessibility.AccessibleAction;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.plugins.PluginListPanel.View;
import unbbayes.util.DocsLinks;
import unbbayes.util.extension.install.PluginShelf.Blocked;
import unbbayes.util.extension.install.PluginShelf.Connection;
import unbbayes.util.extension.install.Shelf;

/** Tests the page of a plug-in in the plug-in manager (#4071): what it says in both languages, its buttons, and the way there and back. */
public class PluginPagePanelTest {

	private static final Locale PORTUGUESE = new Locale("pt", "BR");
	private static final String LEARNING = "unbbayes.learning";
	private static final String MLN = "unbbayes.prs.mln";

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private final QuietHost host = new QuietHost();
	private Shelf shelf;
	private PluginManagerPanel panel;

	/** What the pages of the design say, in the form of <code>page.json</code>. */
	static Map<String, JSONObject> texts() throws Exception {
		Map<String, JSONObject> all = new HashMap<String, JSONObject>();
		all.put(LEARNING, new JSONObject("{'goodFor': {'en': ['You have a table.', 'It can also predict.'], 'pt': ['Você tem uma tabela.']},"
				+ "'where': {'item': {'en': 'Learning', 'pt': 'Aprendizagem'}, 'place': {'en': 'in the Tools menu', 'pt': 'no menu Ferramentas'}},"
				+ "'tutorial': {'en': 'docs/tutorials/learning.md', 'pt': 'docs/pt/aprendizagem.md'},"
				+ "'goodToKnow': [{'en': 'The old one was slow.', 'pt': 'A antiga era lenta.', 'upTo': '2.0.0'}],"
				+ "'whatsNew': {'2.1.0': {'en': ['Says how long it will take'], 'pt': ['Diz quanto tempo vai levar']}}}"));
		all.put(MLN, new JSONObject("{'goodFor': {'en': ['You know rules.'], 'pt': ['Você conhece regras.']}, 'reads': ['.mln', '.db'],"
				+ "'experimental': {'en': 'The answers change from run to run.', 'pt': 'As respostas mudam a cada vez.'},"
				+ "'where': {'item': {'en': 'MLN', 'pt': 'MLN'}, 'place': {'en': 'in the Tools menu', 'pt': 'no menu Ferramentas'}},"
				+ "'tutorial': {'en': 'docs/tutorials/mln.md', 'pt': 'docs/pt/mln.md'}, 'goodToKnow': [{'en': 'Only Infer needs the server.', 'pt': 'Só Inferir precisa do servidor.'}],"
				+ "'alsoNeeds': {'what': {'en': 'A PostgreSQL server', 'pt': 'Um servidor PostgreSQL'}, 'beforeInstall': {'en': 'Calculating also needs a server',"
				+ "'pt': 'Para calcular, também precisa de um servidor'}, 'howTo': {'en': 'docs/tutorials/mln.md#the-server', 'pt': 'docs/pt/mln.md#o-servidor-é'}}}"));
		return all;
	}

	static JSONObject shot(int number, String english, String portuguese) throws Exception {
		BufferedImage image = new BufferedImage(584, 378, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.setColor(java.awt.Color.WHITE);
		g.fillRect(0, 0, 584, 378);
		g.setColor(new java.awt.Color(0x2563eb));
		g.fillRoundRect(60 + 90 * number, 60, 200, 80, 20, 20);
		g.setColor(java.awt.Color.DARK_GRAY);
		for (int i = 0; i < 6; i++) {
			g.drawLine(40, 180 + 30 * i, 544, 180 + 30 * i);
		}
		g.dispose();
		return new JSONObject().put("caption", new JSONObject().put("en", english).put("pt", portuguese)).put("file", new JSONObject().put("en", Shelf.picture(image)));
	}

	private void open(Locale language, Map<String, JSONObject> texts, boolean offline, Blocked blocked) throws Exception {
		shelf = Shelf.drawn(new File(root.getRoot(), "plugins"), Drawn.read(), texts, offline, blocked);
		show(language);
	}

	private void show(Locale language) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			panel = new PluginManagerPanel(shelf.shelf, language, host);
			panel.setSize(960, 788);
		});
		shelf.check();
		layOut();
	}

	private void openPage(String id) throws Exception {
		shelf.run(() -> panel.open(shelf.get(id)));
		// a size on the disk is counted on another thread
		shelf.await(() -> !text(panel).contains("\u2026 on this computer") && !text(panel).contains("\u2026 neste computador"));
		layOut();
	}

	@After
	public void close() {
		if (shelf != null) {
			shelf.close();
		}
	}

	private void layOut() throws Exception {
		SwingUtilities.invokeAndWait(() -> PluginManagerPicturesTest.layOut(panel));
	}

	private Component find(String name) {
		return PluginManagerPicturesTest.find(panel, name);
	}

	private void click(String name) throws Exception {
		assertNotNull(name, find(name));
		shelf.run(() -> ((AbstractButton) find(name)).doClick(0));
		layOut();
	}

	private static String text(Container part) {
		StringBuilder all = new StringBuilder(part instanceof FlowText ? ((FlowText) part).getText() : "");
		for (Component each : part.getComponents()) {
			if (each.isVisible()) {
				all.append(each instanceof AbstractButton ? " [" + ((AbstractButton) each).getText() + "]" : " " + text((Container) each));
			}
		}
		return all.toString().replaceAll(" +", " ");
	}

	private String text(String name) {
		return find(name) == null ? null : text((Container) find(name)).trim();
	}

	private String page() {
		return text("pluginPage");
	}

	/** @return the facts, one below the other */
	private String facts() {
		return Arrays.stream(((Container) find("pluginPage")).getComponents()).filter(each -> each.getName() != null && each.getName().matches("fact\\d"))
				.map(each -> ((FlowText) each).getText()).collect(Collectors.joining("\n"));
	}

	private static String button(Component button) {
		return ((AbstractButton) button).getText() + (button.isEnabled() ? "" : " (off: " + ((JComponent) button).getToolTipText() + ")");
	}

	@Test
	public void theWholePage() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		openPage(LEARNING);
		assertEquals("Learning Learns a network from a table of data. Learn from data \u00b7 Comes with UnBBayes [Update to 2.1.0] Version 2.0.0 2.1.0 is ready "
				+ "Size 0.1 MB for the update Where it is Learning in the Tools menu Needs Nothing else Needed by 1 not installed "
				+ "What it is good for You have a table. It can also predict. [Open the tutorial] New in 2.1.0 [All changes] Says how long it will take", page());
		assertEquals("Update Learning to 2.1.0", find("pageMain").getAccessibleContext().getAccessibleName());
		assertNull("it is complete without a picture", find("shot0"));
		assertNull(find("picturesNeed"));
	}

	@Test
	public void theWholePageInPortuguese() throws Exception {
		open(PORTUGUESE, texts(), false, null);
		openPage(LEARNING);
		String page = page();
		assertTrue(page, page.contains("Aprender com dados \u00b7 Vem com o UnBBayes [Atualizar para a 2.1.0] Vers\u00e3o 2.0.0 A 2.1.0 est\u00e1 pronta Tamanho 0,1 MB para atualizar "
				+ "Onde fica Aprendizagem no menu Ferramentas Precisa de Nada mais Usado por 1 n\u00e3o instalado Para que serve"));
		assertTrue(page, page.endsWith("[Abrir o tutorial] Novo na 2.1.0 [Todas as mudan\u00e7as] Diz quanto tempo vai levar"));
	}

	@Test
	public void oneThatNeedsAServer() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		openPage(MLN);
		assertEquals("Kinds of models \u00b7 Experimental", text("pageAbout"));
		assertEquals("Install", button(find("pageMain")));
		assertEquals("Calculating also needs a server", text("pageBelow"));
		assertEquals("Version 2.0.0\nSize 0.1 MB to download\nWhere it will be MLN in the Tools menu\nNeeds A PostgreSQL server\nReads .mln, .db", facts());
		assertTrue(page(), page().contains("Experimental. The answers change from run to run."));
		assertTrue(page(), page().contains("[Open the page to try it] Good to know Only Infer needs the server."));
		click("fact3.button");
		assertEquals(DocsLinks.base() + "tutorials/mln/#the-server", host.browsed.toString());
		click("tutorial");
		assertEquals(DocsLinks.base() + "tutorials/mln/", host.browsed.toString());
		click("allChanges");
		assertEquals("https://github.com/UnBBayes/unbbayes/releases/tag/v1", host.browsed.toString());
	}

	@Test
	public void aHeadingWithAnAccentIsAnAddress() {
		assertEquals(DocsLinks.base() + "pt/mln/#o-servidor-%C3%A9", DocsLinks.page("docs/pt/mln.md#o-servidor-\u00e9").toString());
		assertEquals(DocsLinks.base(), DocsLinks.page("docs/index.md").toString());
		assertNull(DocsLinks.page("https://example.org/x.md"));
		assertNull(DocsLinks.page("docs/../x.md"));
	}

	/** Each published page has addresses that the window can open. */
	@Test
	public void everyTutorialHasAnAddress() throws Exception {
		File[] pages = new File("plugin-pages").listFiles(File::isDirectory);
		assertTrue(pages.length > 20);
		for (File each : pages) {
			JSONObject text = new JSONObject(new String(java.nio.file.Files.readAllBytes(new File(each, "page.json").toPath()), "UTF-8"));
			for (String language : new String[] { "en", "pt" }) {
				String path = text.getJSONObject("tutorial").getString(language);
				assertNotNull(path, DocsLinks.page(path));
			}
		}
	}

	@Test
	public void afterTheClickThePageSaysWhatWaits() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		openPage(LEARNING);
		Component main = find("pageMain");
		click("pageMain");
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		openPage(LEARNING);
		assertEquals("Undo", button(find("pageMain")));
		assertEquals("the same button, so the focus stays", main, find("pageMain"));
		assertTrue(facts(), facts().startsWith("Version 2.0.0 2.1.0 after the restart\nSize 0.1 MB on this computer"));
		assertTrue(page(), page().contains("Updated. Until the restart, 2.0.0 is in use."));
		assertTrue(text(panel), text(panel).contains("Restart to use the changes: 1 updated."));
		click("pageMain");
		assertEquals("Update to 2.1.0", button(find("pageMain")));
	}

	/** Its warning is about versions up to 2.0.0, and the page is about 2.1.0 before the update already. */
	@Test
	public void aWarningEndsWithItsVersion() throws Exception {
		Map<String, JSONObject> texts = texts();
		texts.get(LEARNING).getJSONArray("goodToKnow").getJSONObject(0).put("upTo", "2.1.0");
		open(Locale.ENGLISH, texts, false, null);
		openPage(LEARNING);
		assertTrue(page(), page().contains("Good to know The old one was slow."));
	}

	@Test
	public void theWayBackAndAnOldCopy() throws Exception {
		File folder = new File(root.getRoot(), "plugins");
		Shelf.unzip(folder, LEARNING, "2.1.0", "5.0.0", null);
		Shelf.unzip(folder, LEARNING, "1.15.0", "4.0.0", null);
		open(Locale.ENGLISH, texts(), false, null);
		openPage(LEARNING);
		assertNull("there is nothing to do", find("pageMain"));
		assertEquals("Up to date", text("pageStatus"));
		assertEquals("Go back to 2.0.0", button(find("pageOther")));
		assertEquals("Go back to 2.0.0 of Learning", find("pageOther").getAccessibleContext().getAccessibleName());
		assertTrue(facts(), facts().startsWith("Version 2.1.0 2.0.0 came with UnBBayes\n"));
		assertEquals("1.15.0 is for UnBBayes 4. This UnBBayes doesn't use it. If you remove it, UnBBayes 4 can't use it any more.", text("copy0"));
		assertEquals("Remove 1.15.0", button(find("copy0.button")));
		click("copy0.button");
		assertEquals("1.15.0: goes away at the restart. Your files stay.", text("copy0"));
		assertTrue(text(panel), text(panel).contains("Restart to use the changes: 1 removed."));
		click("copy0.button");
		assertEquals("Remove 1.15.0", button(find("copy0.button")));
		click("pageOther");
		assertTrue(facts(), facts().startsWith("Version 2.1.0 2.0.0 after the restart\n"));
		assertTrue(page(), page().contains("2.0.0 after the restart."));
		assertFalse("the plug-in itself stays", page().contains("Goes away"));
		assertEquals("Undo", button(find("pageMain")));
	}

	@Test
	public void oneAddedByHand() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		openPage("River.flow");
		assertEquals("River.flow Added by hand [Remove] Version 1.0.2 Needs Nothing else Needed by No other plug-in Folder River flow-1.0.2 [Show the folder] "
				+ "Not in use, because it was made for UnBBayes 4. It doesn't name its author. If you know who made it, ask for a version for UnBBayes 5. "
				+ "Until then, leave it here or remove it. "
				+ "This plug-in isn't one of ours, so there is no description. Remove keeps its folder in another place, so no file is lost.", page());
		click("fact3.button");
		assertEquals("River flow-1.0.2", host.opened.getName());
		click("pageMain");
		assertTrue(page(), page().contains("Goes away at the restart. Its folder is kept, so no file is lost."));
		openPage("Soil.moisture");
		assertEquals("in use, so nothing is wrong", "Remove", button(find("pageMain")));
		assertFalse(page(), page().contains("Not in use"));
	}

	@Test
	public void oneAddedByHandThatNamesItsAuthor() throws Exception {
		File folder = new File(root.getRoot(), "plugins");
		Shelf.unzip(folder, "Lake", "1.0.0", "4.0.0", "Ana Lima");
		open(PORTUGUESE, texts(), false, null);
		openPage("Lake");
		assertTrue(page(), page().contains("Fora de uso, porque foi feito para o UnBBayes 4. Pe\u00e7a a Ana Lima uma vers\u00e3o para o UnBBayes 5. "
				+ "At\u00e9 l\u00e1, deixe-o aqui ou remova-o."));
	}

	/** What the internet is needed for is off, and everything else can be read. */
	@Test
	public void withoutTheInternet() throws Exception {
		Map<String, JSONObject> texts = texts();
		texts.get(MLN).put("screenshots", new JSONArray().put(shot(0, "One", "Um")));
		open(Locale.ENGLISH, texts, true, null);
		openPage(MLN);
		shelf.await(() -> find("picturesNeed") != null);
		assertEquals("Install (off: Needs the internet)", button(find("pageMain")));
		assertEquals("Needs the internet", text("pageBelow"));
		assertEquals("Where it will be MLN in the Tools menu\nReads .mln, .db", facts());
		assertEquals("The pictures need the internet.", text("picturesNeed"));
		assertEquals("Try again", button(find("picturesAgain")));
		assertEquals("Open the page to try it (off: Needs the internet)", button(find("tutorial")));
		assertTrue(page(), page().contains("You know rules."));
		assertTrue(text(panel), text(panel).contains("No internet: updates weren't checked"));
		openPage(LEARNING);
		assertNull("nobody knows whether it is up to date", find("pageStatus"));
		assertNull("it has no pictures, and says nothing about them", find("picturesNeed"));
	}

	@Test
	public void threePictures() throws Exception {
		Map<String, JSONObject> texts = texts();
		texts.get(LEARNING).put("screenshots", new JSONArray().put(shot(0, "One", "Um")).put(shot(1, "Two", "Dois")).put(shot(2, "Three", "Tr\u00eas")));
		open(Locale.ENGLISH, texts, false, null);
		shelf.hold(texts.get(LEARNING).getJSONArray("screenshots").getJSONObject(2).getJSONObject("file").getJSONObject("en").getString("sha256"));
		openPage(LEARNING);
		shelf.await(() -> !text("shot0").contains("Loading") && !text("shot1").contains("Loading"));
		layOut();
		assertEquals("Loading the picture\u2026", text("shot2"));
		assertEquals("Three", text("caption2"));
		java.awt.Rectangle place = find("shot2").getBounds();
		assertEquals("all in one line", find("shot0").getY(), place.y);
		assertEquals(find("shot0").getSize(), place.getSize());
		shelf.letGo();
		shelf.await(() -> !text("shot2").contains("Loading"));
		layOut();
		assertEquals("nothing moves", place, find("shot2").getBounds());
	}

	@Test
	public void thePicturesThatAreThereStayWithoutTheInternet() throws Exception {
		Map<String, JSONObject> texts = texts();
		texts.get(LEARNING).put("screenshots", new JSONArray().put(shot(0, "One", "Um")));
		open(PORTUGUESE, texts, false, null);
		openPage(LEARNING);
		shelf.await(() -> !text("shot0").contains("Carregando"));
		shelf.close();
		texts.get(LEARNING).getJSONArray("screenshots").put(shot(1, "Two", "Dois"));
		open(PORTUGUESE, texts, true, null);
		openPage(LEARNING);
		shelf.await(() -> find("picturesNeed") != null && !text("shot0").contains("Carregando"));
		assertEquals("Um", text("caption0"));
		assertNull(find("shot1"));
		assertEquals("As outras imagens precisam da internet.", text("picturesNeed"));
	}

	@Test
	public void whileNothingCanBeChangedThePageSaysWhy() throws Exception {
		open(Locale.ENGLISH, texts(), false, Blocked.ANOTHER_OPEN);
		openPage(LEARNING);
		assertEquals("Update to 2.1.0 (off: Another UnBBayes is open. Close it to change plug-ins here.)", button(find("pageMain")));
		assertTrue(page(), page().contains("Another UnBBayes is open. Close it to change plug-ins here. What it is good for"));
		assertTrue(find("tutorial").isEnabled());
	}

	@Test
	public void whyItFailed() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		openPage(LEARNING);
		shelf.corrupt("learning");
		click("pageMain");
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertEquals("Try again", button(find("pageMain")));
		assertTrue(page(), page().contains("Not updated. The file that arrived isn't the one we published, so it was deleted. You still have 2.0.0. Try again."));
	}

	private void press(String key) throws Exception {
		shelf.run(() -> panel.getActionMap().get(key).actionPerformed(new ActionEvent(panel, 0, key)));
		layOut();
	}

	private int getPlace() {
		return ((JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, find("pluginList"))).getViewport().getViewPosition().y;
	}

	@Test
	public void aClickOnARowOpensItsPageAndEscapeGoesBack() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		JComponent row = (JComponent) find("row.Soil.moisture");
		shelf.run(() -> row.scrollRectToVisible(new java.awt.Rectangle(row.getSize())));
		int before = getPlace();
		assertTrue("it is below what the window shows first", before > 0);
		shelf.run(() -> row.dispatchEvent(new MouseEvent(row, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 1, false, MouseEvent.BUTTON1)));
		layOut();
		assertNotNull(find("pluginPage"));
		assertNull(find("pluginList"));
		assertFalse("the list's views aren't there", find("view.INSTALLED").isVisible());
		assertFalse(find("search").isVisible());
		assertEquals("Installed", ((AbstractButton) find("back")).getText());
		press("escape");
		assertNull(find("pluginPage"));
		assertEquals("at the same place", before, getPlace());
		assertTrue("the Tab key comes to the same row", row.isFocusable());
		assertEquals("Esc didn't close the window", 0, host.closed);
		assertFalse(find("back").isVisible());
		press("escape");
		assertEquals(1, host.closed);
	}

	@Test
	public void theEnterKeyAndAScreenReaderOpenItToo() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		JComponent card = (JComponent) find("card.River.flow");
		Object enter = card.getInputMap().get(javax.swing.KeyStroke.getKeyStroke("ENTER"));
		shelf.run(() -> card.getActionMap().get(enter).actionPerformed(null));
		assertEquals("River.flow", text("pageTitle"));
		click("back");
		AccessibleAction action = find("row.unbbayes.learning").getAccessibleContext().getAccessibleAction();
		assertEquals(1, action.getAccessibleActionCount());
		shelf.run(() -> action.doAccessibleAction(0));
		assertEquals("Learning", text("pageTitle"));
		assertTrue(find("pageTitle").isFocusable());
	}

	@Test
	public void fromASearchItGoesBackToTheSearch() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		shelf.run(() -> panel.show(View.MORE));
		shelf.run(() -> panel.getSearch().setText("learn"));
		openPage("unbbayes.learning.mebn");
		assertEquals("More plug-ins", ((AbstractButton) find("back")).getText());
		press("escape");
		assertEquals("learn", panel.getSearch().getText());
		assertNotNull(find("row.unbbayes.learning.mebn"));
	}

	/** The Tab key goes through the page's buttons, then the foot and the cross, and not through what isn't shown. */
	@Test
	public void theTabKeyOnAPage() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		openPage(MLN);
		assertTrue(panel.isFocusCycleRoot());
		// a component that isn't shown can't get the focus, so the order is read from the page itself
		assertEquals("[pageMain, fact3.button, tutorial, allChanges]", Arrays.stream(((Container) find("pluginPage")).getComponents())
				.filter(each -> each instanceof AbstractButton).map(Component::getName).collect(Collectors.toList()).toString());
	}

	@Test
	public void withoutAListTheVersionIsLeftOut() throws Exception {
		open(Locale.ENGLISH, texts(), false, null);
		shelf.run(() -> shelf.setConnection(Connection.OFFLINE));
		openPage(MLN);
		assertTrue("the list was there before", facts().startsWith("Version 2.0.0"));
	}

	/** What is in the folder that UnBBayes 4 uses too stays there. Remove is off and says why, and an update goes into the own folder. */
	@Test
	public void oneInUseFromTheFolderOfUnBBayes4() throws Exception {
		File one = new File(root.getRoot(), "one");
		Shelf.unzipShared(one, "hand", "1.0.0", "5.0.0");
		Shelf.unzipShared(one, "alone", "1.0.0", "5.0.0");
		shelf = new Shelf.Start(one, new String[0], "alone, 2.0.0").open("alone, 2.0.0");
		show(Locale.ENGLISH);
		openPage("hand");
		assertTrue(page(), page().contains("It is in the folder that UnBBayes 4 uses too: "));
		assertEquals("Remove", ((AbstractButton) find("pageMain")).getText());
		assertFalse("it would do nothing", find("pageMain").isEnabled());
		openPage("alone");
		assertEquals("Update to 2.0.0", ((AbstractButton) find("pageMain")).getText());
		click("pageMain");
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertTrue("the old one stays for UnBBayes 4", shelf.restart().contains("alone 2.0.0"));
		assertTrue(new File(one, "shared/alone-1.0.0/plugin.xml").isFile());
		shelf.close();
		shelf = new Shelf.Start(one, new String[0], "alone, 2.0.0").open("alone, 2.0.0");
		show(PORTUGUESE);
		assertEquals("the new one is in use", "2.0.0", shelf.get("alone").getVersion());
		openPage("hand");
		assertTrue(page(), page().contains("Est\u00e1 na pasta que o UnBBayes 4 tamb\u00e9m usa: "));
	}

	private void openOne(File one, Locale language) throws Exception {
		if (shelf != null) {
			shelf.close();
		}
		shelf = new Shelf.Start(one, new String[0], "alone, 2.0.0").open("alone, 2.0.0");
		show(language);
		openPage("alone");
	}

	/** Update, restart, remove, restart: the old one is still there for UnBBayes 4, and UnBBayes 5 uses it again. The page says so before. */
	@Test
	public void removingTheUpdateOfOneInTheFolderOfUnBBayes4() throws Exception {
		File one = new File(root.getRoot(), "one");
		Shelf.unzipShared(one, "alone", "1.0.0", "5.0.0");
		openOne(one, Locale.ENGLISH);
		click("pageMain");
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertTrue(shelf.restart().contains("alone 2.0.0"));
		openOne(one, Locale.ENGLISH);
		assertEquals("Go back to 1.0.0", button(find("pageOther")));
		assertEquals("An older copy, 1.0.0, is in the folder that UnBBayes 4 uses too. It isn't used here.", text("copy0"));
		click("pageOther");
		assertTrue(page(), page().contains("1.0.0 after the restart, from the folder that UnBBayes 4 uses too."));
		assertFalse(page(), page().contains("Goes away"));
		press("escape");
		assertTrue(text(panel), text(panel).contains("1.0.0 after the restart, from the folder that UnBBayes 4 uses too."));
		shelf.restart();
		openOne(one, Locale.ENGLISH);
		assertEquals("1.0.0", shelf.get("alone").getVersion());
		assertTrue(shelf.get("alone").isInstalled());
		assertNull(shelf.get("alone").getProblem());
	}

	/** The same with one that only UnBBayes 4 can use: it stays there, and UnBBayes 5 doesn't use it. */
	@Test
	public void removingTheUpdateOfOneForUnBBayes4() throws Exception {
		File one = new File(root.getRoot(), "one");
		Shelf.unzipShared(one, "alone", "1.0.0", "4.0.0");
		openOne(one, PORTUGUESE);
		click("pageMain");
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		shelf.restart();
		openOne(one, PORTUGUESE);
		assertEquals("Remover", button(find("pageOther")));
		click("pageOther");
		assertTrue(page(), page().contains("Sai ao reiniciar. A 1.0.0 fica na pasta que o UnBBayes 4 tamb\u00e9m usa, mas n\u00e3o \u00e9 usada aqui."));
		shelf.restart();
		openOne(one, Locale.ENGLISH);
		assertEquals("it is there, with the reason", unbbayes.util.extension.install.PluginEntry.Problem.MADE_FOR_OLDER, shelf.get("alone").getProblem());
	}
}
