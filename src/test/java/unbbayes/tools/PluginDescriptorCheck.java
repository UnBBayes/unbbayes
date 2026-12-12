package unbbayes.tools;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Checks that the plug-in descriptors ({@code plugin.xml}) under {@code plugins/} and {@code modules/} agree
 * with the poms and with each other (issue #332). It reads source files only, so it needs no build.
 * <p>
 * A module's <em>own</em> plug-in is the one whose code library is the module's jar
 * ({@code <artifactId>-<version>.jar}); the other descriptors in its {@code plugins} folder are development
 * copies of other plug-ins. Each problem is a line {@code kind path}: the kind is one of
 * <ul>
 * <li>{@code version}: an own plug-in's version is not the pom's version without {@code -SNAPSHOT};</li>
 * <li>{@code jar}: an own plug-in's library names another version of the module's jar than the pom;</li>
 * <li>{@code duplicate}: two descriptors with the same id in one {@code plugins} folder, or two modules
 * whose own plug-ins have the same id;</li>
 * <li>{@code stale}: a copy of a plug-in whose version differs from the original (the one in the core's
 * {@code plugins} folder, or the module that owns it). Copies of the core plug-in itself
 * ({@value #CORE_PLUGIN_ID}) are exempt: they are development stand-ins, each pinned on purpose to the core
 * version it was written for, which {@code tools/release/set_versions.py} leaves alone (#475).</li>
 * </ul>
 * {@link #main} compares the problems with {@code tools/plugin-check/descriptor-baseline.txt}.
 */
public class PluginDescriptorCheck {

	/** Id of the core plug-in; its copies in modules are pinned stand-ins and never {@code stale} (#475). */
	static final String CORE_PLUGIN_ID = "unbbayes.util.extension.core";

	private static final class Descriptor {
		File file;
		String path;
		String id;
		String version;
		List<String> jars = new ArrayList<String>();
	}

	private static final class Pom {
		String artifactId;
		String version;
	}

	/** @return the problems found under {@code root}, sorted; empty if the descriptors are consistent. */
	public static List<String> check(File root) throws Exception {
		TreeSet<String> problems = new TreeSet<String>();
		Map<String, Descriptor> originals = new HashMap<String, Descriptor>();
		Map<String, String> ownerOfId = new HashMap<String, String>();

		// the core's own descriptors
		List<Descriptor> core = descriptors(root, new File(root, "plugins"));
		Pom rootPom = pom(new File(root, "pom.xml"));
		for (Descriptor d : core) {
			originals.put(d.id, d);
			if ("unbbayes.core".equals(new File(d.file.getParent()).getName()) && rootPom.version != null
					&& !sameVersion(d.version, rootPom.version)) {
				problems.add("version " + d.path);
			}
		}
		reportDuplicates(core, problems);

		List<File> pluginDirs = new ArrayList<File>();
		findPluginDirs(new File(root, "modules"), pluginDirs);
		Collections.sort(pluginDirs);
		Map<File, List<Descriptor>> byDir = new HashMap<File, List<Descriptor>>();
		Map<Descriptor, Pom> pomOf = new HashMap<Descriptor, Pom>();
		List<Descriptor> owned = new ArrayList<Descriptor>();
		for (File dir : pluginDirs) {
			Pom pom = nearestPom(dir.getParentFile(), new File(root, "modules"));
			List<Descriptor> found = descriptors(root, dir);
			byDir.put(dir, found);
			reportDuplicates(found, problems);
			if (pom == null || pom.artifactId == null) {
				continue;
			}
			for (Descriptor d : found) {
				pomOf.put(d, pom);
				if (isOwn(d, pom)) {
					owned.add(d);
					if (pom.version != null && !sameVersion(d.version, pom.version)) {
						problems.add("version " + d.path);
					}
					for (String jar : d.jars) {
						if (jar.startsWith(pom.artifactId + "-") && pom.version != null
								&& !jar.equals(pom.artifactId + "-" + pom.version + ".jar")) {
							problems.add("jar " + d.path);
						}
					}
				}
			}
		}
		for (Descriptor d : owned) {
			String previous = ownerOfId.put(d.id, d.path);
			if (previous != null) {
				problems.add("duplicate " + d.path);
				problems.add("duplicate " + previous);
			}
			if (!originals.containsKey(d.id)) {
				originals.put(d.id, d);
			}
		}
		for (Map.Entry<File, List<Descriptor>> e : byDir.entrySet()) {
			for (Descriptor d : e.getValue()) {
				Pom pom = pomOf.get(d);
				if (pom == null) {
					continue;
				}
				if (!owned.contains(d) && !CORE_PLUGIN_ID.equals(d.id)) {
					Descriptor original = originals.get(d.id);
					if (original != null && original != d && !d.version.equals(original.version)) {
						problems.add("stale " + d.path);
					}
				}
			}
		}
		return new ArrayList<String>(problems);
	}

	private static boolean isOwn(Descriptor d, Pom pom) {
		for (String jar : d.jars) {
			if (jar.startsWith(pom.artifactId + "-")) {
				return true;
			}
		}
		return false;
	}

	private static boolean sameVersion(String pluginVersion, String pomVersion) {
		return pomVersion.contains("${") || pluginVersion.equals(pomVersion.replaceAll("-SNAPSHOT$", ""));
	}

	private static void reportDuplicates(List<Descriptor> found, TreeSet<String> problems) {
		Map<String, Descriptor> ids = new HashMap<String, Descriptor>();
		for (Descriptor d : found) {
			Descriptor other = ids.put(d.id, d);
			if (other != null) {
				problems.add("duplicate " + d.path);
				problems.add("duplicate " + other.path);
			}
		}
	}

	private static void findPluginDirs(File dir, List<File> out) {
		File[] children = dir.listFiles();
		if (children == null) {
			return;
		}
		Arrays.sort(children);
		for (File child : children) {
			String name = child.getName();
			if (!child.isDirectory() || name.equals("target") || name.equals("src") || name.equals(".git")
					|| name.equals("unbbayes.server.springframework.boot")) {
				continue;
			}
			if (name.equals("plugins")) {
				out.add(child);
			} else {
				findPluginDirs(child, out);
			}
		}
	}

	private static Pom nearestPom(File dir, File stop) throws Exception {
		for (File d = dir; d != null && d.getPath().startsWith(stop.getPath()); d = d.getParentFile()) {
			File pom = new File(d, "pom.xml");
			if (pom.isFile()) {
				return pom(pom);
			}
		}
		return null;
	}

	private static List<Descriptor> descriptors(File root, File pluginsDir) throws Exception {
		List<Descriptor> result = new ArrayList<Descriptor>();
		File[] children = pluginsDir.listFiles();
		if (children == null) {
			return result;
		}
		Arrays.sort(children);
		for (File child : children) {
			File xml = new File(child, "plugin.xml");
			if (!xml.isFile()) {
				continue;
			}
			Element plugin = parse(xml).getDocumentElement();
			Descriptor d = new Descriptor();
			d.file = xml;
			d.path = root.toURI().relativize(xml.toURI()).getPath();
			d.id = plugin.getAttribute("id");
			d.version = plugin.getAttribute("version");
			NodeList libraries = plugin.getElementsByTagName("library");
			for (int i = 0; i < libraries.getLength(); i++) {
				Element library = (Element) libraries.item(i);
				String path = library.getAttribute("path");
				if ("code".equals(library.getAttribute("type")) && path.endsWith(".jar")) {
					d.jars.add(path);
				}
			}
			result.add(d);
		}
		return result;
	}

	private static Pom pom(File file) throws Exception {
		Element project = parse(file).getDocumentElement();
		Pom pom = new Pom();
		pom.artifactId = childText(project, "artifactId");
		pom.version = childText(project, "version");
		Element parent = child(project, "parent");
		if (pom.version == null && parent != null) {
			pom.version = childText(parent, "version");
		}
		return pom;
	}

	private static Element child(Element parent, String name) {
		for (org.w3c.dom.Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && ((Element) n).getTagName().equals(name)) {
				return (Element) n;
			}
		}
		return null;
	}

	private static String childText(Element parent, String name) {
		Element e = child(parent, name);
		return e == null ? null : e.getTextContent().trim();
	}

	private static Document parse(File file) throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setValidating(false);
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		// hardening: the input is repository files, but there is no reason to resolve external entities
		factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
		factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
		return factory.newDocumentBuilder().parse(file);
	}

	/** Lines of a baseline file (comments and blank lines dropped). */
	public static List<String> readBaseline(File file) throws IOException {
		List<String> lines = new ArrayList<String>();
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
			if (!line.trim().isEmpty() && !line.startsWith("#")) {
				lines.add(line.trim());
			}
		}
		return lines;
	}

	/** Prints the problems that are not in the baseline; exits 1 if there are any. */
	public static void main(String[] args) throws Exception {
		File root = new File(args.length > 0 ? args[0] : ".").getCanonicalFile();
		List<String> problems = check(root);
		if (args.length > 1 && args[1].equals("--all")) {
			for (String p : problems) {
				System.out.println(p);
			}
			return;
		}
		File baseline = new File(root, "tools/plugin-check/descriptor-baseline.txt");
		List<String> known = readBaseline(baseline);
		List<String> fresh = new ArrayList<String>(problems);
		fresh.removeAll(known);
		List<String> fixed = new ArrayList<String>(known);
		fixed.removeAll(problems);
		for (String p : fresh) {
			System.out.println("NEW    " + p);
		}
		for (String p : fixed) {
			System.out.println("FIXED  " + p + "  (remove it from " + baseline.getName() + ")");
		}
		System.out.println(problems.size() + " known drifts, " + fresh.size() + " new, " + fixed.size() + " fixed");
		if (!fresh.isEmpty() || !fixed.isEmpty()) {
			System.exit(1);
		}
	}
}
