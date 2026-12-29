package unbbayes.gui.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.net.URLDecoder;
import java.util.Collections;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginShelf.Blocked;
import unbbayes.util.extension.install.PluginShelf.Connection;
import unbbayes.util.extension.install.Shelf;
import unbbayes.util.extension.install.WaitingChange.Failure;

/**
 * What the plug-in manager says when something is wrong, and what its buttons do then (#4070): one test for each row of the tables in
 * docs/design/plugin-manager.md, and each sentence in both languages. The plug-ins are in real folders, and mostly the real start failed.
 */
public class PluginFailuresTest {

	private static final Locale PORTUGUESE = new Locale("pt", "BR");
	private static final String[] RELEASES = { "base, 1.0.0", "base, 2.0.0", "alone, 1.0.0", "alone, 2.0.0", "fresh, 1.0.0", "user, 1.0.0, base 1.0.0",
			"user, 2.0.0, base 2.0.0" };

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private final QuietHost host = new QuietHost();
	private Shelf shelf;
	private PluginManagerPanel panel;

	@After
	public void close() {
		if (shelf != null) {
			shelf.close();
		}
	}

	private Shelf.Start start(String... installed) throws Exception {
		return new Shelf.Start(new File(root.getRoot(), "one"), installed, RELEASES);
	}

	private void show(Shelf opened, Locale language) throws Exception {
		shelf = opened;
		SwingUtilities.invokeAndWait(() -> {
			panel = new PluginManagerPanel(shelf.shelf, language, host);
			panel.setSize(960, 788);
		});
		shelf.check();
		layOut();
	}

	private void show(Shelf opened) throws Exception {
		show(opened, Locale.ENGLISH);
	}

	private void layOut() throws Exception {
		SwingUtilities.invokeAndWait(() -> PluginManagerPicturesTest.layOut(panel));
	}

	private Component find(String name) {
		return PluginManagerPicturesTest.find(panel, name);
	}

	private void click(String name) throws Exception {
		assertNotNull(name, find(name));
		assertTrue(name + " can be clicked", find(name).isVisible() && find(name).isEnabled());
		shelf.run(() -> ((AbstractButton) find(name)).doClick(0));
		awaitChange();
		layOut();
	}

	/** Waits for the change, and for the check that follows it: until that is over, a row can have no button. */
	private void awaitChange() throws Exception {
		shelf.await(() -> shelf.shelf.getBatch().isEmpty() && shelf.shelf.getConnection() != Connection.CHECKING
				&& shelf.shelf.in(State.CHECKING).isEmpty());
	}

	private static String texts(Container part) {
		StringBuilder all = new StringBuilder(part instanceof FlowText ? ((FlowText) part).getText() : "");
		for (Component each : part.getComponents()) {
			if (each.isVisible()) {
				all.append(each instanceof AbstractButton ? " [" + ((AbstractButton) each).getText() + "]" : each instanceof Container ? " " + texts((Container) each) : "");
			}
		}
		return all.toString().replaceAll(" +", " ").trim();
	}

	private String text(String name) {
		return texts((Container) find(name));
	}

	private String box() {
		Component first = ((Container) find("pluginList")).getComponent(0);
		return first instanceof PluginNotice ? texts((Container) first) : null;
	}

	/** Shows the same in Portuguese. */
	private String boxInPortuguese() throws Exception {
		SwingUtilities.invokeAndWait(() -> panel = new PluginManagerPanel(shelf.shelf, PORTUGUESE, host));
		return box();
	}

	private void assertRow(String name, String end) {
		String row = text("row." + name);
		assertTrue(row, row.endsWith(end));
	}

	// ---- a change that fails at the restart

	@Test
	public void aFileWasInUse() throws Exception {
		show(start("alone 1.0.0").add("alone 2.0.0").start(1).open(RELEASES));
		assertEquals("Name of alone was not updated A file was in use, so you still have 1.0.0. UnBBayes tries again at the next start. [Don't update]", box());
		assertRow("alone", "Not updated. You still have 1.0.0. [Don't update]");
		assertEquals("it needs no restart that the user has to think of", "Close", ((JButton) find("last")).getText());
		assertEquals("Nome de alone n\u00e3o foi atualizado Um arquivo estava em uso, por isso voc\u00ea continua com a 1.0.0. "
				+ "O UnBBayes tenta de novo quando for aberto. [N\u00e3o atualizar]", boxInPortuguese());
	}

	/** After Don't update, the row has its usual button, and the next start has nothing to do. */
	@Test
	public void dontUpdate() throws Exception {
		show(start("alone 1.0.0").add("alone 2.0.0").start(1).open(RELEASES));
		click("button.alone");
		assertRow("alone", "What alone does. [Update]");
		assertEquals("alone 1.0.0", shelf.restart());
	}

