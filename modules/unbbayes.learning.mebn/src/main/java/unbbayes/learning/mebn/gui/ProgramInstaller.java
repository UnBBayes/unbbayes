package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Installs the {@code mebn-learning} program without a terminal (#3017): downloads its {@link ProgramFile}, compares its SHA-256 with the
 * built-in one, and only then hands the file itself to {@code uv tool install}. It never asks uv for the name {@code mebn-learning}: UnBBayes
 * publishes nothing on PyPI, so anyone could take that name there. The program's libraries do come from PyPI. Then the program just installed
 * fetches its Java part, which must have the built-in SHA-256 too. No Swing here.
 */
class ProgramInstaller {

	/** Hears how far it is, on the thread that installs. */
	interface Progress {
		/** @param percent how much has arrived, or -1 when the size isn't known */
		void downloading(int percent);

		void installing();

		void downloadingJavaPart();
	}

	/** What went wrong. */
	enum Reason {
		/** a file couldn't be downloaded */
		DOWNLOAD,
		/** the download isn't the published file */
		WRONG_FILE,
		/** a file couldn't be written; {@link Failure#getPlace} is the folder */
		SAVE,
		/** the program is there already, and uv didn't install it (pipx did, for example); {@link Failure#getPlace} is its folder */
		EXISTS,
		/** anything else; the last line of the output says what */
		OTHER
	}

	/** The program, or its Java part, wasn't installed. The message is the last line of the output. */
	static final class Failure extends Exception {
		private static final long serialVersionUID = 1L;
		private final Reason reason;
		private final boolean javaPart;
		private final String details;
		private final File place;

		Failure(Reason reason, boolean javaPart, String lastLine, String details) {
			this(reason, javaPart, lastLine, details, null);
		}

		Failure(Reason reason, boolean javaPart, String lastLine, String details, File place) {
			super(lastLine);
			this.place = place;
			this.reason = reason;
			this.javaPart = javaPart;
			this.details = details;
		}

		Reason getReason() {
			return reason;
		}

		/** @return whether the program is there and its Java part failed */
		boolean isJavaPart() {
			return javaPart;
		}

		/** @return the folder it is about, or null */
		File getPlace() {
			return place;
		}

		/** @return what was done, and everything uv said */
		String getDetails() {
			return details;
		}
	}

	/** The exit codes of {@code setup-java --sha256} (bridge.py). */
	private static final int EXIT_WRONG_FILE = 3, EXIT_DOWNLOAD = 4, EXIT_SAVE = 5;
	/** A program that doesn't answer by then isn't asked any longer. */
	private static final int ANSWER_MILLIS = 20000;
	/** The same, shorter in a test. */
	int answerMillis = ANSWER_MILLIS;
	/** Where the program is downloaded to. */
	File temp = new File(System.getProperty("java.io.tmpdir"));
	private static final int MILLIS = 30000;
	/** Far more than the program needs: a wrong answer must not fill the disk. */
	private static final long MOST_BYTES = 50L << 20;

	private final ProgramFile file;
	private final List<File> places;
	private final boolean windows;
	/** The program whose Java part was there when it was last asked, with the time of its file. */
	private String complete;
	/** What {@code --version} prints for a release. A development copy may print something else, and is left alone. */
	private static final Pattern VERSION = Pattern.compile("(?m)^mebn-learning ([0-9]+\\.[0-9]+\\.[0-9]+)\\s*$");
	/** The program that last told its version, with the time of its file, and what it said. */
	private String told, toldVersion;
	/** Where uv puts programs, once it has been asked. */
	private File uvPlace;

	/** The program this plug-in was built with, and this user's uv. */
	ProgramInstaller() {
		this(ProgramFile.builtIn(), places(System.getenv("PATH"), new File(System.getProperty("user.home")), System.getenv("LOCALAPPDATA"), onWindows()), onWindows());
	}

	/**
	 * @param file the program's file, or null when this plug-in has none
	 * @param places the folders uv may be in
	 */
	ProgramInstaller(ProgramFile file, List<File> places, boolean windows) {
		this.file = file;
		this.places = places;
		this.windows = windows;
	}

	private static boolean onWindows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
	}

	/**
	 * The folders of PATH, then those where uv's installers put it: a program started from the Finder or a desktop icon doesn't have the
	 * PATH of the user's terminal. A folder that isn't absolute is left out, so that nothing in the current folder is ever started.
	 */
	static List<File> places(String path, File home, String localAppData, boolean windows) {
		List<File> all = new ArrayList<File>();
		for (String dir : (path == null ? "" : path).split(File.pathSeparator)) {
			if (new File(dir).isAbsolute()) {
				all.add(new File(dir));
			}
		}
		all.add(new File(home, ".local/bin"));
		all.add(new File(home, ".cargo/bin"));
		if (!windows) {
			all.add(new File("/opt/homebrew/bin"));
			all.add(new File("/usr/local/bin"));
		} else if (localAppData != null) {
			all.add(new File(localAppData, "Microsoft/WinGet/Links"));
		}
		return all;
	}

	/** @return the program's file, or null when this plug-in can't install it */
	ProgramFile getFile() {
		return file;
	}

	/** @return the uv program, or null */
	File findUv() {
		for (File dir : places) {
			File uv = new File(dir, windows ? "uv.exe" : "uv"); // never a .bat or .cmd (#2735)
			if (uv.isFile() && uv.canExecute()) {
				return uv;
			}
		}
		return null;
	}

	/**
	 * Asks a program whether its Java part is missing, for example after an install in a terminal. Blocks until it answers. Only a program of this
	 * plug-in's version counts: another one can't use this release's Java part, and one from before 0.3.0 doesn't know the question.
	 */
	synchronized boolean isJavaPartMissing(File program) {
		if (file == null || program == null) {
			return false;
		}
		String asked = program.getPath() + '|' + program.lastModified();
		if (asked.equals(complete)) {
			return false; // the page asks each time its window is activated
		}
		Result r;
		try {
			r = run(true, null, new StringBuilder(), answerMillis, program.getPath(), "setup-java", "--check");
		} catch (IOException e) {
			return false; // a run will say what is wrong with it
		}
		if (r.code == 1 && r.last.startsWith("missing: ") && r.last.endsWith(file.getJavaName())) {
			return true;
		}
		complete = asked;
		return false;
	}

	/**
	 * Asks a program for its version (#3252). Blocks until it answers, or for {@link #answerMillis}.
	 *
	 * @return its version when it is older than this plug-in's, or null: the same, a newer one, or no answer that can be read
	 */
	synchronized String olderVersion(File program) {
		String version = file == null ? null : version(program);
		return version != null && isOlder(version, file.getVersion()) ? version : null;
	}

	/** @return the version of a program, asked once, or null when it doesn't say a release's */
	synchronized String version(File program) {
		if (program == null) {
			return null;
		}
		String asked = program.getPath() + '|' + program.lastModified();
		if (!asked.equals(told)) {
			StringBuilder said = new StringBuilder();
			Result r;
			try {
				r = run(true, null, said, answerMillis, program.getPath(), "--version");
			} catch (IOException e) {
				return null; // a run will say what is wrong with it
			}
			Matcher m = VERSION.matcher(said);
			told = asked; // also without an answer: the page asks each time its window is activated, and can't wait for it each time
			toldVersion = r.code == 0 && m.find() ? m.group(1) : null;
		}
		return toldVersion;
	}

	/** @return whether the first version comes before the second. Only the three numbers count: 0.3.0rc1 isn't older than 0.3.0 */
	static boolean isOlder(String version, String than) {
		String[] a = version.split("[^0-9]+"), b = than.split("[^0-9]+");
		for (int i = 0; i < 3; i++) {
			int c = new java.math.BigInteger(a[i]).compareTo(new java.math.BigInteger(b[i]));
			if (c != 0) {
				return c < 0;
			}
		}
		return false;
	}

	/** @return the folder uv installs programs in, or null when it can't be asked. Blocks until it answers */
	synchronized File whereUvInstalls() {
		File uv = findUv();
		if (uvPlace == null && uv != null) {
			try {
				Result r = run(false, null, new StringBuilder(), answerMillis, uv.getPath(), "tool", "dir", "--bin");
				if (r.code == 0 && new File(r.last).isAbsolute()) {
					uvPlace = new File(r.last);
				}
			} catch (IOException e) {
				return null;
			}
		}
		return uvPlace;
	}

	/**
	 * Has the program fetch its Java part, or check the one it has. Blocks until it is done.
	 *
	 * @param program the program itself, by its full path: another one may come first on the PATH
	 */
	void installJavaPart(File program, Progress progress) throws Failure {
		progress.downloadingJavaPart();
		StringBuilder details = new StringBuilder("mebn-learning ").append(file.getVersion()).append('\n');
		try {
			Result r = run(true, null, details, 0, program.getPath(), "setup-java", "--version", file.getVersion(), "--sha256", file.getJavaSha256());
			if (r.code == EXIT_SAVE) {
				// it says where its Java part would be
				String where = run(true, null, new StringBuilder(), answerMillis, program.getPath(), "setup-java", "--check").last;
				if (where.startsWith("missing: ")) {
					throw new Failure(Reason.SAVE, true, r.why(), details.toString(), new File(where.substring("missing: ".length())).getParentFile());
				}
			}
			if (r.code != 0) {
				throw new Failure(r.code == EXIT_WRONG_FILE ? Reason.WRONG_FILE : r.code == EXIT_DOWNLOAD ? Reason.DOWNLOAD : Reason.OTHER, true, r.why(),
						details.toString());
			}
		} catch (IOException e) {
			throw new Failure(Reason.OTHER, true, message(e), details.append(message(e)).append('\n').toString());
		}
	}

	private static String message(IOException e) {
		return e.getClass() == IOException.class ? e.getMessage() : e.getClass().getSimpleName() + ": " + e.getMessage();
	}

	/**
	 * Downloads, checks and installs the program, without its Java part. Blocks until it is done.
	 *
	 * @return the installed program
	 * @throws Failure when it isn't installed
	 */
	File install(Progress progress) throws Failure {
		StringBuilder details = new StringBuilder("mebn-learning ").append(file.getVersion()).append('\n').append(file.getUrl()).append('\n');
		File dir = null;
		Reason reason = Reason.OTHER;
		try {
			try {
				dir = Files.createTempDirectory(temp.toPath(), "mebn-learning-").toFile(); // only this user can write in it
			} catch (IOException e) {
				throw new SaveException(e);
			}
			File wheel = new File(dir, file.getName());
			reason = Reason.DOWNLOAD;
			String digest = download(wheel, progress);
			reason = Reason.OTHER;
			details.append("SHA-256: ").append(digest).append('\n');
			if (!file.is(digest)) {
				throw new Failure(Reason.WRONG_FILE, false, "", details.toString());
			}
			File uv = findUv();
			if (uv == null) {
				throw new IOException("uv is no longer there");
			}
			progress.installing();
			Result installed = run(false, dir, details, 0, uv.getPath(), "tool", "install", wheel.getPath());
			if (installed.code != 0) {
				if (details.indexOf(EXISTS) >= 0) {
					throw new Failure(Reason.EXISTS, false, installed.why(), details.toString(), new File(uv(dir, details, uv.getPath(), "tool", "dir", "--bin")));
				}
				throw new IOException(installed.why());
			}
			File program = new File(uv(dir, details, uv.getPath(), "tool", "dir", "--bin"), windows ? ProgramLocator.PROGRAM + ".exe" : ProgramLocator.PROGRAM);
			if (!program.isFile() || !program.canExecute()) {
				throw new IOException(program + " is missing");
			}
			return program;
		} catch (SaveException e) {
			String why = message((IOException) e.getCause());
			throw new Failure(Reason.SAVE, false, why, details.append(why).append('\n').toString(), temp);
		} catch (IOException e) {
			throw new Failure(reason, false, message(e), details.append(message(e)).append('\n').toString());
		} finally {
			if (dir != null) {
				new File(dir, file.getName()).delete();
				dir.delete();
			}
		}
	}

	/** What uv says when it finds a program it didn't install where it wants to put this one; it leaves that one as it is. */
	private static final String EXISTS = "Executable already exists";

	/** The file couldn't be written, which isn't a failed download (#3252). */
	private static final class SaveException extends IOException {
		private static final long serialVersionUID = 1L;

		SaveException(IOException cause) {
			super(cause);
		}
	}

	private static OutputStream open(File to) throws SaveException {
		try {
			return new FileOutputStream(to);
		} catch (IOException e) {
			throw new SaveException(e);
		}
	}

	private static void write(OutputStream out, byte[] part, int n) throws SaveException {
		try {
			out.write(part, 0, n);
		} catch (IOException e) {
			throw new SaveException(e);
		}
	}

	/** @return the SHA-256 of what was written, in lower case */
	private String download(File to, Progress progress) throws IOException {
		progress.downloading(-1);
		URLConnection c = new URL(file.getUrl()).openConnection(); // follows a redirect only from https to https
		c.setConnectTimeout(MILLIS);
		c.setReadTimeout(MILLIS);
		if (c instanceof HttpURLConnection && ((HttpURLConnection) c).getResponseCode() != HttpURLConnection.HTTP_OK) {
			throw new IOException(file.getUrl() + ": HTTP " + ((HttpURLConnection) c).getResponseCode());
		}
		MessageDigest sha256;
		try {
			sha256 = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e); // every Java has it
		}
		long size = c.getContentLengthLong(), arrived = 0;
		InputStream in = c.getInputStream();
		try {
			OutputStream out = open(to);
			try {
				byte[] part = new byte[1 << 16];
				for (int n; (n = in.read(part)) >= 0;) {
					arrived += n;
					if (arrived > MOST_BYTES) {
						throw new IOException(file.getUrl() + ": too large");
					}
					sha256.update(part, 0, n);
					write(out, part, n);
					progress.downloading(size > 0 ? (int) Math.min(100, 100 * arrived / size) : -1);
				}
			} finally {
				out.close();
			}
		} finally {
			in.close();
		}
		StringBuilder hex = new StringBuilder();
		for (byte b : sha256.digest()) {
			hex.append(String.format("%02x", b));
		}
		return hex.toString();
	}

	/** @return the last line uv printed */
	private static String uv(File dir, StringBuilder details, String... command) throws IOException {
		Result r = run(false, dir, details, 0, command);
		if (r.code != 0) {
			throw new IOException(r.why());
		}
		return r.last;
	}

	/** How a command ended. */
	private static final class Result {
		final int code;
		final String last;

		Result(int code, String last) {
			this.code = code;
			this.last = last;
		}

		String why() {
			return last.isEmpty() ? "exit " + code : last;
		}
	}

	/**
	 * @param ours whether the command is mebn-learning, and not uv
	 * @param millis how long it may take, or 0 for as long as it needs
	 */
	private static Result run(boolean ours, File dir, final StringBuilder details, final long millis, String... command) throws IOException {
		details.append("> ").append(String.join(" ", command)).append('\n');
		final String[] last = { "" };
		final PipelineProcess process = new PipelineProcess(Arrays.asList(command), dir, ours);
		java.util.Timer timer = null;
		if (millis > 0) {
			timer = new java.util.Timer(true);
			timer.schedule(new java.util.TimerTask() {
				@Override
				public void run() {
					process.cancel();
				}
			}, millis);
		}
		int code;
		try {
			code = process.run(new PipelineProcess.LineSink() {
			public void line(String line) {
				details.append(line).append('\n');
				if (!line.trim().isEmpty()) {
					last[0] = line.trim();
				}
			}
			});
		} finally {
			if (timer != null) {
				timer.cancel();
			}
		}
		return new Result(code, last[0]);
	}
}
