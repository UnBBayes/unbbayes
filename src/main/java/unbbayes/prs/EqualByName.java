package unbbayes.prs;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Notes who compares two different nodes with one name through {@link Node#equals(Object)} (issue #37). Such a place stops
 * working when a node is equal only to itself, and must use {@link SameName} before.
 * <p>
 * It is off, and costs nothing, unless the environment variable {@value #FOLDER_VARIABLE} names a folder. Then each program
 * writes there <code>&lt;process id&gt;.loaded</code>, so that "no place" can be told from "never counted", and one line for each
 * place in <code>&lt;process id&gt;.txt</code>: how it compared, a tab, and its callers. {@code tools/checks/equal_by_name.py} reads the folder.
 * <p>
 * It goes away with the switch.
 */
final class EqualByName {

	/** The environment variable that names the folder. */
	static final String FOLDER_VARIABLE = "UNBBAYES_EQUAL_BY_NAME";

	/** How many callers a line names. */
	private static final int CALLERS = 7;

	private static final String FOLDER = System.getenv(FOLDER_VARIABLE);
	private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

	static {
		if (FOLDER != null) {
			try {
				new File(FOLDER).mkdirs();
				new File(FOLDER, ProcessHandle.current().pid() + ".loaded").createNewFile();
			} catch (IOException e) {
				throw new IllegalStateException("Can't write to the folder of " + FOLDER_VARIABLE + ": " + FOLDER, e);
			}
		}
	}

	private EqualByName() {
	}

	/** Loads this class, so that a program without any such place leaves its mark too. */
	static void start() {
	}

	/** Two different nodes with one name were just found equal. */
	static void found() {
		if (FOLDER == null) {
			return;
		}
		String place = place();
		if (SEEN.add(place)) {
			synchronized (EqualByName.class) {
				try (FileWriter out = new FileWriter(new File(FOLDER, ProcessHandle.current().pid() + ".txt"), true)) {
					out.write(place + "\n");
				} catch (IOException e) {
					throw new IllegalStateException("Can't write to the folder of " + FOLDER_VARIABLE + ": " + FOLDER, e);
				}
			}
		}
	}

	/** @return the method of java.* that compared (or "equals"), a tab, and the callers, the nearest first */
	private static String place() {
		return StackWalker.getInstance().walk(frames -> {
			StringBuilder callers = new StringBuilder();
			String[] through = { "equals" };
			frames.filter(frame -> {
				String type = frame.getClassName();
				if (type.equals(EqualByName.class.getName())
						|| (type.equals(Node.class.getName()) && frame.getMethodName().equals("equals"))) {
					return false;
				}
				if (type.startsWith("java.") || type.startsWith("jdk.")) {
					if (callers.length() == 0) {
						through[0] = type.substring(type.lastIndexOf('.') + 1) + "." + frame.getMethodName();
					}
					return false;
				}
				return !type.startsWith("org.junit.") && !type.startsWith("junit.") && !type.startsWith("org.apache.maven.");
			}).limit(CALLERS).forEach(frame -> callers.append(callers.length() == 0 ? "" : " < ").append(frame.getClassName())
					.append('#').append(frame.getMethodName()).append(':').append(frame.getLineNumber()));
			return through[0] + "\t" + callers;
		});
	}
}