	/** Nobody clicks anything: the next start makes it. */
	@Test
	public void itIsTriedAgainAtTheNextStart() throws Exception {
		show(start("alone 1.0.0").add("alone 2.0.0").start(1).open(RELEASES));
		assertEquals("alone 2.0.0", shelf.restart());
	}

	@Test
	public void aNewOneWasNotInstalled() throws Exception {
		show(start("alone 1.0.0").add("fresh 1.0.0").start(1).open(RELEASES));
		assertEquals("Name of fresh was not installed A file was in use. UnBBayes tries again at the next start. [Don't install]", box());
		click("view.MORE");
		assertRow("fresh", "Not installed. A file was in use. UnBBayes tries again at the next start. [Don't install]");
		click("noticeButton");
		assertRow("fresh", "What fresh does. [Install]");
	}

	@Test
	public void oneWasNotRemoved() throws Exception {
		show(start("alone 1.0.0").remove("alone").start(1).open(RELEASES));
		assertEquals("Name of alone was not removed A file was in use, so you still have 1.0.0. UnBBayes tries again at the next start. [Don't remove]", box());
		assertRow("alone", "Not removed. You still have 1.0.0. [Don't remove]");
		assertTrue(boxInPortuguese().startsWith("Nome de alone n\u00e3o foi removido"));
	}

	/** Several of the same kind: their names, and the reason once. */
	@Test
	public void severalWereNotUpdated() throws Exception {
		Shelf.Start start = start("alone 1.0.0", "base 1.0.0").add("alone 2.0.0", "base 2.0.0").start(1);
		show(start.open(RELEASES));
		assertEquals("2 plug-ins were not updated Name of alone and Name of base. A file was in use. UnBBayes tries again at the next start. [Don't update]", box());
		click("noticeButton");
		assertRow("alone", "[Update]");
		assertRow("base", "[Update]");
	}

	/** Several of different kinds, after a start that made others. */
	@Test
	public void changesCouldNotBeMade() throws Exception {
		Shelf.Start start = start("alone 1.0.0").add("fresh 1.0.0", "alone 2.0.0").fail(Failure.IN_USE, "fresh", "alone");
		shelf = start.open(RELEASES);
		shelf.shelf.setChanged(made(3));
		show(shelf);
		assertEquals("2 changes couldn't be made Name of alone and Name of fresh. A file was in use. UnBBayes tries again at the next start. "
				+ "The other 3 changes are made. [Don't make them]", box());
		assertTrue(boxInPortuguese(), box().contains("As outras 3 mudan\u00e7as foram feitas."));
		shelf.shelf.setChanged(made(1));
		assertTrue(boxInPortuguese(), box().contains("A outra mudan\u00e7a foi feita."));
	}

	/** After a start that changed something, the box counts the changes and the row says what happened to its plug-in (#4558). */
	@Test
	public void theRowSaysWhatTheStartDid() throws Exception {
		shelf = start("alone 2.0.0").open(RELEASES);
		shelf.shelf.setChanged(java.util.Collections.singletonMap("alone",
				new unbbayes.util.extension.install.StartMemory.Change("1.0.0", false)));
		PluginWords words = new PluginWords(java.util.Locale.ENGLISH);
		shelf.await(() -> shelf.get("alone").getState() == unbbayes.util.extension.install.PluginEntry.State.NOTHING);
		assertEquals("Updated from 1.0.0.", words.row(shelf.get("alone"), shelf.shelf).text);
		assertEquals("1 plug-in was changed", words.notice(shelf.shelf).text);
	}

	/** A removed plug-in says so and can be installed again; one that is still here from elsewhere doesn't say it was removed (#4558). */
	@Test
	public void aRemovedPluginKeepsItsInstallButton() throws Exception {
		show(start("alone 2.0.0").open(RELEASES));
		shelf.await(() -> shelf.get("fresh").getState() == unbbayes.util.extension.install.PluginEntry.State.CAN_INSTALL);
		java.util.Map<String, unbbayes.util.extension.install.StartMemory.Change> removed = new java.util.HashMap<>();
		removed.put("fresh", new unbbayes.util.extension.install.StartMemory.Change("1.0.0", true));
		removed.put("alone", new unbbayes.util.extension.install.StartMemory.Change("1.0.0", true));
		shelf.shelf.setChanged(removed);
		assertRow("fresh", "Removed. [Install]");
		PluginWords words = new PluginWords(java.util.Locale.ENGLISH);
		assertEquals("Removed.", words.row(shelf.get("fresh"), shelf.shelf).text);
		assertEquals(PluginWords.Action.INSTALL, words.row(shelf.get("fresh"), shelf.shelf).button.action);
		// alone is still here, so its row doesn't say that it was removed
		assertFalse("Removed.".equals(words.row(shelf.get("alone"), shelf.shelf).text));
	}

