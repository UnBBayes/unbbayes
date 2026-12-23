package unbbayes.ci.coverage;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.SortedSet;
import java.util.jar.JarFile;

/**
 * Entry point of the coverage-map agent (UnBBayes#2819):
 * {@code -javaagent:coverage-map-agent.jar=jacoco=<jar>,asm=<jar>[,dir=<folder>]}, through {@code JAVA_TOOL_OPTIONS}
 * in the nightly Build.
 * <p>
 * For every test class it writes the names of the classes whose code ran, one per line, to
 * {@code target/coverage-map/<test class>.txt}. {@code tools/ci/coverage_map.py} turns these files into the map from
 * production classes to test classes.
 * <p>
 * How it works, only in a Surefire (or Failsafe) fork; any other JVM is left alone:
 * <ol>
 * <li>it starts JaCoCo (Java Code Coverage) inside the fork, with no output file of its own;</li>
 * <li>{@link SurefireHook} adds one call at the start of Surefire's own "this test class is done" method, which exists in
 * every Surefire version the modules use (2.22.0, 3.2.5, 3.5.4) and is reached by JUnit 3, 4 and 5 tests alike;</li>
 * <li>that call, {@link #testClassDone(Object)}, asks JaCoCo for what ran since the last call, and resets it.</li>
 * </ol>
 * A test class that starts another program (often a second Java) gets the line {@value #STARTED_PROCESS} as well: what
 * that program ran is not in its list, so readers of the map must always run it.
 * <p>
 * What runs between two test classes (test discovery, for example) counts for the next one.
 * <p>
 * It must never fail a build: any problem prints one {@value #PREFIX} line and the tests go on without a map.
 */
public final class CoverageAgent {

	/** Prefix of every line the agent prints. */
	public static final String PREFIX = "[coverage-map] ";
	/** Default output folder, relative to the module (the fork's working directory). */
	static final String DEFAULT_DIR = "target/coverage-map";

	/**
	 * Libraries JaCoCo leaves alone: the map is about UnBBayes's own classes, and these made the core suite take twice as
	 * long. A test checks that no production class matches ({@code tools/ci/test_coverage_map.py}).
	 */
	static final String EXCLUDES = "org.apache.*:org.junit.*:junit.*:org.hamcrest.*:org.mockito.*:net.bytebuddy.*"
			+ ":com.formdev.*:com.github.*:com.google.*:com.fasterxml.*:com.sun.*:com.mysql.*:com.hp.*"
			+ ":org.semanticweb.*:org.eclipse.*:org.objectweb.*:org.slf4j.*:ch.qos.*:org.python.*:groovy.*:kotlin.*";
	/** First line of a test class's file when it started another program, whose code this JVM cannot see. */
	static final String STARTED_PROCESS = "!started-process";

	/** JaCoCo's agent object (org.jacoco.agent.rt.IAgent), or null when it did not start. */
	private static volatile Object jacoco;
	private static volatile Method getExecutionData;
	private static volatile File dir;

	private CoverageAgent() {
	}

	/**
	 * Called by the JVM before {@code main}.
	 *
	 * @param args the agent argument string, or null
	 * @param inst the JVM's instrumentation service
	 */
	public static void premain(String args, Instrumentation inst) {
		if (!isSurefireFork(System.getProperty("sun.java.command"))) {
			return;
		}
		try {
			start(args, inst);
		} catch (Throwable t) { // a broken map must never break the tests
			log("warning: agent not started, no map from this JVM: " + t);
		}
	}

