package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Collectors;

import org.java.plugin.registry.PluginRegistry;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * UnBBayes 5 refuses plug-ins made for another major version, and says so once for each plug-in that people can't use (#2395).
 * A 4.x core goes on as before.
 */
public class RefusedPluginTest {

	private static final String CORE = "unbbayes.util.extension.core";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File installed;
	private File users;

	@Before
	public void folders() throws IOException {
		installed = tmp.newFolder();
		users = tmp.newFolder();
	}

	@Test
	public void aPluginMadeForFiveRunsOnFive() throws Exception {
		core("5.1.0");
		plugin(installed, "made.for.five", "2.0.0", core("5.0.0", "compatible"));
		plugin(installed, "made.for.any.five", "2.0.0", core("5.0.0", "greater-or-equal"));
		UnBBayesPluginContextHolder holder = load();
		assertEquals("[]", refusals(holder));
		assertTrue(registry(holder).isPluginDescriptorAvailable("made.for.five"));
		assertTrue(registry(holder).isPluginDescriptorAvailable("made.for.any.five"));
	}

	/** Each way to write an import of a 4.x core, and an import that names no version. */
	@Test
	public void everyImportOfFourIsRefusedByFive() throws Exception {
		core("5.0.0");
		plugin(installed, "a", "1.0.0", core("4.50.0", "compatible"));
		plugin(installed, "b", "1.0.0", core("4.50.0", "greater-or-equal"));
		plugin(installed, "c", "1.0.0", core("4.50.0", "equivalent"));
		plugin(installed, "d", "1.0.0", "<import plugin-id=\"" + CORE + "\" plugin-version=\"4.50.0\"/>");
		plugin(installed, "e", "1.0.0", "<import plugin-id=\"" + CORE + "\"/>");
		UnBBayesPluginContextHolder holder = load();
		List<RefusedPlugin> refused = holder.takeUnshownRefusals();
		assertEquals("abcde", refused.stream().map(RefusedPlugin::getId).collect(Collectors.joining()));
		for (RefusedPlugin each : refused) {
			assertEquals(each.getId(), 4, each.getMadeFor());
			assertFalse(each.getId(), registry(holder).isPluginDescriptorAvailable(each.getId()));
		}
		assertEquals("said once, not again as another problem", 0, holder.takeUnshownPluginProblems().size());
		assertEquals("[]", refusals(holder));
	}

	/** Two plug-ins, of which the second names only the first: its descriptor says nothing about the core. */
	@Test
	public void aPluginThatNamesOnlyAnotherPlugin() throws Exception {
		core("4.55.0");
		plugin(installed, "first", "1.0.0", core("4.50.0", "compatible"));
		plugin(installed, "second", "1.0.0", other("first"));
		UnBBayesPluginContextHolder holder = load();
		assertEquals("[]", refusals(holder));
		assertTrue(registry(holder).isPluginDescriptorAvailable("second"));

		folders();
		core("5.0.0");
		plugin(installed, "first", "2.0.0", core("5.0.0", "compatible"));
		plugin(installed, "second", "1.0.0", other("first"));
		holder = load();
		assertEquals("[second 1.0.0 for 4]", refusals(holder));
		assertTrue("the others start", registry(holder).isPluginDescriptorAvailable("first"));
	}

	/** One made for 5 that needs a refused one: it isn't loaded either, and the message says which one is missing. */
	@Test
	public void whatNeedsARefusedPluginIsNamedWithIt() throws Exception {
		core("5.0.0");
		plugin(installed, "old", "1.0.0", core("4.50.0", "compatible"));
		plugin(installed, "needs.old", "2.0.0", core("5.0.0", "compatible") + other("old"));
		plugin(installed, "needs.both", "3.0.0", core("5.0.0", "compatible") + other("needs.old"));
		plugin(installed, "fine", "1.0.0", core("5.0.0", "compatible"));
		UnBBayesPluginContextHolder holder = load();
		assertEquals("[needs.both 3.0.0 needs needs.old, needs.old 2.0.0 needs old, old 1.0.0 for 4]", refusals(holder));
		assertEquals(0, holder.takeUnshownPluginProblems().size());
		assertTrue(registry(holder).isPluginDescriptorAvailable("fine"));
		assertFalse(registry(holder).isPluginDescriptorAvailable("needs.both"));
	}