	/** The row says which files were kept, and a removed plug-in that isn't in the list, such as one added by hand, has its row too (#4558). */
	@Test
	public void theRowShowsTheKeptFiles() throws Exception {
		show(start("alone 2.0.0").open(RELEASES));
		java.util.Map<String, unbbayes.util.extension.install.StartMemory.Change> changed = new java.util.HashMap<>();
		changed.put("alone", new unbbayes.util.extension.install.StartMemory.Change("1.0.0", false, "kept/alone-1.0.0", 2));
		changed.put("mine", new unbbayes.util.extension.install.StartMemory.Change("1.0.0", true, "kept/mine-1.0.0", 0));
		shelf.shelf.setChanged(changed);
		shelf.await(() -> shelf.get("alone").getState() == unbbayes.util.extension.install.PluginEntry.State.NOTHING);
		PluginWords words = new PluginWords(java.util.Locale.ENGLISH);
		assertEquals("2 of your files were kept.", words.row(shelf.get("alone"), shelf.shelf).note);
		assertEquals(PluginWords.Action.SHOW_KEPT, words.row(shelf.get("alone"), shelf.shelf).button.action);
		assertEquals("Removed.", words.row(shelf.get("mine"), shelf.shelf).text);
		assertEquals("Its folder was kept, with your files in it.", words.row(shelf.get("mine"), shelf.shelf).note);
		assertRow("mine", "Removed. Its folder was kept, with your files in it. [Show the files]");
	}

	/** The page keeps <i>Install</i> where the row shows the kept files, and one that isn't in the list has no button (#4558). */
	@Test
	public void aRemovedPluginLosesNoInstallButtonAndGetsNoneThatDoesNothing() throws Exception {
		show(start("alone 2.0.0").open(RELEASES));
		shelf.await(() -> shelf.get("fresh").getState() == unbbayes.util.extension.install.PluginEntry.State.CAN_INSTALL);
		java.util.Map<String, unbbayes.util.extension.install.StartMemory.Change> removed = new java.util.HashMap<>();
		removed.put("fresh", new unbbayes.util.extension.install.StartMemory.Change("1.0.0", true, "kept/fresh-1.0.0", 2));
		removed.put("gone", new unbbayes.util.extension.install.StartMemory.Change("1.0.0", true));
		shelf.shelf.setChanged(removed);
		PluginWords words = new PluginWords(java.util.Locale.ENGLISH);
		assertEquals(PluginWords.Action.SHOW_KEPT, words.row(shelf.get("fresh"), shelf.shelf).button.action);
		assertEquals(PluginWords.Action.INSTALL, new PluginPageWords(words, shelf.get("fresh"), shelf.shelf).main.action);
		assertNull(words.row(shelf.get("gone"), shelf.shelf).button);
		assertNull(new PluginPageWords(words, shelf.get("gone"), shelf.shelf).main);
	}

	@Test
	public void theFolderCouldNotBeWrittenAtTheStart() throws Exception {
		Shelf.Start start = start("alone 1.0.0").add("alone 2.0.0").fail(Failure.NOT_WRITABLE, "alone");
		show(start.open(RELEASES));
		assertEquals("Name of alone was not updated UnBBayes can't write in its plug-ins folder: " + start.getFolder()
				+ ". Check that you may change files there. [Don't update]", box());
	}

	// ---- a change that waited no longer can

	@Test
	public void theDownloadIsNotReady() throws Exception {
		show(start("alone 1.0.0").add("alone 2.0.0").delete("alone 2.0.0").start().open(RELEASES));
		assertEquals("Name of alone was not updated The download isn't ready. [Don't update] [Try again]", box());
		assertRow("alone", "Not updated. The download isn't ready. [Try again]");
		click("button.alone");
		assertEquals(box(), State.UPDATED, shelf.get("alone").getState());
		assertNull(box());
		assertEquals("alone 2.0.0", shelf.restart());
	}

	@Test
	public void tryAgainInTheBoxGetsThoseThatAreNotReady() throws Exception {
		show(start("alone 1.0.0", "base 1.0.0").add("alone 2.0.0", "base 2.0.0").delete("alone 2.0.0").delete("base 2.0.0").start().open(RELEASES));
		assertTrue(box(), box().startsWith("2 plug-ins were not updated Name of alone and Name of base. The download isn't ready."));
		click("noticeButton");
		assertEquals("alone 2.0.0, base 2.0.0", shelf.restart());
	}