	private static void start(String args, Instrumentation inst) throws Exception {
		File jacocoJar = new File(required(args, "jacoco"));
		File asmJar = new File(required(args, "asm"));
		String out = option(args, "dir");
		dir = new File(out == null ? DEFAULT_DIR : out).getAbsoluteFile();

		// The hook needs ASM. It gets its own class loader, so the tests never see this copy of ASM instead of theirs.
		URL self = CoverageAgent.class.getProtectionDomain().getCodeSource().getLocation();
		ClassLoader isolated = new URLClassLoader(new URL[] { self, asmJar.toURI().toURL() },
				ClassLoader.getSystemClassLoader().getParent());
		inst.addTransformer((ClassFileTransformer) Class.forName("unbbayes.ci.coverage.SurefireHook", true, isolated)
				.getConstructor().newInstance(), true);
		inst.retransformClasses(ProcessBuilder.class); // a JDK class, loaded before this agent
		requireProcessHook();

		// JaCoCo's own entry point has a generated package name; its jar's manifest names it.
		String premain;
		JarFile jar = new JarFile(jacocoJar);
		inst.appendToSystemClassLoaderSearch(jar);
		premain = jar.getManifest().getMainAttributes().getValue("Premain-Class");
		ClassLoader system = ClassLoader.getSystemClassLoader();
		Class.forName(premain, true, system).getMethod("premain", String.class, Instrumentation.class).invoke(null,
				"output=none,excludes=" + EXCLUDES, inst);
		Object agent = Class.forName("org.jacoco.agent.rt.RT", true, system).getMethod("getAgent").invoke(null);
		getExecutionData = Class.forName("org.jacoco.agent.rt.IAgent", true, system).getMethod("getExecutionData",
				boolean.class);
		jacoco = agent;
	}

	/**
	 * Stops the start when a started program would go unnoticed: a test class without its {@value #STARTED_PROCESS} line would
	 * look safe to skip. No lists at all is the safe side, because a test class without one always runs.
	 */
	static void requireProcessHook() {
		if (System.clearProperty(SurefireHook.PROCESS_HOOKED) == null) {
			throw new IllegalStateException("ProcessBuilder could not be changed, so started programs would go unnoticed");
		}
	}

	/**
	 * Called by Surefire, through {@link SurefireHook}, when a test class has finished: writes its file.
	 *
	 * @param entry Surefire's report entry (TestSetReportEntry; its package differs between Surefire versions)
	 */
	public static void testClassDone(Object entry) {
		Object agent = jacoco;
		if (agent == null) {
			return;
		}
		try {
			byte[] data = (byte[]) getExecutionData.invoke(agent, true);
			SortedSet<String> lines = ExecutedClasses.read(new ByteArrayInputStream(data));
			if (System.clearProperty(SurefireHook.PROCESS_PROPERTY) != null) {
				lines.add(STARTED_PROCESS);
			}
			Method name = entry.getClass().getMethod("getSourceName");
			name.setAccessible(true);
			String testClass = (String) name.invoke(entry);
			if (testClass != null && !testClass.isEmpty()) {
				write(dir, testClass, lines);
			}
		} catch (Throwable t) {
			log("warning: a test class has no coverage data: " + t);
		}
	}

	/** Appends the classes to the test class's file; a test class that Surefire reports twice keeps both lists. */
	static void write(File dir, String testClass, SortedSet<String> classes) throws IOException {
		if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
			throw new IOException("could not create " + dir);
		}
		File file = new File(dir, testClass.replaceAll("[^A-Za-z0-9._$-]", "_") + ".txt");
		Writer w = new OutputStreamWriter(new FileOutputStream(file, true), "UTF-8");
		try {
			for (String c : classes) {
				w.write(c);
				w.write('\n');
			}
		} finally {
			w.close();
		}
	}

	/** Returns the value of a {@code key=value} in the comma-separated agent argument, or null. */
	static String option(String args, String key) {
		if (args != null) {
			for (String part : args.split(",")) {
				if (part.startsWith(key + "=")) {
					return part.substring(key.length() + 1).trim();
				}
			}
		}
		return null;
	}

	private static String required(String args, String key) {
		String value = option(args, key);
		if (value == null || !new File(value).isFile()) {
			throw new IllegalArgumentException(key + "=" + value + " names no file");
		}
		return value;
	}

	/**
	 * Returns whether the JVM's command (system property {@code sun.java.command}) is a Surefire or Failsafe fork. Same
	 * rule as the class-timeout agent's {@code Agent.isSurefireFork}.
	 */
	static boolean isSurefireFork(String command) {
		if (command == null) {
			return false;
		}
		String first = command.trim().split("\\s+")[0];
		if (first.equals("org.apache.maven.surefire.booter.ForkedBooter")) {
			return true;
		}
		String name = first.replace('\\', '/');
		name = name.substring(name.lastIndexOf('/') + 1);
		return name.startsWith("surefirebooter") && name.endsWith(".jar");
	}

	private static void log(String message) {
		System.err.println(PREFIX + message);
	}
}