	/** A plug-in that needs a refused one and one that isn't installed: the message names the refused one. */
	@Test
	public void theRefusedPluginIsNamedBeforeAMissingOne() throws Exception {
		core("5.0.0");
		plugin(installed, "old", "1.0.0", core("4.50.0", "compatible"));
		plugin(installed, "user", "2.0.0", core("5.0.0", "compatible") + other("not.there") + other("old"));
		UnBBayesPluginContextHolder holder = load();
		assertEquals("[old 1.0.0 for 4, user 2.0.0 needs old]", refusals(holder));
		assertEquals(0, holder.takeUnshownPluginProblems().size());
	}

	/** Row 1 of the table on #2395: the newest copy is in use, so nobody misses the older one. */
	@Test
	public void anOldCopyBesideANewOneIsNotNamed() throws Exception {
		core("5.0.0");
		plugin(installed, "mebn", "2.0.0", core("5.0.0", "compatible"));
		plugin(users, "mebn", "1.24.0", core("4.50.0", "compatible"));
		UnBBayesPluginContextHolder holder = load();
		assertEquals("[]", refusals(holder));
		assertEquals(0, holder.takeUnshownPluginProblems().size());
		assertEquals("2.0.0", registry(holder).getPluginDescriptor("mebn").getVersion().toString());
	}

	/** Row 2: the newest copy can't be used, and an older one takes its place. */
	@Test
	public void theOlderCopyIsUsedWhenTheNewestIsForAnotherMajor() throws Exception {
		core("5.0.0");
		plugin(installed, "mebn", "2.0.0", core("5.0.0", "compatible"));
		plugin(users, "mebn", "3.0.0", core("6.0.0", "compatible"));
		UnBBayesPluginContextHolder holder = load();
		List<RefusedPlugin> refused = holder.takeUnshownRefusals();
		assertEquals("The plug-in mebn (version 3.0.0) was not loaded: it was made for UnBBayes 6, which is newer. Update UnBBayes."
				+ " Version 2.0.0 is used instead.", refused.get(0).toString());
		assertEquals(1, refused.size());
		assertEquals("2.0.0", registry(holder).getPluginDescriptor("mebn").getVersion().toString());
	}

	/** Row 3: no copy can be used. It is named once, with its newest version. */
	@Test
	public void ofTwoOldCopiesTheNewestIsNamed() throws Exception {
		core("5.0.0");
		plugin(installed, "mebn", "1.24.0", core("4.50.0", "compatible"));
		plugin(users, "mebn", "1.26.0", core("4.53.0", "compatible"));
		UnBBayesPluginContextHolder holder = load();
		assertEquals("[mebn 1.26.0 for 4]", refusals(holder));
		assertFalse(registry(holder).isPluginDescriptorAvailable("mebn"));
	}

	/** Reading the plug-ins again names nothing twice, and what fits is loaded then. */
	@Test
	public void aReloadNamesOnlyWhatIsNew() throws Exception {
		core("5.0.0");
		plugin(installed, "old", "1.0.0", core("4.50.0", "compatible"));
		UnBBayesPluginContextHolder holder = load();
		assertEquals("[old 1.0.0 for 4]", refusals(holder));
		plugin(users, "old", "2.0.0", core("5.0.0", "compatible"));
		plugin(users, "other", "1.0.0", core("4.50.0", "compatible"));
		holder.publishPlugins();
		assertEquals("[other 1.0.0 for 4]", refusals(holder));
		assertNotNull(registry(holder).getPluginDescriptor("old"));
	}