	/** Somebody deletes what was downloaded while the window is open. The next change says so. */
	@Test
	public void nothingIsLeftOutInSilence() throws Exception {
		Shelf.Start start = start("alone 1.0.0", "base 1.0.0");
		show(start.open(RELEASES));
		click("button.alone");
		start.delete("alone 2.0.0");
		click("button.base");
		assertEquals(State.UPDATED, shelf.get("base").getState());
		assertEquals("Name of alone was not updated The download isn't ready. [Try again]", box());
	}

	/** One that needs another one, whose download isn't ready. */
	@Test
	public void itNeedsAnotherOne() throws Exception {
		show(start("user 1.0.0").add("user 2.0.0").delete("base 2.0.0").start().open(RELEASES));
		assertEquals("2 plug-ins were not updated Name of base and Name of user. Open a plug-in to see why. [Don't update] [Try again]", box());
		assertRow("base", "Not updated. The download isn't ready. [Try again]");
		assertRow("user", "Not updated. It needs Name of base 2.0.0. [Don't update]");
	}

	@Test
	public void aLaterChangeStopsIt() throws Exception {
		String[] releases = { "base, 2.0.0", "base, 3.0.0", "strict, 1.0.0, base 2.0.0" };
		Shelf.Start start = new Shelf.Start(new File(root.getRoot(), "one"), new String[] { "base 2.0.0" }, releases).add("strict 1.0.0");
		start.addAnyway("base 3.0.0").fail(Failure.NEEDS_ANOTHER, "strict");
		show(start.open(releases));
		assertEquals("Name of strict was not installed Name of base 3.0.0 would stop it. [Don't install]", box());
		assertEquals("Nome de strict n\u00e3o foi instalado Nome de base 3.0.0 faria com que ele parasse de funcionar. [N\u00e3o instalar]", boxInPortuguese());
	}

	@Test
	public void anotherUnBBayesWasStarted() throws Exception {
		String[] releases = { "alone, 1.0.0", "alone@5.1.0, 2.0.0" };
		Shelf.Start start = new Shelf.Start(new File(root.getRoot(), "one"), new String[] { "alone 1.0.0" }, releases).addAnyway("alone 2.0.0").start();
		show(start.open(releases));
		assertEquals("Name of alone was not updated It needs UnBBayes 5.1, and this is 5.0. [Don't update]", box());
		assertRow("alone", "Not updated. It needs UnBBayes 5.1, and this is 5.0. [Don't update]");
		assertTrue(boxInPortuguese(), box().contains("Ele precisa do UnBBayes 5.1, e este \u00e9 o 5.0."));
	}

	// ---- when nothing can be changed

	@Test
	public void anotherOneIsClosed() throws Exception {
		shelf = start("alone 1.0.0").open(RELEASES);
		shelf.close();
		root.delete();
		root.create();
		Shelf.Start start = start("alone 1.0.0");
		shelf = start.open(Blocked.ANOTHER_OPEN, RELEASES);
		show(shelf);
		assertEquals("Another UnBBayes is open. Close it to change plug-ins here.", box());
		assertFalse(find("button.alone").isEnabled());
		start.add("alone 2.0.0"); // the other one has done that
		shelf.setAround(null, false);
		shelf.await(() -> shelf.shelf.getBlocked() == null);
		shelf.run(() -> { }); // until the versions are compared
		assertNull("the box goes away by itself", box());
		assertRow("alone", "Updated. Until the restart, 1.0.0 is in use. [Undo]");
	}

	/** The one that showed the window first can change plug-ins, but its restart has to wait. */
	@Test
	public void theRestartWaitsForTheOther() throws Exception {
		show(start("alone 1.0.0").open(RELEASES));
		shelf.setAround(null, true);
		shelf.await(shelf.shelf::isAnotherOpen);
		click("button.alone");
		assertEquals("Restart to use the changes: 1 updated. Close the other UnBBayes first.", ((FlowText) find("said")).getText());
		assertFalse(find("last").isEnabled());
		assertEquals("Close the other UnBBayes first.", ((JButton) find("last")).getToolTipText());
		shelf.setAround(null, false);
		shelf.await(() -> !shelf.shelf.isAnotherOpen());
		assertTrue(find("last").isEnabled());
		assertEquals("Restart to use the changes: 1 updated.", ((FlowText) find("said")).getText());
	}

