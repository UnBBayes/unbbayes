package unbbayes.architecture;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.prs.Node;

/**
 * Guard rail for the Swing-free core (issue #65, stage 0 of #54): the model and I/O packages
 * ({@code unbbayes.prs}, {@code unbbayes.io}, {@code unbbayes.util} and their sub-packages)
 * must not get <b>new</b> references to desktop/GUI classes:
 * {@code javax.swing.*}, {@code java.awt.*}, {@code unbbayes.gui.*}, {@code unbbayes.draw.*}
 * and {@code unbbayes.controller.*}.
 * <br/><br/>
 * The references that exist today are listed in the allow-list
 * {@value #ALLOW_LIST_RESOURCE} (one {@code "source -> target"} line per top-level class,
 * same granularity as {@code jdeps -verbose:class}). The test reads the compiled classes of
 * this project, and fails:
 * <ul>
 * <li>when a reference is <b>not</b> in the allow-list (a new GUI dependency of the core), and</li>
 * <li>when the allow-list has a reference that no longer exists (so the list only shrinks and
 * cannot hide a dependency re-added later).</li>
 * </ul>
 * <b>Updating the allow-list.</b> If a change removes GUI references (good), or a new reference
 * really is needed (explain why in the review), regenerate the list from the compiled classes:
 * <pre>
 * mvn test -Dtest=CoreGuiDependencyAllowListTest -Dunbbayes.updateGuiAllowList=true
 * </pre>
 * This rewrites {@code src/test/resources/}{@value #ALLOW_LIST_RESOURCE}; review the diff and commit it.
 * The failure message also prints the lines to add or remove, if you prefer to edit by hand.
 */
public class CoreGuiDependencyAllowListTest {

	/** Classpath location (and path under src/test/resources) of the allow-list. */
	static final String ALLOW_LIST_RESOURCE = "unbbayes/architecture/core-gui-dependencies.txt";

	/** System property that makes the test rewrite the allow-list instead of failing. */
	static final String UPDATE_PROPERTY = "unbbayes.updateGuiAllowList";

	/** Packages (as class file path prefixes) that make up the core and are checked. */
	static final String[] CORE_PACKAGES = {"unbbayes/prs/", "unbbayes/io/", "unbbayes/util/"};

	/** Packages (binary name prefixes) that are desktop/GUI and must not be used by the core. */
	static final String[] GUI_PACKAGES = {"javax.swing.", "java.awt.", "unbbayes.gui.", "unbbayes.draw.", "unbbayes.controller."};

	/**
	 * The option panels of the algorithms are windows ({@code JPanel}) that live in {@code unbbayes.util}, so the model
	 * ({@code unbbayes.prs}) is checked for them by name.
	 */
	static final String OPTION_PANEL = "unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel";

	/** Header written at the top of the allow-list when it is regenerated. */
	private static final String HEADER =
			"# References from the core (unbbayes.prs, unbbayes.io, unbbayes.util) to desktop/GUI classes\n"
			+ "# (javax.swing, java.awt, unbbayes.gui, unbbayes.draw, unbbayes.controller) that exist today.\n"
			+ "# Checked by unbbayes.architecture.CoreGuiDependencyAllowListTest (issue #65, plan in #54):\n"
			+ "# new references fail the build, and so do lines that are no longer needed.\n"
			+ "# Format: <top-level class> -> <referenced top-level class>  # why it stays\n"
			+ "# Regenerate (then review the diff) with:\n"
			+ "#   mvn test -Dtest=CoreGuiDependencyAllowListTest -D" + UPDATE_PROPERTY + "=true\n";

	/**
	 * @return the current "source -> target" references from the core to GUI packages, read from
	 * the compiled classes. Nested and anonymous classes are reported as their top-level class.
	 */
	static Set<String> currentReferences() throws Exception {
		File root = ClassFileDependencies.classpathRootOf(Node.class);
		List<Object[]> classFiles = ClassFileDependencies.readClassFiles(root, CORE_PACKAGES);
		assertTrue("No core classes found in " + root, classFiles.size() > 100);
		Set<String> references = new TreeSet<String>();
		for (Object[] classFile : classFiles) {
			String path = (String) classFile[0];
			String source = topLevel(path.substring(0, path.length() - ".class".length()).replace('/', '.'));
			for (String target : ClassFileDependencies.referencedClasses((byte[]) classFile[1])) {
				if (isGui(target) || (source.startsWith("unbbayes.prs.") && topLevel(target).equals(OPTION_PANEL))) {
					references.add(source + " -> " + topLevel(target));
				}
			}
		}
		return references;
	}

