package utils;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs an external program (#367). The program and each argument are passed as separate strings
 * through {@link ProcessBuilder}, so paths with spaces work, and the child's output (standard output
 * and standard error, merged) is read until the child closes it before waiting for the exit code, so
 * a child that prints more than the pipe buffer cannot block.
 */
public final class ProcessRunner {

	private ProcessRunner() {
	}

	/**
	 * Runs the command, copies its output (standard output and standard error, merged) to the
	 * given stream line by line, and returns its exit code.
	 * @param command the program followed by its arguments, one string each
	 * @param out where the child's output goes (for example {@link System#out})
	 * @return the child's exit code
	 */
	public static int run(List<String> command, PrintStream out) throws IOException, InterruptedException {
		if (command == null || command.isEmpty()) {
			throw new IOException("No program to run");
		}
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.redirectErrorStream(true);
		Process process = builder.start();
		process.getOutputStream().close();
		BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
		try {
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				if (out != null) {
					out.println(line);
				}
			}
		} finally {
			reader.close();
		}
		return process.waitFor();
	}

	/**
	 * Removes one pair of surrounding double quotes, if there is one. Configuration files and the
	 * readme quote program paths that contain spaces, like {@code "C:\Program Files\R\bin\Rscript"}.
	 */
	public static String unquote(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
			return trimmed.substring(1, trimmed.length() - 1);
		}
		return trimmed;
	}

	/**
	 * Splits a program given as one string (a program, maybe followed by arguments) into the
	 * program and its arguments. If the whole string (without surrounding quotes) names an existing
	 * file, it is one program path even if it has spaces. Otherwise it is split on whitespace, and
	 * double quotes group a part that contains spaces, like
	 * {@code "C:\Program Files\Java\bin\java" -jar tool.jar}.
	 */
	public static List<String> splitCommandLine(String commandLine) {
		List<String> parts = new ArrayList<String>();
		if (commandLine == null) {
			return parts;
		}
		String whole = unquote(commandLine);
		if (!whole.isEmpty() && new File(whole).isFile()) {
			parts.add(whole);
			return parts;
		}
		StringBuilder current = new StringBuilder();
		boolean inQuotes = false;
		boolean hasToken = false;
		for (int i = 0; i < commandLine.length(); i++) {
			char c = commandLine.charAt(i);
			if (c == '"') {
				inQuotes = !inQuotes;
				hasToken = true;
			} else if (Character.isWhitespace(c) && !inQuotes) {
				if (hasToken) {
					parts.add(current.toString());
					current.setLength(0);
					hasToken = false;
				}
			} else {
				current.append(c);
				hasToken = true;
			}
		}
		if (hasToken) {
			parts.add(current.toString());
		}
		return parts;
	}
}
