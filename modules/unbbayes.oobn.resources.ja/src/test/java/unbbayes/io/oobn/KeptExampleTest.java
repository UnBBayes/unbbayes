package unbbayes.io.oobn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.java.plugin.registry.Version;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;
import unbbayes.util.extension.install.KeptFiles;
import unbbayes.util.extension.install.PluginCopy;
import unbbayes.util.extension.install.PluginExchange;
import unbbayes.util.extension.install.PluginFolderLock;
import unbbayes.util.extension.install.WaitingChanges;

/**
 * An example of the OOBN plug-in that somebody changed still opens after the plug-in was removed (#4068). Each class is a file of its own, so
 * UnBBayes has to keep the others too.
 * <p>
 * The test is in this module because it needs the OOBN plug-in and today's core. The module of the plug-in itself is built with a released
 * core, which doesn't have the plug-in manager yet. It can move there when that one is built with Core 5.0 (#1438).
 */
public class KeptExampleTest {

	private static final String EXAMPLE = "examples/oobn/StarTrek/HarmPotentialST4T3.oobn";
	private static final Version CORE = Version.parse("5.0.0");

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	/** @return the names of the classes */
	private static List<String> open(File file) throws Exception {
		IObjectOrientedBayesianNetwork network = (IObjectOrientedBayesianNetwork) DefaultOOBNIO
				.newInstance(ObjectOrientedBayesianNetwork.newInstance("")).load(file);
		return network.getOOBNClassList().stream().map(each -> each.getClassName()).sorted().collect(Collectors.toList());
	}

	private static String sha256(Path file) throws Exception {
		StringBuilder hex = new StringBuilder();
		for (byte each : MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))) {
			hex.append(String.format("%02x", each));
		}
		return hex.toString();
	}

	@Test
	public void aChangedExampleStillOpens() throws Exception {
		File plugins = root.newFolder("plugins");
		File kept = new File(root.getRoot(), "kept");
		// installed as the plug-in manager does it: the folder of the plug-in, and a note with the SHA-256 of each file
		Path plugin = plugins.toPath().resolve("oobn");
		Path examples = new File("../unbbayes.prs.oobn/examples").toPath(); // the tests run in the folder of this module
		try (Stream<Path> all = Files.walk(examples)) {
			for (Path each : all.collect(Collectors.toList())) {
				Path to = plugin.resolve("examples").resolve(examples.relativize(each).toString());
				Files.createDirectories(to.getParent());
				Files.copy(each, to);
			}
		}
		Files.write(plugin.resolve("plugin.xml"), ("<?xml version=\"1.0\"?><!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" "
				+ "\"http://jpf.sourceforge.net/plugin_1_0.dtd\"><plugin id=\"oobn\" version=\"2.0.0\"><requires>"
				+ "<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"5.0.0\"/></requires></plugin>").getBytes(StandardCharsets.UTF_8));
		StringBuilder files = new StringBuilder();
		try (Stream<Path> all = Files.walk(plugin)) {
			for (Path each : all.filter(Files::isRegularFile).collect(Collectors.toList())) {
				files.append(files.length() == 0 ? "" : ", ").append("\"" + plugins.toPath().relativize(each).toString().replace('\\', '/') + "\": \"" + sha256(each) + "\"");
			}
		}
		Files.createDirectories(plugins.toPath().resolve(".installed"));
		Files.write(plugins.toPath().resolve(".installed/oobn.json"), ("{\"format\": 1, \"name\": \"oobn\", \"version\": \"2.0.0\", \"folders\": {\"oobn\": \"oobn\"}, "
				+ "\"files\": {" + files + "}}").getBytes(StandardCharsets.UTF_8));

		List<String> classes = open(plugin.resolve(EXAMPLE).toFile());
		assertEquals("the top class and the three that it is made of", 4, classes.size());
		Files.write(plugin.resolve(EXAMPLE), "\n% my note\n".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
		assertEquals("changed, and it still opens", classes, open(plugin.resolve(EXAMPLE).toFile()));

		WaitingChanges waiting = new WaitingChanges(plugins, Collections.<PluginCopy>emptyList(), CORE);
		waiting.remove(PluginCopy.readUserFolder(plugins).get(0));
		waiting.save();
		List<KeptFiles.Kept> result;
		try (PluginFolderLock lock = PluginFolderLock.open(plugins, 0)) {
			PluginExchange.run(plugins, Collections.<PluginCopy>emptyList(), CORE, lock);
			result = KeptFiles.keep(plugins, kept, lock);
		}
		assertFalse("the plug-in is gone", Files.exists(plugin));
		assertEquals("[oobn-2.0.0 [oobn/" + EXAMPLE + "] in oobn-2.0.0]", result.toString());
		File file = new File(result.get(0).getFolder(), EXAMPLE);
		assertEquals("% my note", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim().replaceAll("(?s).*\n", ""));
		assertEquals(classes, open(file));
	}
}
