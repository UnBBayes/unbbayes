import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.zip.*;

import org.osgi.framework.*;
import org.osgi.framework.launch.*;

/**
 * Spike #1734, option 3 (OSGi with Apache Felix 8.1.0), same two plug-in folders and method as the other baselines.
 * Converter: each plugin.xml folder becomes one OSGi bundle (a jar holding the plug-in's own jars on Bundle-ClassPath,
 * Bundle-SymbolicName/Version from the descriptor, Require-Bundle for its imports, Export-Package for every package it
 * contains because JPF's {@code <export prefix="*"/>} exports everything, and DynamicImport-Package: * so that nothing
 * needs a hand-written Import-Package). The host's classes (core and its libraries) are exported by the system bundle
 * through org.osgi.framework.system.packages.extra. This is the "wrap everything" first step of a migration; a proper
 * one would write real Import-Package lines, which is the biggest cost of option 3.
 * Usage: FelixBaseline &lt;plugin.xml folders&gt; &lt;host classpath file&gt; &lt;host classes dir&gt;
 */
public final class FelixBaseline {
	static final Pattern PLUGIN = Pattern.compile("<plugin\\s[^>]*\\bid\\s*=\\s*\"([^\"]+)\"[^>]*\\bversion\\s*=\\s*\"([^\"]+)\"");
	static final Pattern IMPORT = Pattern.compile("<import\\s[^>]*plugin-id\\s*=\\s*\"([^\"]+)\"");
	static final Pattern CLASS = Pattern.compile("<parameter\\s+id\\s*=\\s*\"class\"\\s+value\\s*=\\s*\"([^\"]+)\"");

