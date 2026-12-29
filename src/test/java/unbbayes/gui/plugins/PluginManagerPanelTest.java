package unbbayes.gui.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.plugins.PluginListPanel.View;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginShelf.Blocked;
import unbbayes.util.extension.install.Shelf;

/** The plug-in manager without its window: what it shows and what its buttons do, with a server on this computer (#4069). */
public class PluginManagerPanelTest {

	private static final Locale PORTUGUESE = new Locale("pt", "BR");

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private final QuietHost host = new QuietHost();
	private Shelf shelf;
	private PluginManagerPanel panel;

	private void open(Locale language, boolean offline, Blocked blocked) throws Exception {
		File folder = new File(root.getRoot(), "plugins");
		shelf = Shelf.drawn(folder, Drawn.read(), offline, blocked);
		SwingUtilities.invokeAndWait(() -> {
			panel = new PluginManagerPanel(shelf.shelf, language, host);
			panel.setSize(960, 788);
		});
		shelf.check();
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
		assertTrue(name + " is shown", find(name).isVisible());
		shelf.run(() -> ((AbstractButton) find(name)).doClick(0));
		layOut();
	}

	private void press(String key) throws Exception {
		shelf.run(() -> panel.getActionMap().get(key).actionPerformed(new ActionEvent(panel, 0, key)));
	}

	private void type(String text) throws Exception {
		shelf.run(() -> panel.getSearch().setText(text));
		layOut();
	}

	/** @return everything that can be read in the part with this name */
	private String text(String name) {
		return texts((Container) find(name)).trim();
	}

	private static String texts(Container part) {
		StringBuilder all = new StringBuilder(part instanceof FlowText ? ((FlowText) part).getText() : "");
		for (Component each : part.getComponents()) {
			if (each.isVisible()) {
				all.append(each instanceof AbstractButton ? " [" + ((AbstractButton) each).getText() + "]" : each instanceof Container ? " " + texts((Container) each) : "");
			}
		}
		return all.toString().replaceAll(" +", " ");
	}

	/** @return the rows and cards, from the top */
	private List<String> tiles() {
		return Arrays.stream(((Container) find("pluginList")).getComponents()).filter(each -> each instanceof PluginTile).map(Component::getName)
				.collect(Collectors.toList());
	}

	private String box() {
		Component first = ((Container) find("pluginList")).getComponent(0);
		return first instanceof PluginNotice ? texts((Container) first).trim() : null;
	}

	@Test
	public void installedStandsByTheme() throws Exception {
		open(Locale.ENGLISH, false, null);
		assertEquals("4 plug-ins can be updated Metaphor, Learning, MEBN and UMP-ST. Your models don't change. You restart UnBBayes when you are ready. "
				+ "[Update all (4)]", box());
		List<String> tiles = tiles();
		assertEquals(Arrays.asList("card.unbbayes.metaphor", "card.River.flow", "row.unbbayes.learning", "row.unbbayes.learning.incrementalLearning",
				"row.unbbayes.prs.mebn"), tiles.subList(0, 5));
		assertEquals("added by hand comes last", "row.Soil.moisture", tiles.get(tiles.size() - 1));
		assertEquals("18 rows and 2 cards", 20, tiles.size());
		assertEquals("Learning 2.0.0 \u2192 2.1.0 Learns a network from a table of data. [Update]", text("row.unbbayes.learning"));
		assertEquals("UMP-ST 2.0.0 \u2192 2.1.0 Experimental Writes down what a MEBN model is for, before you build it. [Update]", text("row.unbbayes.model.umpst"));
		assertEquals("Metaphor Experimental A simple front for a diagnosis network. 1.3.2 \u2192 2.0.0 "
				+ "Not in use, because it was made for UnBBayes 4. A version for UnBBayes 5 is ready. [Update to 2.0.0]", text("card.unbbayes.metaphor"));
		assertEquals("River.flow Added by hand No description 1.0.2 Not in use, because it was made for UnBBayes 4. You can leave it here or remove it. [Remove]",
				text("card.River.flow"));
		assertEquals("Soil.moisture 1.4.0 Not one of ours, so there is no description.", text("row.Soil.moisture"));
	}

