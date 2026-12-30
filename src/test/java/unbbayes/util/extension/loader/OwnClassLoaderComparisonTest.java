package unbbayes.util.extension.loader;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.java.plugin.ObjectFactory;
import org.java.plugin.PluginClassLoader;
import org.java.plugin.PluginManager;
import org.java.plugin.PluginManager.PluginLocation;
import org.java.plugin.standard.StandardPathResolver;
import org.java.plugin.standard.StandardPluginLocation;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The same small plug-ins, as folders and as ZIPs, loaded by JPF and by our loader: classes, resources, native libraries
 * and starts give the same answers (#2395).
 */
public class OwnClassLoaderComparisonTest {

	@ClassRule
	public static TemporaryFolder tmp = new TemporaryFolder();

	private static final String EXPORT = "<export prefix=\"*\"/>";

	private static File folders;
	private static File zips;

	/**
	 * {@code t.user} imports {@code t.b} and {@code t.a}, in that order, and {@code t.hidden}. {@code t.a} imports
	 * {@code t.deep}.
	 */
	@BeforeClass
	public static void makePlugins() throws IOException {
		folders = tmp.newFolder("folders");
		zips = tmp.newFolder("zips");

		File a = plugin("t.a", "<requires><import plugin-id=\"t.deep\"/></requires>"
				+ library("code", "code", "classes/", true) + library("res", "resources", "res/", true), "");
		classes(new File(a, "classes"), "t.a", "shared.Same", "shared.Masked", "shared.OnlyA",
				"shared.Twice");
		TinyPlugins.write(new File(a, "classes/both.txt"), "a code");
		TinyPlugins.write(new File(a, "res/both.txt"), "a resources");
		TinyPlugins.write(new File(a, "res/only.txt"), "a resources");
		TinyPlugins.write(new File(a, "res/secret.txt"), "a's, after the hidden one");

		File b = plugin("t.b", library("code", "code", "classes/", true), "");
		classes(new File(b, "classes"), "t.b", "shared.Same", "shared.OnlyB");
		TinyPlugins.write(new File(b, "classes/both.txt"), "b code");

		File hidden = plugin("t.hidden", library("mine", "code", "private/", false)
				+ library("res", "resources", "privateres/", false), "");
		classes(new File(hidden, "private"), "t.hidden", "shared.Secret", "shared.Masked");
		TinyPlugins.write(new File(hidden, "private/secret.txt"), "hidden");
		TinyPlugins.write(new File(hidden, "privateres/secret.txt"), "hidden resources");
		TinyPlugins.write(new File(hidden, "privateres/native/x.txt"), "x");

		File deep = plugin("t.deep", library("code", "code", "classes/", true), "");
		classes(new File(deep, "classes"), "t.deep", "shared.Deep");

		File user = plugin("t.user", "<requires><import plugin-id=\"t.b\"/><import plugin-id=\"t.a\"/>"
				+ "<import plugin-id=\"t.hidden\"/></requires>" + library("code", "code", "classes/", true)
				+ library("jar", "code", "lib/in.jar", true) + library("natives", "resources", "native/", true), "");
		classes(new File(user, "classes"), "t.user", "shared.Twice");
		File inside = tmp.newFolder("inside");
		classes(inside, "a jar", "shared.InJar");
		TinyPlugins.pack(inside, new File(user, "lib/in.jar"));
		TinyPlugins.write(new File(user, "native/" + System.mapLibraryName("tiny")), "not really a library");

		File broken = plugin("t.broken", library("code", "code", "classes/", true), " class=\"broken.Start\"");
		Map<String, String> source = new LinkedHashMap<String, String>();
		source.put("broken.Start", "package broken; public class Start extends org.java.plugin.Plugin {"
				+ " protected void doStart() { throw new IllegalStateException(\"no\"); } protected void doStop() {} }");
		TinyPlugins.compile(new File(broken, "classes"), source);
		plugin("t.needs.broken", "<requires><import plugin-id=\"t.broken\"/></requires>", "");
		File missing = plugin("t.missing.class", library("code", "code", "classes/", true), " class=\"not.There\"");
		new File(missing, "classes").mkdirs();

		for (File each : folders.listFiles()) {
			TinyPlugins.pack(each, new File(zips, each.getName() + ".zip"));
		}
	}

	private static String library(String id, String type, String path, boolean exported) {
		return "<library id=\"" + id + "\" type=\"" + type + "\" path=\"" + path + "\">" + (exported ? EXPORT : "")
				+ "</library>";
	}

	/** {@code body}: its imports, if any, then its libraries. */
	private static File plugin(String id, String body, String attributes) throws IOException {
		File folder = new File(folders, id);
		int from = body.startsWith("<requires>") ? body.indexOf("</requires>") + "</requires>".length() : 0;
		String libraries = body.substring(from);
		TinyPlugins.write(new File(folder, "plugin.xml"), Manifests.DOCTYPE + "<plugin id=\"" + id + "\" version=\"1.0.0\""
				+ attributes + ">" + body.substring(0, from)
				+ (libraries.isEmpty() ? "" : "<runtime>" + libraries + "</runtime>") + "</plugin>\n");
		return folder;
	}

	private static void classes(File folder, String answer, String... names) throws IOException {
		Map<String, String> sources = new LinkedHashMap<String, String>();
		for (String name : names) {
			sources.put(name, TinyPlugins.answering(name, answer));
		}
		TinyPlugins.compile(folder, sources);
	}

	private static PluginManager publish(boolean own, File folder) throws Exception {
		PluginManager manager = own ? new OwnPluginManager(new OwnPluginRegistry(), new StandardPathResolver())
				: ObjectFactory.newInstance().createManager();
		File[] files = folder.listFiles();
		java.util.Arrays.sort(files);
		List<PluginLocation> locations = new ArrayList<PluginLocation>();
		for (File file : files) {
			locations.add(StandardPluginLocation.create(file));
		}
		manager.publishPlugins(locations.toArray(new PluginLocation[0]));
		return manager;
	}

	private static PluginClassLoader loader(PluginManager manager, String id) {
		return manager.getPluginClassLoader(manager.getRegistry().getPluginDescriptor(id));
	}

	/** What a class says about where it is from, or how the search ends. */
	private static String load(ClassLoader loader, String name) {
		try {
			Class<?> found = loader.loadClass(name);
			if (found.getClassLoader() == null || !(found.getClassLoader() instanceof PluginClassLoader)) {
				return "application";
			}
			return (String) found.getMethod("where").invoke(null) + " by "
					+ ((PluginClassLoader) found.getClassLoader()).getPluginDescriptor().getId();
		} catch (ClassNotFoundException e) {
			return "not found";
		} catch (ReflectiveOperationException e) {
			return e.toString();
		}
	}

	private static String where(URL url) {
		if (url == null) {
			return "none";
		}
		String text = url.toExternalForm();
		return text.substring(text.indexOf(tmp.getRoot().getName()));
	}

	private static String attempt(PluginManager manager, String id) {
		String result;
		try {
			manager.activatePlugin(id);
			result = "started";
		} catch (Exception e) {
			result = e.getClass().getSimpleName();
		}
		return id + " " + result + ", bad " + manager.isBadPlugin(manager.getRegistry().getPluginDescriptor(id));
	}

	/** Everything that is asked of the plug-ins, one line for each answer. */
	private static List<String> answers(boolean own, File folder) throws Exception {
		PluginManager manager = publish(own, folder);
		List<String> said = new ArrayList<String>();
		PluginClassLoader user = loader(manager, "t.user");
		String[] names = { "java.lang.String", "org.java.plugin.Plugin", "shared.Twice", "shared.Same", "shared.Masked", "shared.OnlyA",
				"shared.OnlyB", "shared.Secret", "shared.Deep", "shared.InJar", "shared.Nowhere" };
		said.add("before the start: " + load(user, "shared.OnlyA"));
		said.add(attempt(manager, "t.user"));
		for (String id : new String[] { "t.a", "t.b", "t.hidden", "t.deep" }) {
			said.add(id + " started " + manager.isPluginActivated(manager.getRegistry().getPluginDescriptor(id)));
		}
		for (String name : names) {
			said.add(name + ": " + load(user, name));
			said.add(name + " again: " + load(user, name));
		}
		said.add("hidden class in its plug-in: " + load(loader(manager, "t.hidden"), "shared.Secret"));
		for (String name : new String[] { "both.txt", "only.txt", "secret.txt", "native/x.txt", "none.txt",
				"shared/Same.class" }) {
			said.add("resource " + name + ": " + where(user.getResource(name)));
			said.add("own resource of t.hidden " + name + ": " + where(loader(manager, "t.hidden").getResource(name)));
			for (URL url : Collections.list(user.getResources(name))) {
				said.add("resources " + name + ": " + where(url));
			}
		}
		for (String id : new String[] { "t.broken", "t.broken", "t.needs.broken", "t.missing.class" }) {
			said.add(attempt(manager, id));
		}
		Method findLibrary = user.getClass().getDeclaredMethod("findLibrary", String.class);
		findLibrary.setAccessible(true);
		for (String name : new String[] { "tiny", "absent" }) {
			String found = (String) findLibrary.invoke(user, name);
			said.add("native " + name + ": " + (found == null ? "none" : new File(found).getName()));
		}
		return said;
	}

	@Test
	public void foldersGiveTheAnswersOfJpf() throws Exception {
		List<String> jpf = answers(false, folders);
		assertEquals(String.join("\n", jpf), String.join("\n", answers(true, folders)));
		// and they are the answers of the design
		assertContains(jpf, "shared.Twice: t.user by t.user");
		assertContains(jpf, "shared.Same: t.a by t.a");
		// t.hidden is asked first, and hides it: the search ends although t.a has it too
		assertContains(jpf, "shared.Masked: not found");
		assertContains(jpf, "shared.Secret: not found");
		assertContains(jpf, "shared.Deep: not found");
		assertContains(jpf, "shared.InJar: a jar by t.user");
		assertContains(jpf, "hidden class in its plug-in: t.hidden by t.hidden");
		assertContains(jpf, "t.broken PluginLifecycleException, bad true");
		assertContains(jpf, "t.broken IllegalArgumentException, bad true");
		assertContains(jpf, "t.needs.broken PluginLifecycleException, bad true");
		assertContains(jpf, "native tiny: " + System.mapLibraryName("tiny"));
	}

	/**
	 * One difference, which is the design's: JPF unpacks a native library out of a ZIP into a cache, and ours doesn't.
	 */
	@Test
	public void zipsGiveTheAnswersOfJpfExceptForNativeLibraries() throws Exception {
		List<String> jpf = answers(false, zips);
		List<String> own = answers(true, zips);
		String unpacked = "native tiny: " + System.mapLibraryName("tiny");
		assertContains(own, "native tiny: none");
		jpf = new ArrayList<String>(jpf);
		if (jpf.contains(unpacked)) {
			jpf.set(jpf.indexOf(unpacked), "native tiny: none");
		}
		assertEquals(String.join("\n", jpf), String.join("\n", own));
		assertContains(jpf, "shared.Same: t.a by t.a");
		assertContains(jpf, "shared.InJar: not found");
	}

	private static void assertContains(List<String> said, String line) {
		assertTrue(line + " in\n" + String.join("\n", said), said.contains(line));
	}

	/** Or the answers for {@code shared.Same} and {@code shared.Masked} would not show that the order isn't the file's. */
	@Test
	public void theImportsOfTheTestAreAskedInAnotherOrderThanWritten() {
		Map<String, String> map = new HashMap<String, String>();
		for (String id : new String[] { "t.b", "t.a", "t.hidden" }) {
			map.put(id, id);
		}
		assertArrayEquals(new String[] { "t.hidden", "t.a", "t.b" }, map.values().toArray(new String[0]));
	}

	/** JPF's class loader didn't register as parallel capable, so no subclass of it can. */
	@Test
	public void theLockIsTheLoadersOwnAsInJpf() {
		assertEquals(false, OwnPluginClassLoader.PARALLEL);
	}

	/** Two threads that ask at once: the plug-in starts once, and both get it. */
	@Test
	public void twoThreadsStartAPluginOnce() throws Exception {
		PluginManager manager = publish(true, folders);
		Object[] got = new Object[2];
		Thread[] threads = new Thread[got.length];
		for (int i = 0; i < threads.length; i++) {
			int n = i;
			threads[i] = new Thread(() -> {
				try {
					got[n] = manager.getPlugin("t.user");
				} catch (Exception e) {
					got[n] = e;
				}
			});
			threads[i].start();
		}
		for (Thread thread : threads) {
			thread.join();
		}
		assertTrue(String.valueOf(got[0]), got[0] instanceof org.java.plugin.Plugin);
		assertTrue(got[0] == got[1]);
		assertTrue(manager.getPluginFor(loader(manager, "t.user").loadClass("shared.Twice")) == got[0]);
	}

	@Test
	public void theSettingChoosesTheLoaderAndOursIsTheDefault() {
		assertEquals(PluginLoaders.Loader.OWN, PluginLoaders.read(null));
		assertEquals(PluginLoaders.Loader.JPF, PluginLoaders.read("jpf"));
		assertEquals(PluginLoaders.Loader.OWN, PluginLoaders.read("own"));
		assertEquals("an unknown value means the default", PluginLoaders.Loader.OWN, PluginLoaders.read("mine"));
		try {
			PluginLoaders.use(PluginLoaders.Loader.OWN);
			assertTrue(PluginLoaders.newManager() instanceof OwnPluginManager);
			assertTrue(PluginLoaders.newRegistry() instanceof OwnPluginRegistry);
			PluginLoaders.use(PluginLoaders.Loader.JPF);
			assertEquals("org.java.plugin.standard.StandardPluginManager",
					PluginLoaders.newManager().getClass().getName());
		} finally {
			PluginLoaders.use(null);
		}
	}
}
