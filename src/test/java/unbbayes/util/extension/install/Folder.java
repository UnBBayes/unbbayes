package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.java.plugin.registry.Version;
import org.json.JSONObject;

import com.sun.net.httpserver.HttpServer;

/**
 * A folder for plug-ins, for the tests of what waits for the restart.
 * <p>
 * It uses a {@link QuickDisk}: these tests change thousands of files, and forcing each one to the disk took much of their time (#4583).
 * The tests of the installer and of the kept files use a real {@link Disk}.
 */
final class Folder {

	/** Doesn't force files to the disk, which is slow. The power doesn't fail in these tests. */
	static class QuickDisk extends Disk {

		@Override
		void flush(FileChannel file) {
			// the power doesn't fail here
		}
	}

	static final Version CORE = Version.parse("5.0.0");
	static final Map<String, byte[]> SERVED = new ConcurrentHashMap<String, byte[]>();
	static final String ADDRESS;

	static {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			server.createContext("/", exchange -> {
				byte[] zip = SERVED.get(exchange.getRequestURI().getPath());
				exchange.sendResponseHeaders(200, zip.length);
				exchange.getResponseBody().write(zip);
				exchange.close();
			});
			server.setExecutor(Executors.newCachedThreadPool(work -> {
				Thread thread = new Thread(work);
				thread.setDaemon(true);
				return thread;
			}));
			server.start();
			ADDRESS = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
		} catch (IOException e) {
			throw new ExceptionInInitializerError(e);
		}
	}

	final File plugins;
	/** what came with UnBBayes */
	final File program;

	Folder(File root) {
		plugins = new File(root, "5/plugins");
		program = new File(root, "program/plugins");
	}

	/** @param needs an id and a version for each plug-in that it needs, such as <code>base 2.0.0</code> */
	static String manifest(String id, String version, String core, String... needs) {
		StringBuilder requires = new StringBuilder("<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"" + core + "\"/>");
		for (String need : needs) {
			requires.append("<import plugin-id=\"" + need.split(" ")[0] + "\" plugin-version=\"" + need.split(" ")[1] + "\"/>");
		}
		return "<?xml version=\"1.0\" ?><!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" "
				+ "\"http://jpf.sourceforge.net/plugin_1_0.dtd\"><plugin id=\"" + id + "\" version=\"" + version + "\"><requires>" + requires
				+ "</requires></plugin>";
	}

	/** Puts a folder there as a user does who unzips a plug-in, or as the download of UnBBayes has it. */
	static void unzip(File plugins, String folder, String manifest) throws IOException {
		Path to = Files.createDirectories(plugins.toPath().resolve(folder));
		Files.write(to.resolve("plugin.xml"), manifest.getBytes(StandardCharsets.UTF_8));
		Files.write(to.resolve("code.txt"), manifest.substring(manifest.indexOf("<plugin ")).getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * One published version. Its ZIP has two folders, <code>NAME</code>, which is the same for each version, and <code>part.NAME-VERSION</code>.
	 */
	static byte[] zip(String name, String version, String... needs) throws IOException {
		String part = "part." + name + "-" + version;
		return Zips.zip(withExamples(name, version, name + "/plugin.xml", manifest(name, version, "5.0.0", needs), name + "/code.txt", name + " " + version,
				part + "/plugin.xml", manifest("part." + name, version, "5.0.0", name + " " + version), part + "/lib/code.txt", version));
	}

	/** <i>models</i> has examples: one that is a single file, one with a folder for each of its two parts, and two in a group. */
	private static String[] withExamples(String name, String version, String... files) {
		return !name.equals("models") ? files : Stream.concat(Stream.of(files), Stream.of("models/examples/single.net", "single " + version,
				"models/examples/many/Main.oobn", "main " + version, "models/examples/many/parts/Part.oobn", "part " + version,
				"models/examples/other/Other.oobn", "other " + version, "models/examples/group/One/One.net", "one " + version,
				"models/examples/group/Two/Two.net", "two " + version)).toArray(String[]::new);
	}

	private static String inList(String name, String version, String... needs) throws IOException {
		String need = Stream.of(needs).map(each -> "'" + each.split(" ")[0] + "': " + Zips.from(each.split(" ")[1])).collect(Collectors.joining(", "));
		String path = "v1/" + name + "-" + version + ".zip";
		SERVED.put("/" + path, zip(name, version, needs));
		return Zips.version(version, "5.0.0", "'" + name + "': '" + version + "', 'part." + name + "': '" + version + "'", need,
				ADDRESS + path, zip(name, version, needs));
	}

	/** @return a text that becomes a ZIP of about 8 MB */
	private static String large() {
		StringBuilder text = new StringBuilder();
		new java.util.Random(1).ints(9_200_000, 0, 128).forEach(each -> text.append((char) each));
		return text.toString();
	}

	/** The same with one plug-in only, for a ZIP that lost the other one, or for that one. */
	private static String oneInList(String name, String version, boolean isLarge, String... needs) throws IOException {
		String need = Stream.of(needs).map(each -> "'" + each.split(" ")[0] + "': " + Zips.from(each.split(" ")[1])).collect(Collectors.joining(", "));
		String path = "v1/one-" + name + "-" + version + ".zip";
		byte[] zip = Zips.zip(withExamples(name, version, name + "/plugin.xml", manifest(name, version, "5.0.0", needs), name + "/code.txt",
				isLarge ? large() : name + " " + version));
		SERVED.put("/" + path, zip);
		return Zips.version(version, "5.0.0", "'" + name + "': '" + version + "'", need, ADDRESS + path, zip);
	}

	/**
	 * @param releases a name, a version and what it needs, with commas between: <code>user, 2.0.0, base 2.0.0</code>. With a <code>!</code>
	 *            after the name, the ZIP has only this one plug-in, and with <code>+</code> it has about 8 MB
	 */
	static PluginList list(String... releases) throws IOException {
		return PluginList.read(listText(releases).toString());
	}

	/** The same as a text. <code>alone@5.1.0</code> needs UnBBayes 5.1.0 */
	static JSONObject listText(String... releases) throws IOException {
		Map<String, List<String>> all = new TreeMap<String, List<String>>();
		for (String each : releases) {
			String[] parts = each.split(", ");
			String unbbayes = parts[0].contains("@") ? parts[0].substring(parts[0].indexOf('@') + 1) : null;
			parts[0] = parts[0].replaceAll("@.*", "");
			String name = parts[0].replaceAll("[!+]", "");
			String[] needs = Arrays.copyOfRange(parts, 2, parts.length);
			String version = parts[0].equals(name) ? inList(name, parts[1], needs) : oneInList(name, parts[1], parts[0].contains("+"), needs);
			all.computeIfAbsent(name, one -> new ArrayList<String>()).add(unbbayes == null ? version
					: version.replace("'unbbayes': " + Zips.from("5.0.0"), "'unbbayes': " + Zips.from(unbbayes)));
		}
		return new JSONObject(Zips.list(all.entrySet().stream().map(each -> "'" + each.getKey() + "': {'versions': [" + String.join(", ", each.getValue()) + "]}")
				.collect(Collectors.joining(", "))));
	}

	static PluginRelease release(PluginList list, String nameAndVersion) {
		String[] parts = nameAndVersion.split(" ");
		return list.getReleases(parts[0]).stream().filter(each -> each.getVersion().equals(parts[1])).findFirst().get();
	}

	/** Gets a release ready with the real code, from a server on this computer. */
	void prepare(PluginRelease release) throws IOException {
		new PluginInstaller(plugins, new PluginDownload(ADDRESS, ADDRESS), new PluginUnpacker(), new QuickDisk()).prepare(release, null);
	}

	List<PluginCopy> others() throws IOException {
		List<PluginCopy> others = new ArrayList<PluginCopy>(PluginCopy.readOtherFolder(program));
		others.addAll(PluginCopy.readSharedFolder(getShared()));
		return others;
	}

	/** @return the folder that UnBBayes 4 uses too. It is only there if a test makes it */
	File getShared() {
		return new File(program.getParentFile().getParentFile(), "shared");
	}

	WaitingChanges waiting() throws IOException {
		return new WaitingChanges(plugins, others(), CORE, new QuickDisk());
	}

	/** Adds an update or an installation with all that it brings, ready for the restart. */
	WaitingChanges add(PluginList list, String... wanted) throws IOException {
		WaitingChanges waiting = waiting();
		List<PluginRelease> releases = Stream.of(wanted).map(each -> release(list, each)).collect(Collectors.toList());
		waiting.add(UpdatePlan.of(releases, waiting.getInstalled(), list, CORE));
		for (WaitingChange each : waiting.getChanges()) {
			if (each.getRelease() != null) {
				prepare(each.getRelease());
			}
		}
		waiting.save();
		return waiting;
	}

	PluginExchange.Result restart() throws IOException {
		return restart(new QuickDisk());
	}

	PluginExchange.Result restart(Disk disk) throws IOException {
		return PluginExchange.run(plugins, others(), CORE, true, disk);
	}

	/** Installs something at once. */
	void install(PluginList list, String... wanted) throws IOException {
		add(list, wanted);
		restart();
	}

	/** @return the copies in the user's folder, as <code>base 2.0.0</code> */
	String installed() throws IOException {
		return names(PluginCopy.readUserFolder(plugins));
	}

	static String names(Collection<?> all) {
		return all.stream().map(String::valueOf).sorted().collect(Collectors.joining(", "));
	}

	/** @return each file that the loader would find, with what is in it: everything outside the folders of this package */
	Map<String, String> files() throws IOException {
		if (!plugins.isDirectory()) {
			return Collections.emptyMap();
		}
		Map<String, String> files = new TreeMap<String, String>();
		try (Stream<Path> all = Files.walk(plugins.toPath())) {
			for (Path each : all.filter(Files::isRegularFile).collect(Collectors.toList())) {
				String name = plugins.toPath().relativize(each).toString().replace('\\', '/');
				if (!name.startsWith(".")) {
					files.put(name, new String(Files.readAllBytes(each), StandardCharsets.UTF_8));
				}
			}
		}
		return files;
	}
}