	@Test
	public void moreIsInPortugueseToo() throws Exception {
		open(PORTUGUESE, false, null);
		click("view.MORE");
		assertTrue(box(), box().startsWith("Todos estes são experimentais. São feitos para esta versão do UnBBayes"));
		assertEquals("no label in the row, because the box says it", "Mineração de dados 2.0.0 Prevê uma coluna de uma tabela a partir das outras, com árvores, "
				+ "regras e redes neurais. Atualiza também: Aprendizagem. [Instalar]", text("row.unbbayes.datamining"));
		assertEquals("Redes lógicas de Markov 2.0.0 Regras com pesos, como “amigos de fumantes fumam”. Para calcular, também precisa de um servidor. [Instalar]",
				text("row.unbbayes.prs.mln"));
	}

	/** Every text of both bundles that has an apostrophe or a value comes out right. */
	@Test
	public void everyTextCanBeShown() {
		for (Locale language : new Locale[] { Locale.ENGLISH, PORTUGUESE }) {
			PluginWords words = new PluginWords(language);
			for (Object[] each : new unbbayes.gui.plugins.resources.PluginManagerResources().getContents()) {
				String shown = words.get((String) each[0], "A", "B", "C");
				assertFalse(each[0] + ": " + shown, shown.contains("{") || shown.contains("''"));
			}
		}
	}

	/** Everything stays in its place, while its text and its button change. */
	@Test
	public void updateAllChangesNoPlace() throws Exception {
		open(Locale.ENGLISH, false, null);
		List<String> before = tiles();
		Component row = find("row.unbbayes.prs.mebn");
		shelf.hold("unbbayes.prs.mebn-2.1.0");
		click("noticeButton");
		shelf.await(() -> shelf.get("unbbayes.prs.mebn").getState() == State.DOWNLOADING && shelf.get("unbbayes.prs.mebn").getDone() > 3000000);
		assertEquals("Updating 4 plug-ins 3 are ready. What is already updated is kept if you cancel. [Cancel]", box());
		assertEquals("MEBN 2.0.0 \u2192 2.1.0 Downloading, 4 of 8 MB", text("row.unbbayes.prs.mebn"));
		assertEquals("Updated. It works after the restart. [Undo]", text("card.unbbayes.metaphor").replaceAll(".*2.0.0 ", ""));
		press("escape");
		assertEquals("Esc does nothing during a download", 0, host.closed);
		shelf.letGo();
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertEquals(before, tiles());
		assertSame("the same component, so the focus stays", row, find("row.unbbayes.prs.mebn"));
		assertEquals("Learning 2.0.0 \u2192 2.1.0 Updated. Until the restart, 2.0.0 is in use. [Undo]", text("row.unbbayes.learning"));
		assertNull("nothing more to say", box());
		assertEquals("Restart UnBBayes", ((JButton) find("last")).getText());
		assertFalse("the strip has the whole foot", find("openFolder").isVisible());
		click("last");
		assertEquals(1, host.restarted);
		assertEquals("River.flow 1.0.2, Soil.moisture 1.4.0, unbbayes.learning 2.1.0, unbbayes.metaphor 2.0.0, unbbayes.model.umpst 2.1.0, unbbayes.prs.mebn 2.1.0",
				shelf.restart());
	}