	/** The first start after it, and then one more. */
	@Test
	public void theLastStartCouldNotFinish() throws Exception {
		Shelf.Start start = start("base 1.0.0").add("base 2.0.0").start(2);
		show(start.open(RELEASES));
		assertEquals("Restart UnBBayes first. The last start couldn't finish its changes. Name of base may be missing until then. [Restart UnBBayes]", box());
		assertFalse("downloading again doesn't help", texts(panel).contains("Try again"));
		assertEquals("one button for the restart is enough", "Close", ((JButton) find("last")).getText());
		assertEquals("Checked for updates just now", ((FlowText) find("said")).getText());
		click("noticeButton");
		assertEquals(1, host.restarted);
		assertNull(host.before);
		assertTrue(boxInPortuguese(), box().contains("Nome de base pode faltar at\u00e9 l\u00e1."));
		shelf.close();
		start.start(1);
		show(start.open(RELEASES));
		assertEquals("UnBBayes still can't finish its changes. A file in this folder is in use: Close the program that uses it, or restart the computer. "
				+ "Name of base may be missing until then. [" + start.getFolder() + "] [Restart UnBBayes]", inOrder());
		click("noticeLink");
		assertEquals(start.getFolder(), host.opened);
	}

	/** The next start can't finish either while another one is open. */
	@Test
	public void theUnfinishedStartWaitsForTheOther() throws Exception {
		show(start("base 1.0.0").add("base 2.0.0").start(2).open(RELEASES));
		assertTrue(find("noticeButton").isEnabled());
		shelf.setAround(Blocked.UNFINISHED, true);
		shelf.await(shelf.shelf::isAnotherOpen);
		assertFalse(find("noticeButton").isEnabled());
		assertEquals("Close the other UnBBayes first.", ((JButton) find("noticeButton")).getToolTipText());
	}

	/** @return the texts of the box, and then its buttons */
	private String inOrder() {
		Container box = (Container) ((Container) find("pluginList")).getComponent(0);
		StringBuilder texts = new StringBuilder();
		StringBuilder buttons = new StringBuilder();
		for (Component each : box.getComponents()) {
			if (each.isVisible() && each instanceof FlowText) {
				texts.append(((FlowText) each).getText()).append(' ');
			} else if (each.isVisible()) {
				buttons.append('[').append(((JButton) each).getText()).append("] ");
			}
		}
		return (texts + buttons.toString()).trim();
	}

	/** Only the journal is damaged, so the program could still read what waits. It isn't taken for something that a restart does. */
	@Test
	public void whatWaitedCannotBeRead() throws Exception {
		show(start("alone 1.0.0").add("alone 2.0.0").damage("exchange.json").open(RELEASES));
		assertTrue(box(), box().startsWith("The changes that waited can't be read. UnBBayes can put them aside and start again without them."));
		assertEquals("Close", ((JButton) find("last")).getText());
		click("noticeButton");
		assertEquals(1, host.restarted);
		assertNotNull("done after the question about unsaved work", host.before);
		assertTrue(boxInPortuguese(), box().endsWith("Um plug-in pode faltar at\u00e9 l\u00e1. [Deixar de lado e reiniciar]"));
	}

	@Test
	public void theFolderCannotBeWritten() throws Exception {
		Shelf.Start start = start("alone 1.0.0");
		show(start.open(Blocked.NOT_WRITABLE, RELEASES));
		assertEquals("UnBBayes can't write in its plug-ins folder: Check that you may change files there. [" + start.getFolder() + "] [Try again]", inOrder());
		click("noticeButton");
		assertEquals("still so", Blocked.NOT_WRITABLE, shelf.shelf.getBlocked());
		shelf.setAround(null, false);
		click("noticeButton");
		assertNull(box() + shelf.shelf.getBlocked(), shelf.shelf.getBlocked());
		assertTrue(find("button.alone").isEnabled());
	}

	@Test
	public void nobodyCanTellWhoUsesTheFolder() throws Exception {
		Shelf.Start start = start("alone 1.0.0");
		show(start.open(Blocked.NO_LOCKS, RELEASES));
		assertEquals("UnBBayes can't change plug-ins in this folder, because it can't tell whether another UnBBayes uses it:  [" + start.getFolder() + "]", inOrder());
		assertFalse(find("button.alone").isEnabled());
	}

	/** The journal of another start is there when a download begins. */
	@Test
	public void aDownloadMeetsAnUnfinishedStart() throws Exception {
		Shelf.Start start = start("alone 1.0.0");
		show(start.open(RELEASES));
		start.write("exchange.json", "{\"format\": 1, \"done\": false, \"changes\": [], \"moves\": []}");
		click("button.alone");
		assertEquals("Restart UnBBayes first. The last start couldn't finish its changes. [Restart UnBBayes]", box());
	}

	// ---- a download

	@Test
	public void tellUs() throws Exception {
		show(start("alone 1.0.0").open(RELEASES));
		shelf.corrupt("alone-2.0.0");
		click("button.alone");
		assertEquals("Name of alone was not updated The file that arrived isn't the one we published, so it was deleted. You still have 1.0.0. "
				+ "Try again. If it happens again, tell us. [Tell us] [Try again]", box());
		click("noticeSecond");
		String address = URLDecoder.decode(host.browsed.toString(), "UTF-8");
		assertTrue(address, address.startsWith("https://github.com/UnBBayes/unbbayes/issues/new?title="));
		assertTrue(address, address.contains("- `alone` 2.0.0 (installed: 1.0.0)\n"));
		assertTrue(address, address.contains("UnBBayes 5.0\n"));
		assertFalse("nothing about the computer", address.contains(System.getProperty("user.name")) || address.contains(root.getRoot().getPath()));
		shelf.repair();
		click("noticeButton");
		assertEquals(State.UPDATED, shelf.get("alone").getState());
	}

