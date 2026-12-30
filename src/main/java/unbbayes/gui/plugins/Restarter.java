package unbbayes.gui.plugins;

import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

import unbbayes.util.Debug;

/** Starts UnBBayes again: the installed program, or the same Java with the same settings. */
final class Restarter {

	/** Set by the launcher of the installed program. */
	private static final String APP = "jpackage.app-path";

	private Restarter() {
	}

	/** @return the command for this program; null if it can't be started again */
	static List<String> getCommand() {
		List<String> settings;
		try {
			settings = ManagementFactory.getRuntimeMXBean().getInputArguments();
		} catch (RuntimeException | LinkageError e) { // a small Java can lack the management part
			Debug.println(Restarter.class, "Can't read how Java was started", e);
			settings = Collections.emptyList();
		}
		return getCommand(System.getProperties(), settings);
	}

	/** For tests: with other settings. */
	static List<String> getCommand(Properties system, List<String> settings) {
		String app = system.getProperty(APP);
		if (app != null) {
			return new File(app).canExecute() ? Collections.singletonList(app) : null;
		}
		String classes = system.getProperty("java.class.path");
		File java = new File(system.getProperty("java.home", ""), "bin/java");
		if (!java.isFile()) {
			java = new File(java.getPath() + ".exe");
		}
		if (!java.canExecute() || classes == null || classes.isEmpty()) {
			return null;
		}
		List<String> command = new ArrayList<String>();
		command.add(java.getPath());
		for (String each : settings) {
			if (!each.startsWith("-agentlib:jdwp") && !each.startsWith("-Xrunjdwp")) { // the port of a debugger is still in use
				command.add(each);
			}
		}
		if (isOwnJar(classes)) {
			// java -jar reads the manifest's Add-Exports and Add-Opens, which -cp would lose (#3359)
			command.add("-jar");
			command.add(classes);
		} else {
			command.add("-cp");
			command.add(classes);
			command.add("unbbayes.Main");
		}
		return command;
	}

	/** @return whether the class path is one jar that starts UnBBayes, as after {@code java -jar} */
	private static boolean isOwnJar(String classes) {
		if (classes.indexOf(File.pathSeparatorChar) >= 0 || !classes.endsWith(".jar")) {
			return false;
		}
		try (JarFile jar = new JarFile(classes)) {
			Manifest manifest = jar.getManifest();
			return manifest != null && "unbbayes.Main".equals(manifest.getMainAttributes().getValue(Attributes.Name.MAIN_CLASS));
		} catch (IOException e) {
			Debug.println(Restarter.class, "Can't read " + classes, e);
			return false;
		}
	}

	/** Starts it. This one has to end then. @return whether it was started */
	static boolean start(List<String> command) {
		ProcessBuilder builder = new ProcessBuilder(command).inheritIO();
		if (command.size() > 1) {
			builder.environment().remove("JAVA_TOOL_OPTIONS"); // they are among the settings already
			builder.environment().remove("JDK_JAVA_OPTIONS");
		}
		try {
			builder.start();
			return true;
		} catch (IOException e) {
			Debug.println(Restarter.class, "Can't start UnBBayes again", e);
			return false;
		}
	}
}