	@Test
	public void installBringsTheUpdateThatItNeeds() throws Exception {
		open(Locale.ENGLISH, false, null);
		click("view.MORE");
		click("button.unbbayes.datamining");
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertEquals("Data mining 2.0.0 Installed. It appears after the restart. Undo also takes back Learning. [Undo]", text("row.unbbayes.datamining"));
		assertNull("it needs no question", host.asked);
		click("view.INSTALLED");
		assertTrue(text("row.unbbayes.learning"), text("row.unbbayes.learning").endsWith("Undo also takes back Data mining. [Undo]"));
		click("button.unbbayes.learning");
		assertEquals(State.CAN_INSTALL, shelf.get("unbbayes.datamining").getState());
		assertEquals("Close", ((JButton) find("last")).getText());
		assertTrue(find("openFolder").isVisible());
	}

	@Test
	public void removeNeedsNoQuestion() throws Exception {
		open(Locale.ENGLISH, false, null);
		click("button.River.flow");
		assertNull(host.asked);
		assertTrue(text("card.River.flow"), text("card.River.flow").endsWith("Goes away at the restart. Its folder is kept, so no file is lost. [Undo]"));
		click("button.River.flow");
		assertTrue(text("card.River.flow").endsWith("[Remove]"));
	}

	private void openSimple(String[] installed, String[] before, String... releases) throws Exception {
		shelf = Shelf.simple(new File(root.getRoot(), "simple"), installed, before, releases);
		SwingUtilities.invokeAndWait(() -> {
			panel = new PluginManagerPanel(shelf.shelf, Locale.ENGLISH, host);
			panel.setSize(960, 788);
		});
		shelf.check();
		layOut();
	}

	/** One that only waits for the restart has no version yet: the question names the one that would have come. */
	@Test
	public void theQuestionNamesTheVersionOfOneThatWaits() throws Exception {
		shelf = Shelf.simple(root.getRoot(), new String[] { "base 2.0.0" }, new String[] { "base, 2.0.0" }, "base, 2.0.0", "base, 3.0.0", "strict, 1.0.0, base 2.0.0");
		shelf.check();
		shelf.run(() -> shelf.shelf.get(java.util.Collections.singletonList(shelf.get("strict"))));
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		String text = new PluginWords(Locale.ENGLISH).ask(shelf.get("base")).text;
		assertTrue(text, text.startsWith("Name of strict 1.0.0 doesn't work with Name of base 3.0.0."));
	}

	/** An update that stops another plug-in is never part of Update all, and it asks. */
	@Test
	public void anUpdateThatStopsAnotherAsks() throws Exception {
		String[] before = { "base, 2.0.0", "strict, 2.0.0, base 2.0.0" };
		openSimple(new String[] { "strict 2.0.0" }, before, "base, 2.0.0", "base, 3.0.0", "strict, 2.0.0, base 2.0.0");
		assertNull("nothing for Update all", box());
		assertEquals("1 newer version isn't installed. See its row.", ((FlowText) find("said")).getText());
		assertTrue(text("row.base"), text("row.base").endsWith("What base does. 3.0.0 would stop Name of strict. [Update]"));
		host.answer = false;
		click("button.base");
		assertEquals("Update Name of base and stop Name of strict?", host.asked.title);
		assertEquals("Name of strict 2.0.0 doesn't work with Name of base 3.0.0. It stops working until there is a new version of it. Your models don't change.",
				host.asked.text);
		assertEquals("Update Name of base", host.asked.yes);
		assertEquals("Cancel changes nothing", State.CAN_UPDATE, shelf.get("base").getState());
		host.answer = true;
		click("button.base");
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		assertEquals(State.UPDATED, shelf.get("base").getState());
	}

	@Test
	public void removingOneThatOthersNeedAsks() throws Exception {
		String[] releases = { "base, 2.0.0", "user, 2.0.0, base 2.0.0", "other, 2.0.0, base 2.0.0" };
		openSimple(new String[] { "user 2.0.0", "other 2.0.0" }, releases, releases);
		PluginWords.Question three = new PluginWords(Locale.ENGLISH).ask(shelf.shelf.getRemovedWith(shelf.get("base")));
		assertEquals("Remove Name of base and 2 others?", three.title);
		assertEquals("Name of other and Name of user need it and can't work without it. Your files stay.", three.text);
		assertEquals("Remove all 3", three.yes);
		shelf.run(() -> shelf.shelf.remove(shelf.get("other")));
		PluginWords.Question two = new PluginWords(PORTUGUESE).ask(shelf.shelf.getRemovedWith(shelf.get("base")));
		assertEquals("Remover também: Nome de user?", two.title);
		assertEquals("Remover os dois", two.yes);
		assertNull("one alone needs no question", new PluginWords(Locale.ENGLISH).ask(shelf.shelf.getRemovedWith(shelf.get("user"))));
	}