	static Set<String> packagesOf(Path jarOrDir) throws IOException {
		Set<String> pk = new TreeSet<>();
		if (Files.isDirectory(jarOrDir)) {
			try (Stream<Path> w = Files.walk(jarOrDir)) {
				w.filter(p -> p.toString().endsWith(".class")).forEach(p -> {
					Path rel = jarOrDir.relativize(p).getParent();
					if (rel != null) pk.add(rel.toString().replace(File.separatorChar, '.'));
				});
			}
		} else {
			try (ZipFile z = new ZipFile(jarOrDir.toFile())) {
				for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements();) {
					String n = e.nextElement().getName();
					int i = n.lastIndexOf('/');
					if (n.endsWith(".class") && i > 0 && !n.startsWith("META-INF/")) pk.add(n.substring(0, i).replace('/', '.'));
				}
			}
		}
		return pk;
	}

	public static void main(String[] args) throws Exception {
		Path in = Paths.get(args[0]);
		Path out = Files.createTempDirectory("felix-bundles");
		Path store = Files.createTempDirectory("felix-store");
		Set<String> hostPackages = new TreeSet<>();
		hostPackages.addAll(packagesOf(Paths.get(args[2])));
		for (String entry : new String(Files.readAllBytes(Paths.get(args[1])), StandardCharsets.UTF_8).trim().split(File.pathSeparator)) {
			Path p = Paths.get(entry);
			if (Files.exists(p) && !p.getFileName().toString().startsWith("jpf")) hostPackages.addAll(packagesOf(p));
		}
		long c0 = System.nanoTime();
		List<Path> dirs = Files.list(in).filter(p -> Files.isRegularFile(p.resolve("plugin.xml"))).collect(Collectors.toList());
		Set<String> ids = new HashSet<>();
		Map<String, String> text = new HashMap<>();
		for (Path d : dirs) {
			String s = new String(Files.readAllBytes(d.resolve("plugin.xml")), StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", "");
			Matcher m = PLUGIN.matcher(s);
			if (m.find()) { ids.add(m.group(1)); text.put(m.group(1), s); }
		}
		List<Path> bundles = new ArrayList<>();
		Map<String, List<String>> classesOf = new LinkedHashMap<>();
		long embedded = 0;
		for (Path d : dirs) {
			String s = new String(Files.readAllBytes(d.resolve("plugin.xml")), StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", "");
			Matcher m = PLUGIN.matcher(s);
			if (!m.find()) continue;
			String id = m.group(1), version = m.group(2).replaceAll("-SNAPSHOT", "");
			if (version.chars().filter(c -> c == '.').count() > 2) version = version.substring(0, version.lastIndexOf('.'));
			List<Path> jars;
			try (Stream<Path> w = Files.walk(d)) { jars = w.filter(p -> p.toString().endsWith(".jar")).collect(Collectors.toList()); }
			Set<String> exports = new TreeSet<>();
			StringBuilder cp = new StringBuilder(".");
			for (Path j : jars) { exports.addAll(packagesOf(j)); cp.append(",lib/").append(j.getFileName()); }
			exports.removeAll(hostPackages); // the host exports those; a bundle must not re-export them
			List<String> req = new ArrayList<>();
			Matcher im = IMPORT.matcher(s);
			while (im.find()) if (ids.contains(im.group(1))) req.add(im.group(1));
			Manifest mf = new Manifest();
			Attributes a = mf.getMainAttributes();
			a.put(Attributes.Name.MANIFEST_VERSION, "1.0");
			a.putValue("Bundle-ManifestVersion", "2");
			a.putValue("Bundle-SymbolicName", id);
			a.putValue("Bundle-Version", version);
			a.putValue("Bundle-ClassPath", cp.toString());
			a.putValue("DynamicImport-Package", "*");
			if (!req.isEmpty()) a.putValue("Require-Bundle", String.join(",", req));
			if (!exports.isEmpty()) a.putValue("Export-Package", String.join(",", exports));
			Path jar = out.resolve(id + ".jar");
			Set<String> seen = new HashSet<>();
			try (JarOutputStream jo = new JarOutputStream(Files.newOutputStream(jar), mf)) {
				for (Path j : jars) {
					if (!seen.add(j.getFileName().toString())) continue; jo.putNextEntry(new ZipEntry("lib/" + j.getFileName()));
					Files.copy(j, jo);
					jo.closeEntry();
					embedded += Files.size(j);
				}
			}
			bundles.add(jar);
			List<String> cl = new ArrayList<>();
			Matcher cm = CLASS.matcher(s);
			while (cm.find()) cl.add(cm.group(1));
			classesOf.put(id, cl);
		}
		long c1 = System.nanoTime();

		Map<String, String> cfg = new HashMap<>();
		cfg.put(Constants.FRAMEWORK_STORAGE, store.toString());
		cfg.put(Constants.FRAMEWORK_STORAGE_CLEAN, Constants.FRAMEWORK_STORAGE_CLEAN_ONFIRSTINIT);
		cfg.put(Constants.FRAMEWORK_SYSTEMPACKAGES_EXTRA, String.join(",", hostPackages));
		Framework fw = ServiceLoader.load(FrameworkFactory.class).iterator().next().newFramework(cfg);
		fw.init();
		fw.start();
		Map<String, Bundle> byId = new HashMap<>();
		for (Path b : bundles) {
			Bundle bundle = fw.getBundleContext().installBundle(b.toUri().toString());
			byId.put(bundle.getSymbolicName(), bundle);
		}
		int started = 0;
		for (Bundle b : byId.values()) {
			try { b.start(); started++; } catch (BundleException e) { System.out.println("  start fail " + b.getSymbolicName() + ": " + e.getMessage().split("\n")[0]); }
		}
		long t1 = System.nanoTime();
		int loaded = 0, failed = 0, ext = 0;
		for (Map.Entry<String, List<String>> e : classesOf.entrySet()) {
			for (String c : e.getValue()) {
				ext++;
				try { byId.get(e.getKey()).loadClass(c); loaded++; }
				catch (Throwable t) { failed++; System.out.println("  fail " + c + ": " + t.toString().split("\n")[0]); }
			}
		}
		long t2 = System.nanoTime();
		System.out.printf("bundles=%d (%d MB embedded) converter=%d ms; started=%d extensions=%d classes loaded=%d failed=%d init+install+start=%d ms, resolve+load=%d ms%n",
				bundles.size(), embedded / 1000000, (c1 - c0) / 1000000, started, ext, loaded, failed, (t1 - c1) / 1000000, (t2 - t1) / 1000000);
		fw.stop();
		fw.waitForStop(10000);
	}
}
