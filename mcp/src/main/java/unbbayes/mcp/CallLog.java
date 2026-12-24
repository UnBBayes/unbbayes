package unbbayes.mcp;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The optional record of tool calls (#1981): one JSON line per {@code tools/call}, added to a file. Some clients keep no
 * record of the calls a model made, and an evaluation needs one. It is off unless the user names a file with
 * {@code --call-log} or {@value ServerConfig#CALL_LOG_ENV}.
 * <br/><br/>
 * A line has the time (UTC), the tool, the status, the duration and the <b>names</b> of the arguments:
 * <pre>{"time":"2026-12-24T16:20:05.123Z","tool":"query","status":"ok","ms":12,"args":["evidence","targets"]}</pre>
 * Networks can be private, so the arguments' values are left out unless the user asks for them
 * ({@code --call-log-args}), and the answers and the error messages, which can quote a network, always are.
 * <br/><br/>
 * The log never gets in the way of a call: if the file can't be written, the server says so once on stderr and goes on.
 */
final class CallLog {

	private final Path file;
	private final boolean values;
	/** Set after the first failure, so that a full disk gives one warning and not one per call. */
	private boolean warned;

	/**
	 * Makes the file if it is missing, so that a wrong path is reported at the start and not at the first call.
	 *
	 * @param file   where the lines are added; what is there already stays
	 * @param values whether to add the arguments' values to each line
	 */
	CallLog(Path file, boolean values) {
		this.file = file;
		this.values = values;
		try {
			create();
			// opening it also finds a folder, or a file this user may not write
			try (OutputStream out = Files.newOutputStream(file, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
				if (!endsWithLineBreak()) {
					out.write('\n');
				}
			}
		} catch (IOException | RuntimeException e) {
			warn(e);
		}
	}

	/** Makes the file readable by its owner only, where the file system knows owners: with values, it holds what a user typed. */
	private void create() throws IOException {
		try {
			if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
				Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
			} else {
				Files.createFile(file);
			}
		} catch (FileAlreadyExistsException e) {
			// add to it
		}
	}

	/** Whether a new line can be added as it is; not so after a line that an editor, or a stopped program, left open. */
	private boolean endsWithLineBreak() throws IOException {
		try (SeekableByteChannel in = Files.newByteChannel(file, StandardOpenOption.READ)) {
			if (in.size() == 0) {
				return true;
			}
			ByteBuffer last = ByteBuffer.allocate(1);
			in.position(in.size() - 1).read(last);
			return last.get(0) == '\n';
		}
	}

	/**
	 * Adds one line. Calls can come from several threads in HTTP mode, so lines are written one at a time.
	 *
	 * @param tool      the name the client asked for, also when there is no such tool
	 * @param arguments the call's arguments; null for none
	 * @param known     the names of the arguments that the tool has. A model can put a node's name where an argument belongs,
	 *                  so other names are only counted, in {@code unknownArgs}
	 * @param error     the error's code, or null if the call worked
	 * @param millis    how long the call took
	 */
	synchronized void add(String tool, JSONObject arguments, Set<String> known, String error, long millis) {
		JSONObject given = arguments == null ? new JSONObject() : arguments;
		Set<String> names = new TreeSet<String>(given.keySet());
		names.retainAll(known);
		int unknown = given.length() - names.size();
		// written by hand because a JSONObject keeps no order, and people read these lines
		StringBuilder line = new StringBuilder("{\"time\":")
				.append(JSONObject.quote(Instant.now().truncatedTo(ChronoUnit.MILLIS).toString()))
				.append(",\"tool\":").append(JSONObject.quote(tool))
				.append(",\"status\":").append(error == null ? "\"ok\"" : "\"error\",\"error\":" + JSONObject.quote(error))
				.append(",\"ms\":").append(millis)
				.append(",\"args\":").append(new JSONArray(names));
		if (unknown > 0) {
			line.append(",\"unknownArgs\":").append(unknown);
		}
		if (values) {
			line.append(",\"values\":").append(given);
		}
		line.append("}\n");
		// opened for each line: the file can be moved away or deleted while the server runs (create() then makes it again, for
		// its owner only), and nothing is lost if it is killed
		try {
			create();
			try (OutputStream out = Files.newOutputStream(file, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
				out.write(line.toString().getBytes(StandardCharsets.UTF_8));
			}
		} catch (IOException | RuntimeException e) {
			warn(e);
		}
	}

	private void warn(Exception e) {
		if (!warned) {
			warned = true;
			System.err.println("unbbayes-mcp: the call log " + file + " can't be written, and the server goes on without it: " + e);
		}
	}
}