	/** One that only needs the wrong file isn't in the issue: its own file may be right. */
	@Test
	public void tellUsNamesOnlyTheWrongFiles() throws Exception {
		show(start("user 1.0.0").open(RELEASES));
		shelf.corrupt("base-2.0.0");
		click("button.user");
		assertEquals(State.FAILED, shelf.get("user").getState());
		click("noticeSecond");
		String address = URLDecoder.decode(host.browsed.toString(), "UTF-8");
		assertTrue(address, address.contains("- `base` 2.0.0"));
		assertFalse(address, address.contains("`user`"));
	}

	@Test
	public void severalWrongFiles() throws Exception {
		show(start("alone 1.0.0", "base 1.0.0").open(RELEASES));
		shelf.corrupt("-2.0.0");
		click("noticeButton");
		assertEquals("2 plug-ins were not updated Name of alone and Name of base. The files that arrived aren't the ones we published, so they were deleted. "
				+ "Try again. If it happens again, tell us. [Tell us] [Try again]", box());
		click("noticeSecond");
		String address = URLDecoder.decode(host.browsed.toString(), "UTF-8");
		assertTrue(address, address.contains("- `alone` 2.0.0") && address.contains("- `base` 2.0.0"));
	}

	@Test
	public void theFolderIsNotWritableDuringADownload() throws Exception {
		Shelf.Start start = start("alone 1.0.0");
		show(start.open(RELEASES));
		start.write("ready", "a file where a folder should be");
		click("button.alone");
		String text = box();
		assertTrue(text, text.startsWith("Name of alone was not updated UnBBayes couldn't save the plug-in in " + start.getFolder() + ". "));
		assertTrue("the reason in one sentence: " + text, text.matches(".*\\. (A file there may be in use|UnBBayes may not change files there)\\. \\[Try again\\]"));
	}

	/** Another change came in between, and the version that failed doesn't fit any more. */
	@Test
	public void tryAgainTakesTheNewestIfTheOldOneDoesNotFit() throws Exception {
		String[] releases = { "base, 1.0.0", "base, 2.0.0", "strict, 1.0.0, base 1.0.0", "strict, 2.0.0, base 2.0.0" };
		show(new Shelf.Start(new File(root.getRoot(), "one"), new String[] { "base 1.0.0" }, releases).open(releases));
		shelf.run(() -> shelf.failWith("strict", "1.0.0"));
		click("button.base");
		assertEquals("2.0.0", shelf.get("strict").getNewVersion());
		click("view.MORE");
		click("button.strict");
		assertEquals("base 2.0.0, strict 2.0.0", shelf.restart());
	}

	// ---- too old, too new, and two versions

	@Test
	public void theListIsTooNew() throws Exception {
		show(start("alone 1.0.0").open(RELEASES));
		shelf.run(() -> {
			shelf.setConnection(Connection.TOO_NEW);
			panel.update();
		});
		assertEquals("This UnBBayes is too old for the list of plug-ins. Update UnBBayes. [Open the download page]", box());
		click("noticeLink");
		assertEquals("https://unbbayes.org/unbbayes/get-started/downloads/", host.browsed.toString());
	}

	@Test
	public void theNewestNeedsANewerUnBBayes() throws Exception {
		show(start("alone 1.0.0").open("alone, 1.0.0", "alone@5.1.0, 2.0.0"));
		assertRow("alone", "What alone does. 2.0.0 needs UnBBayes 5.1. [Open the download page]");
		click("button.alone");
		assertTrue(host.browsed.toString(), host.browsed.toString().endsWith("/get-started/downloads/"));
	}

	@Test
	public void anOlderCopyIsInUse() throws Exception {
		Shelf.Start start = start("alone 1.0.0").unzip("alone", "3.0.0", "5.1.0").unzip("lonely", "1.0.0", "5.0.0").unzip("lonely", "2.0.0", "5.0.0", "nowhere 1.0.0");
		show(start.open(RELEASES));
		assertTrue(text("card.alone"), text("card.alone").contains("Version 3.0.0 needs UnBBayes 5.1, so 1.0.0 is in use."));
		assertTrue(text("card.lonely"), text("card.lonely").endsWith("Version 2.0.0 needs nowhere, so 1.0.0 is in use. [Remove]"));
		click("button.lonely");
		shelf.restart();
		assertTrue(shelf.restart(), shelf.restart().contains("lonely 1.0.0") && !shelf.restart().contains("lonely 2.0.0"));
	}