	@Test
	public void theSearchLooksInBothViews() throws Exception {
		open(Locale.ENGLISH, false, null);
		type("LEARN");
		assertEquals(Arrays.asList("row.unbbayes.learning", "row.unbbayes.learning.incrementalLearning", "row.unbbayes.learning.mebn"), tiles());
		assertTrue(text("pluginList"), text("pluginList").startsWith("Installed 2 Learning"));
		assertTrue(text("row.unbbayes.learning.mebn"), text("row.unbbayes.learning.mebn").contains("Experimental"));
		assertNull("no box during a search", box());
		click("view.MORE");
		assertEquals("those of the open view come first", "row.unbbayes.learning.mebn", tiles().get(0));
		type("metaphor");
		assertTrue("one that needs attention is a row, with the reason", text("row.unbbayes.metaphor").contains("Not in use, because"));
		type("Quantum");
		assertEquals("No plug-in matches “Quantum”. [Clear search]", text("pluginList"));
		press("escape");
		assertEquals("Esc clears the search first", "", panel.getSearch().getText());
		assertEquals(0, host.closed);
		press("escape");
		assertEquals(1, host.closed);
	}

	/** The list is one stop for the Tab key, and the arrow keys go down the left column and then the right one. */
	@Test
	public void theListIsOneStop() throws Exception {
		open(Locale.ENGLISH, false, null);
		List<String> stops = Arrays.stream(((Container) find("pluginList")).getComponents()).filter(each -> each instanceof PluginTile)
				.filter(Component::isFocusable).map(Component::getName).collect(Collectors.toList());
		assertEquals("a card opens its page, and its button does something else", Arrays.asList("card.unbbayes.metaphor", "card.River.flow", "row.unbbayes.learning"), stops);
		assertTrue(find("button.unbbayes.metaphor").isFocusable());
		assertTrue(find("button.unbbayes.learning").isFocusable());
		assertFalse(find("button.unbbayes.prs.mebn").isFocusable());
		assertTrue(find("view.INSTALLED").isFocusable());
		assertFalse(find("view.MORE").isFocusable());
	}

	/** A screen reader hears the plug-in with each button. */
	@Test
	public void buttonsHaveTheNameOfThePlugin() throws Exception {
		open(Locale.ENGLISH, false, null);
		assertEquals("Update MEBN to 2.1.0", find("button.unbbayes.prs.mebn").getAccessibleContext().getAccessibleName());
		assertEquals("Remove River.flow", find("button.River.flow").getAccessibleContext().getAccessibleName());
		assertEquals("Learning 2.0.0 \u2192 2.1.0. Learns a network from a table of data.", find("row.unbbayes.learning").getAccessibleContext().getAccessibleName());
	}

	@Test
	public void withoutTheInternetNothingIsUpToDate() throws Exception {
		open(Locale.ENGLISH, true, null);
		assertEquals("UnBBayes can't reach the internet. The plug-ins you have keep working. [Try again]", box());
		assertEquals("Learning 2.0.0 Learns a network from a table of data.", text("row.unbbayes.learning"));
		assertTrue("nobody knows whether there is a newer one", text("card.unbbayes.metaphor").endsWith("because it was made for UnBBayes 4. [Details]"));
		assertFalse(texts(panel).contains("up to date"));
	}

