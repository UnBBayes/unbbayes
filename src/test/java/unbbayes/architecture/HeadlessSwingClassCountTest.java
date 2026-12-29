package unbbayes.architecture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * Guard rail for the Swing-free core (issue #65, stage 0 of #54): counts the
 * desktop classes that a headless use of the core loads, and fails if the count goes up.
 * <br/><br/>
 * A separate JVM is started with {@code -Djava.awt.headless=true}, without DISPLAY and with
 * {@code -verbose:class}. It runs {@link HeadlessMain}: load {@code asia.net} with {@link NetIO},
 * compile it with {@link JunctionTreeAlgorithm}, add a finding, propagate, save it again
 * as .net, and save and load it as XMLBIF. This is what a REST server or a script does. The classes it loaded are counted from
 * the class-loading log.
 * <br/><br/>
 * The counts are a <b>ratchet</b>: they may only go down. When a change lowers a count, the
 * test prints the new value; lower the constant below to it in the same change, so the gain
 * cannot be lost again. Raising a constant needs a reason in the review (see #54).
 * <br/><br/>
 * The JDK's own Swing classes load each other, so the exact Swing count depends a little on the
 * JDK version (it was measured on OpenJDK 21). Once the core loads no Swing at all, the count is 0
 * on every JDK.
 */
public class HeadlessSwingClassCountTest {

	/**
	 * Maximum number of {@code javax.swing.*} classes loaded by {@link HeadlessMain}.
	 * <ul>
	 * <li>228 on OpenJDK 21 at the start of #65: the network's HierarchicTree, a JTree.</li>
	 * <li>1 after #66 (the hierarchy is a NodeHierarchy): {@code javax.swing.SwingContainer}, an
	 * annotation that {@code java.beans.Introspector} (JDK) looks up when log4j configures
	 * itself from the test classpath. UnBBayes code loads no Swing class.</li>
	 * </ul>
	 */
	static final int MAX_SWING_CLASSES = 1;

	/**
	 * Maximum number of UnBBayes GUI classes ({@code unbbayes.gui}, {@code unbbayes.draw},
	 * {@code unbbayes.controller}) loaded by {@link HeadlessMain}.
	 * <ul>
	 * <li>5 at the start of #65: HierarchicTree (and its cell renderer), GuiResources,
	 * IconController and ControllerResources.</li>
	 * <li>2 after #66: the resource bundles GuiResources (static field of
	 * unbbayes.util.ResourceController) and ControllerResources (JunctionTreeAlgorithm, see
	 * stage 2 of #54). Neither loads Swing.</li>
	 * <li>0 since #54 step 1 in 5.0: both bundles are loaded at the first use only.</li>
	 * </ul>
	 */
	static final int MAX_UNBBAYES_GUI_CLASSES = 0;

	/** Line printed by {@link HeadlessMain} when the scenario completed. */
	private static final String SUCCESS_MARKER = "HEADLESS-SWING-COUNT-OK";

	/**
	 * Class-loading lines of -verbose:class: "[0.1s][info][class,load] a.B source: ..." (JDK 9+)
	 * or "[Loaded a.B from ...]" (JDK 8).
	 */
	private static final Pattern CLASS_LOAD_LINE = Pattern.compile(
			"^(?:\\[[^\\]]*\\])*\\[class,load\\]\\s+(\\S+)\\s|^\\[Loaded (\\S+) ");

	/**
	 * Entry point of the forked JVM: the headless scenario whose class loading is measured.
	 * args[0] is the network to load, args[1] the file to save it to.
	 */
	public static class HeadlessMain {
		public static void main(String[] args) throws Exception {
			if (!GraphicsEnvironment.isHeadless()) {
				throw new IllegalStateException("Expected java.awt.headless=true");
			}
			NetIO io = new NetIO();
			ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(new File(args[0]));
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			((TreeVariable) net.getNode("A")).addFinding(0);
			algorithm.propagate();
			float posterior = ((TreeVariable) net.getNode("T")).getMarginalAt(0);
			if (Math.abs(posterior - 0.05f) > 0.0001f) {
				throw new IllegalStateException("Unexpected P(T=yes|A=yes)=" + posterior);
			}
			io.save(new File(args[1]), net);
			// XMLBIF reads and writes the node hierarchy too (#66)
			File xml = new File(args[1] + ".xml");
			new XMLBIFIO().save(xml, net);
			if (new XMLBIFIO().load(xml).getNodeCount() != net.getNodeCount()) {
				throw new IllegalStateException("XMLBIF round trip lost nodes");
			}
			xml.delete();
			System.out.println(SUCCESS_MARKER);
		}
	}

	/** Classes loaded by the forked JVM, grouped by the counts this test checks. */
	static class LoadedClasses {
		final Set<String> swing = new TreeSet<String>();
		final Set<String> awt = new TreeSet<String>();
		final Set<String> unbbayesGui = new TreeSet<String>();
		String output;
	}

	/**
	 * Runs {@link HeadlessMain} in a headless JVM with -verbose:class and collects the loaded classes.
	 */
	static LoadedClasses runHeadless() throws Exception {
		File netFile = new File(HeadlessSwingClassCountTest.class.getResource("/testCases/asia.net").toURI());
		File savedFile = File.createTempFile("HeadlessSwingClassCountTest", ".net");
		savedFile.deleteOnExit();

		List<String> command = new ArrayList<String>();
		command.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
		command.add("-Djava.awt.headless=true");
		command.add("-verbose:class");
		command.add("-cp");
		command.add(System.getProperty("java.class.path"));
		command.add(HeadlessMain.class.getName());
		command.add(netFile.getAbsolutePath());
		command.add(savedFile.getAbsolutePath());
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.redirectErrorStream(true);
		// no display is available to the child process
		builder.environment().remove("DISPLAY");
		Process process = builder.start();

		LoadedClasses loaded = new LoadedClasses();
		StringBuilder otherOutput = new StringBuilder();
		BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"));
		try {
			String line;
			while ((line = reader.readLine()) != null) {
				Matcher matcher = CLASS_LOAD_LINE.matcher(line);
				if (!matcher.find()) {
					otherOutput.append(line).append('\n');
					continue;
				}
				String className = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
				if (className.startsWith("javax.swing.")) {
					loaded.swing.add(className);
				} else if (className.startsWith("java.awt.")) {
					loaded.awt.add(className);
				} else if (className.startsWith("unbbayes.gui.") || className.startsWith("unbbayes.draw.")
						|| className.startsWith("unbbayes.controller.")) {
					loaded.unbbayesGui.add(className);
				}
			}
		} finally {
			reader.close();
		}
		assertTrue("Headless JVM did not finish in time", process.waitFor(120, TimeUnit.SECONDS));
		loaded.output = otherOutput.toString();
		assertEquals("Headless JVM failed:\n" + loaded.output, 0, process.exitValue());
		assertTrue("Headless scenario did not complete:\n" + loaded.output, loaded.output.contains(SUCCESS_MARKER));
		return loaded;
	}

	/**
	 * A headless load + compile + propagate + save must not load more Swing or UnBBayes GUI
	 * classes than the recorded ratchet.
	 */
	@Test
	public void testHeadlessRunDoesNotLoadMoreDesktopClasses() throws Exception {
		LoadedClasses loaded = runHeadless();
		System.out.println("HeadlessSwingClassCountTest: javax.swing=" + loaded.swing.size()
				+ " (max " + MAX_SWING_CLASSES + "), java.awt=" + loaded.awt.size()
				+ ", unbbayes gui/draw/controller=" + loaded.unbbayesGui.size()
				+ " (max " + MAX_UNBBAYES_GUI_CLASSES + ") " + loaded.unbbayesGui);

		assertTrue("A headless run now loads " + loaded.swing.size() + " javax.swing classes, more than the "
				+ MAX_SWING_CLASSES + " allowed (see #54). Loaded: " + loaded.swing,
				loaded.swing.size() <= MAX_SWING_CLASSES);
		assertTrue("A headless run now loads " + loaded.unbbayesGui.size() + " UnBBayes GUI classes, more than the "
				+ MAX_UNBBAYES_GUI_CLASSES + " allowed (see #54): " + loaded.unbbayesGui,
				loaded.unbbayesGui.size() <= MAX_UNBBAYES_GUI_CLASSES);

		if (loaded.swing.size() < MAX_SWING_CLASSES || loaded.unbbayesGui.size() < MAX_UNBBAYES_GUI_CLASSES) {
			System.out.println("HeadlessSwingClassCountTest: the counts went down; lower MAX_SWING_CLASSES to "
					+ loaded.swing.size() + " and MAX_UNBBAYES_GUI_CLASSES to " + loaded.unbbayesGui.size()
					+ " in " + HeadlessSwingClassCountTest.class.getName() + " to keep the gain.");
		}
	}
}