	private static final String OLD_PAGE = "{\"format\": 1, \"theme\": \"learn\", \"status\": \"supported\", \"name\": {\"en\": \"Old one\", \"pt\": \"Antigo\"}, "
			+ "\"sentence\": {\"en\": \"What it does.\", \"pt\": \"O que faz.\"}, \"replacedBy\": \"fresh\"}";

	@Test
	public void itBecamePartOfAnotherOne() throws Exception {
		show(start("alone 1.0.0").open(Collections.singletonMap("alone", OLD_PAGE), false, "alone, 1.0.0", "fresh, 1.0.0"));
		assertRow("alone", "Old one is now part of Name of fresh. [Replace]");
		assertEquals("1 plug-in can be updated Old one. Your models don't change. You restart UnBBayes when you are ready. [Update all (1)]", box());
		click("noticeButton");
		assertEquals("fresh 1.0.0", shelf.restart());
	}

	/** If the new one doesn't come, the old one stays. */
	@Test
	public void theOldOneStaysIfTheNewOneFails() throws Exception {
		show(start("alone 1.0.0").open(Collections.singletonMap("alone", OLD_PAGE), false, "alone, 1.0.0", "fresh, 1.0.0"));
		shelf.corrupt("fresh-1.0.0");
		click("button.alone");
		assertTrue(box(), box().startsWith("Name of fresh was not installed"));
		assertRow("alone", "[Replace]");
		shelf.repair();
		click("button.alone");
		shelf.run(() -> shelf.shelf.undo(shelf.get("fresh")));
		assertEquals("Undo of the new one keeps the old one", "alone 1.0.0", shelf.restart());
	}

	/** The new one needs an older version of what is there. A Replace that does nothing would leave the user without a word (review of #4468). */
	@Test
	public void theNewOneDoesNotFit() throws Exception {
		String[] releases = { "base, 1.0.0", "base, 2.0.0", "alone, 1.0.0", "fresh, 1.0.0, base 1.0.0" };
		show(new Shelf.Start(new File(root.getRoot(), "one"), new String[] { "base 2.0.0", "alone 1.0.0" }, releases)
				.open(Collections.singletonMap("alone", OLD_PAGE), false, releases));
		assertRow("alone", "Old one is now part of Name of fresh. UnBBayes found no versions that work together.");
		assertFalse("no button", find("button.alone").isVisible());
		assertEquals("Update all doesn't offer it either", null, box());
	}

	/** The newest one failed, and since then another update took away what it needs: Try again would do nothing (review of #4468). */
	@Test
	public void tryAgainGoesAwayWhenNothingFits() throws Exception {
		String[] releases = { "base, 1.0.0", "base, 2.0.0", "strict, 1.0.0, base 1.0.0" };
		show(new Shelf.Start(new File(root.getRoot(), "one"), new String[] { "base 1.0.0" }, releases).open(releases));
		shelf.run(() -> shelf.failWith("strict", "1.0.0"));
		click("button.base");
		assertEquals(State.NO_WAY, shelf.get("strict").getState());
		assertTrue(String.valueOf(box()), box() == null || !box().contains("strict"));
		click("view.MORE");
		assertRow("strict", "UnBBayes found no versions that work together.");
	}

	/** Two that failed don't fit together. Try again gets the first one, and says why the other one can't come. */
	@Test
	public void tryAllAgainTakesWhatFits() throws Exception {
		String[] releases = { "base, 1.0.0", "base, 2.0.0", "older, 1.0.0, base 1.0.0", "newer, 1.0.0, base 2.0.0" };
		show(new Shelf.Start(new File(root.getRoot(), "one"), new String[] { "base 1.0.0" }, releases).open(releases));
		shelf.run(() -> {
			shelf.failWith("older", "1.0.0");
			shelf.failWith("newer", "1.0.0");
			shelf.shelf.getAgain(java.util.Arrays.asList(shelf.get("older"), shelf.get("newer")));
		});
		awaitChange();
		assertEquals(State.INSTALLED, shelf.get("older").getState());
		assertEquals("base 1.0.0, older 1.0.0", shelf.restart());
	}

	/** The box says that the start couldn't finish, so no row says that it worked (Product designer on #4070). */
	@Test
	public void noRowSaysThatItWorkedAfterAnUnfinishedStart() throws Exception {
		show(start("alone 1.0.0", "base 1.0.0").add("base 2.0.0", "fresh 1.0.0").remove("alone").start(2).open(RELEASES));
		assertTrue(box(), box().contains("couldn't finish"));
		assertTrue(panel.getClass().getName(), texts(panel).contains("The update isn't finished."));
		assertTrue(texts(panel), texts(panel).contains("The removal isn't finished."));
		assertFalse(texts(panel), texts(panel).contains("Updated.") || texts(panel).contains("Goes away"));
		click("view.MORE");
		assertTrue(texts(panel), texts(panel).contains("The installation isn't finished."));
	}