	/** The core's folder is replaced while UnBBayes 5 runs: what a reload loads has to fit the core that is running. */
	@Test
	public void aReloadGoesByTheRunningCore() throws Exception {
		for (String onDisk : new String[] {"5.1.0", "6.0.0", "4.55.0", null}) {
			folders();
			core("5.0.0");
			UnBBayesPluginContextHolder holder = load();
			File running = new File(installed, CORE + "-5.0.0");
			assertTrue(new File(running, "plugin.xml").delete() && running.delete());
			if (onDisk != null) {
				write(running, CORE, onDisk, "");
			}
			for (int major = 4; major <= 6; major++) {
				plugin(users, "made.for." + major, "1.0.0", core(major + ".0.0", "compatible"));
			}
			holder.publishPlugins();
			assertEquals("core on the disk: " + onDisk, "[made.for.4 1.0.0 for 4, made.for.6 1.0.0 for 6]", refusals(holder));
			for (int major = 4; major <= 6; major++) {
				assertEquals("core on the disk: " + onDisk + ", made for " + major, major == 5,
						registry(holder).isPluginDescriptorAvailable("made.for." + major));
			}
			holder.getPluginManager().activatePlugin("made.for.5");
		}
	}

	/**
	 * The plug-ins in this repository's own <code>plugins</code> folder come with the core: file formats and the probabilistic node.
	 * Without them UnBBayes opens no file. When the core's major version changes, their descriptors have to name it.
	 */
	@Test
	public void theCoreNeverRefusesThePluginsItComesWith() throws Exception {
		installed = new File("plugins");
		UnBBayesPluginContextHolder holder = load();
		assertTrue(registry(holder).isPluginDescriptorAvailable("unbbayes.io.NetIO"));
		assertEquals("write plugin-version=\"<the core's major>.0.0\" match=\"compatible\" in their plugin.xml", "[]", refusals(holder));
	}

	private void core(String version) throws IOException {
		plugin(installed, CORE, version, "");
	}

	private static String core(String version, String match) {
		return "<import plugin-id=\"" + CORE + "\" plugin-version=\"" + version + "\" match=\"" + match + "\"/>";
	}

	private static String other(String id) {
		return "<import plugin-id=\"" + id + "\"/>";
	}

	/** The refusals in a short form, in the order of their ids. */
	private static String refusals(UnBBayesPluginContextHolder holder) {
		return holder.takeUnshownRefusals().stream().map(each -> {
			assertTrue("one reason each", each.getNeeds() == null ? each.getMadeFor() > 0 : each.getMadeFor() == 0);
			return each.getId() + " " + each.getVersion() + (each.getNeeds() == null ? " for " + each.getMadeFor() : " needs " + each.getNeeds())
					+ (each.getUsedVersion() == null ? "" : " uses " + each.getUsedVersion());
		}).sorted().collect(Collectors.toList()).toString();
	}

	private static PluginRegistry registry(UnBBayesPluginContextHolder holder) {
		return holder.getPluginManager().getRegistry();
	}

	private UnBBayesPluginContextHolder load() throws IOException {
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder();
		holder.setPluginsDirectoryName(installed.getAbsolutePath());
		holder.setUserPluginsDirectory(users);
		holder.publishPlugins();
		return holder;
	}

	private static void plugin(File folder, String id, String version, String imports) throws IOException {
		write(new File(folder, id + "-" + version), id, version, imports);
	}

	private static void write(File dir, String id, String version, String imports) throws IOException {
		assertTrue(dir.mkdirs());
		String xml = "<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"" + id + "\" version=\"" + version + "\">"
				+ (imports.isEmpty() ? "" : "<requires>" + imports + "</requires>") + "</plugin>\n";
		Files.write(new File(dir, "plugin.xml").toPath(), xml.getBytes(StandardCharsets.UTF_8));
	}
}
