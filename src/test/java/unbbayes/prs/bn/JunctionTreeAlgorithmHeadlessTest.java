package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import unbbayes.io.NetIO;

/**
 * Checks that {@link JunctionTreeAlgorithm} works without any GUI (issue #40):
 * compiling and propagating a network must not need a window, a mediator, or
 * a display, and the algorithm must not touch Swing.
 */
public class JunctionTreeAlgorithmHeadlessTest {

	/** Line printed by {@link HeadlessMain} when everything went well. */
	private static final String SUCCESS_MARKER = "HEADLESS-JT-OK";

	/**
	 * @return the asia network used in these tests.
	 */
	private static File getAsiaFile() throws Exception {
		return new File(JunctionTreeAlgorithmHeadlessTest.class.getResource("/testCases/asia.net").toURI());
	}

	/**
	 * Compiles asia.net, adds a finding, propagates and resets, with no mediator.
	 * Used both in-process and by {@link HeadlessMain} in a forked headless JVM.
	 * @return P(T = yes | A = yes) after propagation.
	 */
	static float compileAndPropagate(File netFile) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(netFile);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		float prior = ((TreeVariable) net.getNode("T")).getMarginalAt(0);

		// visited Asia = yes
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();
		float posterior = ((TreeVariable) net.getNode("T")).getMarginalAt(0);
		if (!(posterior > prior)) {
			throw new IllegalStateException("Evidence was not propagated: prior=" + prior + ", posterior=" + posterior);
		}

		algorithm.reset();
		float afterReset = ((TreeVariable) net.getNode("T")).getMarginalAt(0);
		if (Math.abs(afterReset - prior) > 0.0001) {
			throw new IllegalStateException("Reset did not restore prior: " + afterReset + " != " + prior);
		}
		return posterior;
	}

	/**
	 * Entry point of the forked JVM started by {@link #testCompileAndPropagateInHeadlessJVM()}.
	 */
	public static class HeadlessMain {
		public static void main(String[] args) throws Exception {
			if (!GraphicsEnvironment.isHeadless()) {
				throw new IllegalStateException("Expected java.awt.headless=true");
			}
			float posterior = compileAndPropagate(new File(args[0]));
			System.out.println("P(T=yes|A=yes)=" + posterior);
			System.out.println(SUCCESS_MARKER);
		}
	}

	/**
	 * Compiling and propagating with no mediator works in this JVM and gives the expected values
	 * (P(T=yes|A=yes) = 0.05 in the asia network).
	 */
	@Test
	public void testCompileAndPropagateWithoutMediator() throws Exception {
		assertEquals(0.05f, compileAndPropagate(getAsiaFile()), 0.0001f);
	}

	/**
	 * Compiling and propagating works in a separate JVM started with
	 * java.awt.headless=true and without DISPLAY (so no window can be created).
	 */
	@Test
	public void testCompileAndPropagateInHeadlessJVM() throws Exception {
		List<String> command = new ArrayList<String>();
		command.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
		command.add("-Djava.awt.headless=true");
		command.add("-cp");
		command.add(System.getProperty("java.class.path"));
		command.add(HeadlessMain.class.getName());
		command.add(getAsiaFile().getAbsolutePath());

		ProcessBuilder builder = new ProcessBuilder(command);
		builder.redirectErrorStream(true);
		// make sure no display is available to the child process
		builder.environment().remove("DISPLAY");
		Process process = builder.start();

		ByteArrayOutputStream output = new ByteArrayOutputStream();
		InputStream in = process.getInputStream();
		byte[] buffer = new byte[8192];
		int read;
		while ((read = in.read(buffer)) >= 0) {
			output.write(buffer, 0, read);
		}
		assertTrue("Headless JVM did not finish in time", process.waitFor(120, TimeUnit.SECONDS));
		String out = output.toString("UTF-8");

		assertEquals("Headless JVM failed:\n" + out, 0, process.exitValue());
		assertTrue("Headless JVM did not compile/propagate:\n" + out, out.contains(SUCCESS_MARKER));
	}

	/**
	 * The bytecode of {@link JunctionTreeAlgorithm} must not refer to Swing nor to
	 * GUI classes (the GUI code was moved to unbbayes.gui.option.JunctionTreeAlgorithmGUIListener).
	 * Note: this checks the algorithm class only; the GUI references of the other core classes
	 * are tracked by unbbayes.architecture.CoreGuiDependencyAllowListTest (#65).
	 */
	@Test
	public void testAlgorithmBytecodeHasNoGuiReferences() throws Exception {
		InputStream in = JunctionTreeAlgorithm.class.getResourceAsStream("JunctionTreeAlgorithm.class");
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int read;
		while ((read = in.read(buffer)) >= 0) {
			bytes.write(buffer, 0, read);
		}
		in.close();
		// class names in the constant pool are stored as (modified) UTF-8 strings like "javax/swing/JPanel"
		String classFile = new String(bytes.toByteArray(), "ISO-8859-1");
		assertFalse("JunctionTreeAlgorithm refers to Swing", classFile.contains("javax/swing/"));
		assertFalse("JunctionTreeAlgorithm refers to GUI classes", classFile.contains("unbbayes/gui/"));
		assertFalse("JunctionTreeAlgorithm refers to AWT containers", classFile.contains("java/awt/Container"));
	}
}
