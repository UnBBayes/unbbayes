package unbbayes.prs.undo;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Guards the backend/frontend split of issue #528: the undo backend ({@code unbbayes.prs.undo})
 * and its users that must run without a window ({@code unbbayes.actions}) import nothing from
 * {@code unbbayes.gui}, {@code unbbayes.draw}, AWT widgets or Swing widgets. Only
 * {@code javax.swing.undo} (the standard undo manager, headless-safe) is allowed.
 * <p>
 * It reads the source files, so it runs from the core's base directory, as Maven runs tests.
 */
public class BackendHasNoGuiTest {

	private static final Pattern IMPORT = Pattern.compile("^import\\s+(static\\s+)?([\\w.]+)", Pattern.MULTILINE);

	/** Imports a GUI-free package may not use. */
	static boolean isGui(String imported) {
		if (imported.startsWith("javax.swing.undo.")) {
			return false;
		}
		return imported.startsWith("unbbayes.gui.") || imported.startsWith("unbbayes.draw.")
				|| imported.startsWith("javax.swing.") || imported.startsWith("java.awt.");
	}

	@Test
	public void isGuiClassifiesImports() {
		assertTrue(isGui("unbbayes.gui.GraphPane"));
		assertTrue(isGui("javax.swing.JPanel"));
		assertTrue(isGui("java.awt.Color"));
		assertTrue(!isGui("javax.swing.undo.UndoManager"));
		assertTrue(!isGui("unbbayes.prs.Node"));
	}

	@Test
	public void undoBackendHasNoGuiImports() throws IOException {
		assertNoGui("src/main/java/unbbayes/prs/undo");
	}

	@Test
	public void actionLayerHasNoGuiImports() throws IOException {
		assertNoGui("src/main/java/unbbayes/actions");
	}

	private static void assertNoGui(String dir) throws IOException {
		File root = new File(dir);
		assertTrue("run from the core's base directory: " + root.getAbsolutePath(), root.isDirectory());
		List<String> found = new ArrayList<String>();
		scan(root, found);
		assertTrue("GUI imports in " + dir + ": " + found, found.isEmpty());
	}

	private static void scan(File dir, List<String> found) throws IOException {
		File[] files = dir.listFiles();
		if (files == null) {
			return;
		}
		for (File file : files) {
			if (file.isDirectory()) {
				scan(file, found);
			} else if (file.getName().endsWith(".java")) {
				String source = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
				Matcher m = IMPORT.matcher(source);
				while (m.find()) {
					if (isGui(m.group(2))) {
						found.add(file.getName() + ": " + m.group(2));
					}
				}
			}
		}
	}
}
