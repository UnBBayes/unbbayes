package unbbayes.util.extension.loader;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.java.plugin.ObjectFactory;
import org.java.plugin.registry.PluginRegistry;
import org.junit.Test;

/** Every {@code plugin.xml} of the repository reads the same in our registry as in JPF's. */
public class RepositoryManifestsTest {

	private static List<Path> manifests() throws Exception {
		try (Stream<Path> files = Files.walk(Paths.get("."))) {
			return files.filter(path -> "plugin.xml".equals(String.valueOf(path.getFileName()))
					&& !path.toString().contains(File.separator + "target" + File.separator))
					.sorted().collect(Collectors.toList());
		}
	}

	private static void compare(String what, List<Path> files) throws Exception {
		URL[] urls = new URL[files.size()];
		for (int i = 0; i < urls.length; i++) {
			urls[i] = files.get(i).toUri().toURL();
		}
		PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
		PluginRegistry ours = new OwnPluginRegistry();
		assertEquals(what, jpf.register(urls).keySet(), ours.register(urls).keySet());
		assertEquals(what, RegistryDump.of(jpf), RegistryDump.of(ours));
	}

	/** The plug-ins of the application (the root's {@code plugins} folder and each module's) as one set. */
	@Test
	public void applicationPluginsReadAsInJpf() throws Exception {
		List<Path> installed = manifests().stream()
				.filter(path -> path.toString().matches("\\./(modules/[^/]+/)?plugins/[^/]+/plugin\\.xml"))
				.collect(Collectors.toList());
		assertTrue("found " + installed.size(), installed.size() > 100);
		compare("application", installed);
	}

	/** All the files at once, with their repeated ids: the same ones are taken. */
	@Test
	public void allManifestsTogetherReadAsInJpf() throws Exception {
		List<Path> all = manifests();
		assertTrue("found " + all.size(), all.size() > 150);
		compare("all", all);
	}

	/** Each folder of plug-ins by itself, as a module's build sees it. */
	@Test
	public void eachPluginFolderReadsAsInJpf() throws Exception {
		List<Path> all = manifests();
		for (Path folder : all.stream().map(path -> path.getParent().getParent()).distinct().collect(Collectors.toList())) {
			List<Path> set = new ArrayList<Path>();
			for (Path path : all) {
				if (path.getParent().getParent().equals(folder)) {
					set.add(path);
				}
			}
			compare(folder.toString(), set);
		}
	}
}
