package utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import io.FileToCommandLineArgumentWrapper;

/**
 * External programs are run with one string per argument and their output is read before waiting
 * (#367). Before #367 the two callers used {@code Runtime.exec(String)} (which splits on spaces) and
 * called {@code waitFor()} before reading, so a child printing more than the pipe buffer blocked
 * forever; the timeouts below catch that.
 */
public class ProcessRunnerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static String javaExecutable() {
		return System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
	}

	private static String testClasses() throws Exception {
		return new File(BigOutputChild.class.getProtectionDomain().getCodeSource().getLocation().toURI())
				.getAbsolutePath();
	}

	/** A link to the java launcher from a folder whose name, and the link's own name, have spaces. */
	private File javaWithSpacesInPath() throws IOException {
		File folder = tmp.newFolder("Program Files");
		Path link = new File(folder, "my java").toPath();
		try {
			Files.createSymbolicLink(link, new File(javaExecutable()).toPath());
		} catch (Exception e) {
			Assume.assumeNoException(e); // no symbolic links here
		}
		return link.toFile();
	}

	private static String run(List<String> command, int[] exit) throws Exception {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		PrintStream out = new PrintStream(bytes, true, "UTF-8");
		exit[0] = ProcessRunner.run(command, out);
		out.close();
		return bytes.toString("UTF-8");
	}

	@Test(timeout = 120000)
	public void childPrintingMoreThanThePipeBufferFinishes() throws Exception {
		int[] exit = new int[1];
		String output = run(Arrays.asList(javaExecutable(), "-cp", testClasses(),
				BigOutputChild.class.getName(), "-n", "100000"), exit);
		assertEquals(0, exit[0]);
		// standard output and standard error are both read (merged)
		assertTrue(output.contains("out line 99999 "));
		assertTrue(output.contains("err line 99999 "));
	}

	@Test(timeout = 120000)
	public void exitCodeIsReturned() throws Exception {
		int[] exit = new int[1];
		run(Arrays.asList(javaExecutable(), "-cp", testClasses(), BigOutputChild.class.getName(),
				"-n", "1", "-exit", "3"), exit);
		assertEquals(3, exit[0]);
	}

	@Test
	public void splitCommandLineKeepsQuotedPartsTogether() throws Exception {
		assertEquals(Arrays.asList("C:\\Program Files\\Java\\bin\\java", "-jar", "my tool.jar"),
				ProcessRunner.splitCommandLine("\"C:\\Program Files\\Java\\bin\\java\" -jar \"my tool.jar\""));
		assertEquals(Arrays.asList("Rscript", "script.r"), ProcessRunner.splitCommandLine("  Rscript   script.r "));
		File withSpaces = tmp.newFile("a program.sh");
		assertEquals(Arrays.asList(withSpaces.getPath()), ProcessRunner.splitCommandLine(withSpaces.getPath()));
		assertEquals("C:\\Program Files\\R\\bin\\Rscript", ProcessRunner.unquote(" \"C:\\Program Files\\R\\bin\\Rscript\" "));
	}

	@Test(timeout = 120000)
	public void wrapperRunsAProgramWhosePathHasSpaces() throws Exception {
		File java = javaWithSpacesInPath();
		for (String program : new String[] {
				// quoted path followed by its own arguments, as the readme recommends
				"\"" + java.getPath() + "\" -cp \"" + testClasses() + "\" " + BigOutputChild.class.getName(),
		}) {
			FileToCommandLineArgumentWrapper wrapper = new FileToCommandLineArgumentWrapper();
			wrapper.setProgramName(program);
			wrapper.getProperties().put("label", "a value with spaces");
			PrintStream oldOut = System.out;
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			System.setOut(new PrintStream(bytes, true, "UTF-8"));
			try {
				wrapper.runProgram();
			} finally {
				System.setOut(oldOut);
			}
			String output = bytes.toString("UTF-8");
			// the value reached the child as one argument, without the quotes buildArgs() adds
			assertTrue(output.contains("=a value with spaces\n") || output.contains("=a value with spaces\r\n"));
			assertTrue(output.contains("out line 99999 "));
		}
	}

	@Test(timeout = 120000)
	public void simulatorRunsAnRscriptWhosePathHasSpaces() throws Exception {
		File java = javaWithSpacesInPath();
		// The simulator runs: <rscript program> <R script> <raw data file> <transformed data file>.
		// Stand-ins: the "R" program is the java launcher (path with spaces, quoted as the readme
		// says), and the three arguments make "java -cp <test classes> utils.BigOutputChild".
		UserActivitySimulator simulator = new UserActivitySimulator();
		simulator.setRscriptProgramName("\"" + java.getPath() + "\"");
		simulator.setRScriptName("-cp");
		simulator.setRawDataOutput(testClasses());
		simulator.setTransformedDataOutput(BigOutputChild.class.getName());
		PrintStream oldOut = System.out;
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		System.setOut(new PrintStream(bytes, true, "UTF-8"));
		try {
			simulator.generateTransformedData();
		} finally {
			System.setOut(oldOut);
		}
		assertTrue(bytes.toString("UTF-8").contains("err line 99999 "));
	}

	@Test
	public void emptyCommandIsAnError() throws Exception {
		try {
			ProcessRunner.run(new ArrayList<String>(), null);
		} catch (IOException expected) {
			return;
		}
		throw new AssertionError("expected an IOException");
	}
}