	/**
	 * @return the references listed in the allow-list (comments and blank lines removed).
	 */
	static Set<String> allowedReferences() throws Exception {
		return allowedReasons().keySet();
	}

	/** @return the lines of the allow-list, each with the reason after its {@code #} ("" if it has none). */
	static Map<String, String> allowedReasons() throws Exception {
		Map<String, String> allowed = new TreeMap<String, String>();
		InputStream in = CoreGuiDependencyAllowListTest.class.getClassLoader().getResourceAsStream(ALLOW_LIST_RESOURCE);
		if (in == null) {
			return allowed;
		}
		BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
		try {
			String line;
			while ((line = reader.readLine()) != null) {
				line = line.trim();
				if (line.length() > 0 && !line.startsWith("#")) {
					int hash = line.indexOf('#');
					String reference = (hash < 0 ? line : line.substring(0, hash)).trim();
					allowed.put(reference.replaceAll("\\s*->\\s*", " -> "), hash < 0 ? "" : line.substring(hash + 1).trim());
				}
			}
		} finally {
			reader.close();
		}
		return allowed;
	}

	static boolean isGui(String className) {
		for (String prefix : GUI_PACKAGES) {
			if (className.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

	/** @return the binary name without nested class suffixes (a.B$C$1 becomes a.B). */
	static String topLevel(String binaryName) {
		int dollar = binaryName.indexOf('$');
		return dollar < 0 ? binaryName : binaryName.substring(0, dollar);
	}

	/**
	 * The core must have exactly the GUI references listed in the allow-list.
	 */
	@Test
	public void testCoreGuiReferencesMatchAllowList() throws Exception {
		Set<String> current = currentReferences();
		if (Boolean.getBoolean(UPDATE_PROPERTY)) {
			writeAllowList(current);
			return;
		}
		Set<String> allowed = allowedReferences();

		Set<String> added = new TreeSet<String>(current);
		added.removeAll(allowed);
		Set<String> removed = new TreeSet<String>(allowed);
		removed.removeAll(current);
		if (added.isEmpty() && removed.isEmpty()) {
			return;
		}
		StringBuilder message = new StringBuilder();
		if (!added.isEmpty()) {
			message.append("New references from the core (prs/io/util) to Swing/AWT/GUI classes (see #54).\n"
					+ "Move the code that needs them to unbbayes.gui, or, if they are really needed, add to "
					+ ALLOW_LIST_RESOURCE + ":\n");
			for (String line : added) {
				message.append("  ").append(line).append('\n');
			}
		}
		if (!removed.isEmpty()) {
			message.append("References that no longer exist; remove them from " + ALLOW_LIST_RESOURCE + ":\n");
			for (String line : removed) {
				message.append("  ").append(line).append('\n');
			}
		}
		message.append("To regenerate the allow-list: mvn test -Dtest=")
				.append(getClass().getSimpleName()).append(" -D").append(UPDATE_PROPERTY).append("=true");
		fail(message.toString());
	}

	/** Each line that stays says why (#54). */
	@Test
	public void testEveryAllowedReferenceHasAReason() throws Exception {
		Set<String> without = new TreeSet<String>();
		for (Map.Entry<String, String> line : allowedReasons().entrySet()) {
			if (line.getValue().isEmpty()) {
				without.add(line.getKey());
			}
		}
		assertTrue("Write \"# why it stays\" after these lines of " + ALLOW_LIST_RESOURCE + ": " + without, without.isEmpty());
	}

	/**
	 * Packages that must run without a window (issues #486, #488, #528, #655): the action layer,
	 * the assistant engine and the undo backend. Unlike the core above, they have no allow-list:
	 * any GUI reference fails, except two that hold no component and load headless: the
	 * standard undo manager ({@code javax.swing.undo}) and plain geometry ({@code java.awt.geom},
	 * which {@link Node#getPosition()} returns).
	 */
	static final String[] HEADLESS_PACKAGES = {"unbbayes/actions/", "unbbayes/assistant/", "unbbayes/prs/undo/"};

	/** True if a headless package may reference {@code className}: not GUI, the undo manager or geometry. */
	static boolean allowedInHeadless(String className) {
		return !isGui(className) || className.startsWith("javax.swing.undo.") || className.startsWith("java.awt.geom.");
	}

	/** The action layer, the assistant engine and the undo backend reference no GUI class. */
	@Test
	public void testHeadlessPackagesHaveNoGuiReferences() throws Exception {
		File root = ClassFileDependencies.classpathRootOf(Node.class);
		Set<String> found = new TreeSet<String>();
		int classes = 0;
		for (String prefix : HEADLESS_PACKAGES) {
			List<Object[]> classFiles = ClassFileDependencies.readClassFiles(root, prefix);
			assertTrue("No classes found under " + prefix, !classFiles.isEmpty());
			classes += classFiles.size();
			for (Object[] classFile : classFiles) {
				String path = (String) classFile[0];
				String source = topLevel(path.substring(0, path.length() - ".class".length()).replace('/', '.'));
				for (String target : ClassFileDependencies.referencedClasses((byte[]) classFile[1])) {
					if (!allowedInHeadless(target)) {
						found.add(source + " -> " + topLevel(target));
					}
				}
			}
		}
		assertTrue(found.size() + " GUI references in headless packages (" + classes + " classes read): " + found,
				found.isEmpty());
	}

	/** The headless rule allows the undo manager and geometry, nothing else from Swing or AWT. */
	@Test
	public void testAllowedInHeadless() {
		assertTrue(allowedInHeadless("javax.swing.undo.UndoManager"));
		assertTrue(allowedInHeadless("unbbayes.prs.Node"));
		assertTrue(!allowedInHeadless("javax.swing.JPanel"));
		assertTrue(!allowedInHeadless("javax.swing.event.UndoableEditListener"));
		assertTrue(allowedInHeadless("java.awt.geom.Point2D"));
		assertTrue(!allowedInHeadless("java.awt.Color"));
		assertTrue(!allowedInHeadless("unbbayes.gui.GraphPane"));
	}

	/**
	 * Sanity check of the bytecode reader: a class known to use AWT and Swing is detected,
	 * and a string literal naming a GUI package is not counted as a reference.
	 */
	@Test
	public void testReaderFindsKnownReferences() throws Exception {
		Set<String> nodeReferences = ClassFileDependencies.referencedClasses(
				ClassFileDependencies.readAll(Node.class.getResourceAsStream("Node.class")));
		assertTrue(nodeReferences.toString(), nodeReferences.contains("java.awt.Color"));
		assertTrue(nodeReferences.toString(), nodeReferences.contains("java.lang.String"));

		Set<String> ownReferences = ClassFileDependencies.referencedClasses(ClassFileDependencies.readAll(
				CoreGuiDependencyAllowListTest.class.getResourceAsStream("CoreGuiDependencyAllowListTest.class")));
		// GUI_PACKAGES and HEADER contain "javax.swing." etc. only as string literals
		for (String reference : ownReferences) {
			assertTrue(reference, !isGui(reference));
		}
	}

	/**
	 * Writes the allow-list to src/test/resources of this project (not to target/).
	 */
	private void writeAllowList(Set<String> references) throws Exception {
		String baseDir = System.getProperty("basedir", System.getProperty("user.dir"));
		File file = new File(baseDir, "src/test/resources/" + ALLOW_LIST_RESOURCE);
		file.getParentFile().mkdirs();
		Map<String, String> reasons = allowedReasons();
		Writer out = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
		try {
			out.write(HEADER);
			for (String line : references) {
				out.write(line);
				String reason = reasons.get(line);
				if (reason != null && !reason.isEmpty()) {
					out.write("  # " + reason);
				}
				out.write('\n');
			}
		} finally {
			out.close();
		}
		System.out.println("Wrote " + references.size() + " references to " + file);
	}
}
