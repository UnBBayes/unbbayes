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

/**
 * Installs the {@code mebn-learning} program without a terminal (#3017): downloads its {@link ProgramFile}, compares its SHA-256 with the
 * built-in one, and only then hands the file itself to {@code uv tool install}. It never asks uv for the name {@code mebn-learning}: UnBBayes
 * publishes nothing on PyPI, so anyone could take that name there. The program's libraries do come from PyPI. No Swing here.
 */
class ProgramInstaller {

	/** Hears how far it is, on the thread that installs. */
	interface Progress {
		/** @param percent how much has arrived, or -1 when the size isn't known */
		void downloading(int percent);

		void installing();
	}

	/** Nothing was installed, or uv didn't finish. The message is the last line of the output. */
	static final class Failure extends Exception {
		private static final long serialVersionUID = 1L;
		private final boolean wrongFile;
		private final String details;

		Failure(boolean wrongFile, String lastLine, String details) {
			super(lastLine);
			this.wrongFile = wrongFile;
			this.details = details;
		}

		/** @return whether the download isn't the published file */
		boolean isWrongFile() {
			return wrongFile;
		}

		/** @return what was done, and everything uv said */
		String getDetails() {
			return details;
		}
	}

	private static final int MILLIS = 30000;
	/** Far more than the program needs: a wrong answer must not fill the disk. */
	private static final long MOST_BYTES = 50L << 20;

	private final ProgramFile file;
	private final List<File> places;
	private final boolean windows;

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
	 * Downloads, checks and installs the program. Blocks until it is done.
	 *
	 * @return the installed program
	 * @throws Failure when it isn't installed
	 */
	File install(Progress progress) throws Failure {
		StringBuilder details = new StringBuilder("mebn-learning ").append(file.getVersion()).append('\n').append(file.getUrl()).append('\n');
		File dir = null;
		try {
			dir = Files.createTempDirectory("mebn-learning-").toFile(); // only this user can write in it
			File wheel = new File(dir, file.getName());
			String digest = download(wheel, progress);
			details.append("SHA-256: ").append(digest).append('\n');
			if (!file.is(digest)) {
				throw new Failure(true, "", details.toString());
			}
			File uv = findUv();
			if (uv == null) {
				throw new IOException("uv is no longer there");
			}
			progress.installing();
			run(dir, details, uv.getPath(), "tool", "install", wheel.getPath());
			File program = new File(run(dir, details, uv.getPath(), "tool", "dir", "--bin"), windows ? ProgramLocator.PROGRAM + ".exe" : ProgramLocator.PROGRAM);
			if (!program.isFile() || !program.canExecute()) {
				throw new IOException(program + " is missing");
			}
			return program;
		} catch (IOException e) {
			String why = e.getClass() == IOException.class ? e.getMessage() : e.getClass().getSimpleName() + ": " + e.getMessage();
			throw new Failure(false, why, details.append(why).append('\n').toString());
		} finally {
			if (dir != null) {
				new File(dir, file.getName()).delete();
				dir.delete();
			}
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
			OutputStream out = new FileOutputStream(to);
			try {
				byte[] part = new byte[1 << 16];
				for (int n; (n = in.read(part)) >= 0;) {
					arrived += n;
					if (arrived > MOST_BYTES) {
						throw new IOException(file.getUrl() + ": too large");
					}
					sha256.update(part, 0, n);
					out.write(part, 0, n);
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

	/** @return the last line the command printed */
	private static String run(File dir, final StringBuilder details, String... command) throws IOException {
		details.append("> ").append(String.join(" ", command)).append('\n');
		final String[] last = { "" };
		int code = new PipelineProcess(Arrays.asList(command), dir).run(new PipelineProcess.LineSink() {
			public void line(String line) {
				details.append(line).append('\n');
				if (!line.trim().isEmpty()) {
					last[0] = line.trim();
				}
			}
		});
		if (code != 0) {
			throw new IOException(last[0].isEmpty() ? "uv: " + code : last[0]);
		}
		return last[0];
	}
}
