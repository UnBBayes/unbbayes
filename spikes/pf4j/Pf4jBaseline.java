import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

import org.pf4j.DefaultPluginManager;
import org.pf4j.PluginWrapper;

/**
 * Spike #1734, option 2 (PF4J), same two plug-in folders and same method as the other baselines.
 * Step 1, the converter: for each plug-in folder with a plugin.xml, build a PF4J plug-in folder
 * (plugin.properties from the id, version and imports; the jars moved to lib/; META-INF/extensions.idx listing the
 * extensions' classes). Step 2, time PF4J loading and starting them, then load every extension class through the
 * plug-in class loader PF4J made. Not part of the Maven build: compiled with javac against pf4j.
 * Usage: Pf4jBaseline &lt;plugin.xml folders&gt; (converts into a temp folder, then measures only PF4J)
 */
public final class Pf4jBaseline {
	static final Pattern PLUGIN = Pattern.compile("<plugin\\s[^>]*\\bid\\s*=\\s*\"([^\"]+)\"[^>]*\\bversion\\s*=\\s*\"([^\"]+)\"");
	static final Pattern IMPORT = Pattern.compile("<import\\s[^>]*plugin-id\\s*=\\s*\"([^\"]+)\"");
	static final Pattern CLASS = Pattern.compile("<parameter\\s+id\\s*=\\s*\"class\"\\s+value\\s*=\\s*\"([^\"]+)\"");

	public static void main(String[] args) throws Exception {
		Path in = Paths.get(args[0]);
		Path out = Files.createTempDirectory("pf4j-plugins");
		int converted = 0, classes = 0;
		long c0 = System.nanoTime();
		Set<String> ids = new HashSet<>();
		List<Path> dirs = Files.list(in).filter(p -> Files.isRegularFile(p.resolve("plugin.xml"))).collect(Collectors.toList());
		for (Path d : dirs) {
			String s = new String(Files.readAllBytes(d.resolve("plugin.xml")), StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", "");
			Matcher m = PLUGIN.matcher(s);
			if (m.find()) ids.add(m.group(1));
		}
		for (Path d : dirs) {
			String s = new String(Files.readAllBytes(d.resolve("plugin.xml")), StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", "");
			Matcher m = PLUGIN.matcher(s);
			if (!m.find()) continue;
			String id = m.group(1), version = m.group(2).replaceAll("-SNAPSHOT", "");
			Path target = out.resolve(id);
			Files.createDirectories(target.resolve("lib"));
			Files.createDirectories(target.resolve("META-INF"));
			// jars and resource folders: all go to lib/ (flat); a real converter would keep the folder structure
			try (Stream<Path> files = Files.walk(d)) {
				for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".jar"))::iterator) {
					Files.copy(f, target.resolve("lib").resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
				}
			}
			List<String> deps = new ArrayList<>();
			Matcher im = IMPORT.matcher(s);
			while (im.find()) if (ids.contains(im.group(1))) deps.add(im.group(1));
			StringBuilder props = new StringBuilder("plugin.id=" + id + "\nplugin.version=" + version + "\n");
			if (!deps.isEmpty()) props.append("plugin.dependencies=").append(String.join(",", deps)).append("\n");
			Files.write(target.resolve("plugin.properties"), props.toString().getBytes(StandardCharsets.UTF_8));
			StringBuilder idx = new StringBuilder();
			Matcher cm = CLASS.matcher(s);
			while (cm.find()) { idx.append(cm.group(1)).append("\n"); classes++; }
			Files.write(target.resolve("META-INF/extensions.idx"), idx.toString().getBytes(StandardCharsets.UTF_8));
			converted++;
		}
		long c1 = System.nanoTime();
		DefaultPluginManager manager = new DefaultPluginManager(out);
		manager.loadPlugins();
		manager.startPlugins();
		long t1 = System.nanoTime();
		int loaded = 0, failed = 0;
		for (PluginWrapper w : manager.getPlugins()) {
			for (String name : readIdx(out.resolve(w.getPluginId()))) {
				try { Class.forName(name, false, w.getPluginClassLoader()); loaded++; }
				catch (Throwable t) { failed++; System.out.println("  fail " + name + ": " + t); }
			}
		}
		long t2 = System.nanoTime();
		System.out.printf("converted=%d (%d ms) plugins started=%d extensions=%d classes loaded=%d failed=%d load+start=%d ms, resolve+load=%d ms%n",
				converted, (c1 - c0) / 1000000, manager.getStartedPlugins().size(), classes, loaded, failed, (t1 - c1) / 1000000, (t2 - t1) / 1000000);
		manager.stopPlugins();
	}

	static List<String> readIdx(Path plugin) throws IOException {
		Path f = plugin.resolve("META-INF/extensions.idx");
		return Files.exists(f) ? Files.readAllLines(f).stream().filter(l -> !l.isBlank()).collect(Collectors.toList()) : Collections.emptyList();
	}
}