	/** @return the rows and cards with a button; each of them has to be off, for this reason */
	private List<String> off(String why) {
		List<String> buttons = new ArrayList<String>();
		for (Component each : ((Container) find("pluginList")).getComponents()) {
			if (each instanceof PluginTile && ((PluginTile) each).getButton().isVisible()) {
				buttons.add(each.getName());
				assertFalse(each.getName(), ((PluginTile) each).getButton().isEnabled());
				assertEquals(each.getName(), why, ((PluginTile) each).getButton().getToolTipText());
			}
		}
		return buttons;
	}

	/** The buttons stay in their places and are off, and every text is as always. */
	@Test
	public void whileAnotherOneIsOpenOnlyReading() throws Exception {
		open(Locale.ENGLISH, false, null);
		List<String> texts = new ArrayList<String>();
		for (String each : tiles()) {
			texts.add(text(each));
		}
		shelf.close();
		root.delete();
		root.create();
		open(Locale.ENGLISH, false, Blocked.ANOTHER_OPEN);
		assertEquals("Another UnBBayes is open. Close it to change plug-ins here.", box());
		assertEquals(Arrays.asList("card.unbbayes.metaphor", "card.River.flow", "row.unbbayes.learning", "row.unbbayes.prs.mebn", "row.unbbayes.model.umpst"),
				off("Another UnBBayes is open. Close it to change plug-ins here."));
		List<String> now = new ArrayList<String>();
		for (String each : tiles()) {
			now.add(text(each));
		}
		assertEquals(texts, now);
		assertTrue("a card without a button that can be used is a stop itself", find("card.River.flow").isFocusable());
		click("view.MORE");
		assertEquals("all of them", tiles(), off("Another UnBBayes is open. Close it to change plug-ins here."));
	}

	@Test
	public void changesThatCantBeReadBlockEverything() throws Exception {
		open(Locale.ENGLISH, false, Blocked.UNREADABLE);
		String why = "The changes that waited can't be read. UnBBayes can put them aside and start again without them. Nothing is deleted. "
				+ "A plug-in may be missing until then.";
		assertEquals(why + " [Put them aside and restart]", box());
		assertEquals(5, off(why).size());
	}

	@Test
	public void withoutTheInternetInstallIsOff() throws Exception {
		open(PORTUGUESE, true, null);
		click("view.MORE");
		assertFalse(tiles().isEmpty());
		assertEquals("all of them", tiles(), off("Precisa da internet"));
	}

	@Test
	public void whoHasNoPluginReadsWhereTheyAre() throws Exception {
		openSimple(new String[0], new String[] { "base, 2.0.0" }, "base, 2.0.0");
		assertEquals("You have no plug-ins yet. Add one under More plug-ins.", text("pluginList"));
		click("view.MORE");
		assertEquals(Arrays.asList("row.base"), tiles());
	}

	@Test
	public void noWayIsntAFactIfNotEverythingWasTried() throws Exception {
		open(Locale.ENGLISH, false, null);
		shelf.run(() -> {
			shelf.findNoWay("unbbayes.prs.mebn");
			panel.update();
		});
		assertTrue(text("row.unbbayes.prs.mebn"), text("row.unbbayes.prs.mebn").endsWith("UnBBayes found no versions that work together. It couldn't try all of them."));
	}

	/** Nothing is cut off or over something else, also in Portuguese. */
	@Test
	public void everyTextHasItsRoom() throws Exception {
		open(PORTUGUESE, false, null);
		for (View view : View.values()) {
			SwingUtilities.invokeAndWait(() -> panel.show(view));
			layOut();
			Container list = (Container) find("pluginList");
			for (Component one : list.getComponents()) {
				for (Component other : list.getComponents()) {
					assertFalse(one.getName() + " and " + other.getName(), one != other && one.getBounds().intersects(other.getBounds()));
				}
				assertTrue(one.getName(), one.getX() >= 0 && one.getX() + one.getWidth() <= list.getWidth());
			}
		}
	}
}