	/** The end of a path says which folder it is. */
	@Test
	public void aLongPathLosesItsMiddle() {
		String path = "/Users/you/Library/Application Support/UnBBayes/5/plugins";
		assertEquals(path, PluginNotice.shorten(path, String::length, path.length()));
		assertEquals("/Users/you/\u2026/5/plugins", PluginNotice.shorten(path, String::length, 24));
		assertEquals("/\u2026/plugins", PluginNotice.shorten(path, String::length, 10));
		assertEquals("\u2026/plugins", PluginNotice.shorten(path, String::length, 9));
		assertEquals("C:\\Users\\\u2026\\5\\plugins", PluginNotice.shorten("C:\\Users\\you\\AppData\\UnBBayes\\5\\plugins", String::length, 22));
	}

	/** Names can be long. The text wraps, so that the question isn't as wide as the screen. */
	@Test
	public void aQuestionIsNotTooWide() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			String text = "Name of strict 1.0.0 doesn't work with Name of base 2.0.0. It stops working until there is a new version of it. Your models don't change.";
			java.awt.Dimension size = PluginManagerWindow.getText(new PluginWords.Question("Update it?", text, "Update")).getPreferredSize();
			assertEquals(PluginSizes.px(420), size.width);
			assertTrue("more than two lines: " + size.height, size.height > PluginSizes.px(40));
		});
	}

	// ---- loading

	/** What the user points at stays where it is when the box comes above it. */
	@Test
	public void theListKeepsItsPlace() throws Exception {
		shelf = Shelf.drawn(new File(root.getRoot(), "drawn"), Drawn.read(), false, null);
		SwingUtilities.invokeAndWait(() -> {
			panel = new PluginManagerPanel(shelf.shelf, Locale.ENGLISH, host);
			panel.setSize(960, 500);
			panel.addNotify(); // as in a window; without it, nothing is laid out before the place is measured
		});
		layOut();
		PluginListPanel list = (PluginListPanel) find("pluginList");
		PluginTile row = (PluginTile) find("row.unbbayes.prs.mebn");
		SwingUtilities.invokeAndWait(() -> list.setAnchor(() -> row));
		int before = row.getY() + list.getY();
		shelf.check();
		assertNotNull("the box is there", box());
		assertTrue("the box moved the row down in the list", row.getY() > before);
		SwingUtilities.invokeAndWait(() -> assertEquals(before, row.getY() + list.getY()));
	}

	/** An icon that was made before the text grew would grow twice, and fill its frame (Product designer on #4070). */
	@Test
	public void thePlainPictureFitsItsFrameAfterTheTextGrew() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				java.awt.Font large = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 26);
				javax.swing.UIManager.put("Label.font", large);
				paintPlain();
				float small = UIScale.getUserScaleFactor();
				UIScale.setZoomFactor(2); // what FlatLaf does when its font grows
				assertTrue(small + " grew", UIScale.getUserScaleFactor() > 1.5f * small);
				int top = paintPlain();
				assertTrue("the piece begins " + top + " pixels below the frame", top >= PluginSizes.px(4));
			} finally {
				UIScale.setZoomFactor(1);
				javax.swing.UIManager.put("Label.font", null); // the theme's own font counts again
			}
		});
	}

	/** @return how far below its frame the puzzle piece begins, in the middle half of the picture */
	private static int paintPlain() {
		PluginPicture picture = new PluginPicture("not.ours", 1);
		java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(picture.getIconWidth(), picture.getIconHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics g = image.getGraphics();
		picture.paintIcon(new javax.swing.JLabel(), g, 0, 0);
		g.dispose();
		int fill = image.getRGB(image.getWidth() / 8, image.getHeight() / 2);
		for (int y = 3; y < image.getHeight(); y++) {
			for (int x = image.getWidth() / 4; x < image.getWidth() * 3 / 4; x++) {
				if (image.getRGB(x, y) != fill) {
					return y;
				}
			}
		}
		return image.getHeight();
	}

	private static java.util.Map<String, unbbayes.util.extension.install.StartMemory.Change> made(int count) {
		java.util.Map<String, unbbayes.util.extension.install.StartMemory.Change> made = new java.util.HashMap<>();
		for (int i = 0; i < count; i++) {
			made.put("changed" + i, new unbbayes.util.extension.install.StartMemory.Change("1.0.0", false));
		}
		return made;
	}
}
