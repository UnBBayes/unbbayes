package unbbayes.web.network;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionException;
import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.DneIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.LoadWarning;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Reads and writes networks as bytes, for import and export (#747). The core's readers and writers
 * work on files, so each call uses its own temporary folder and deletes it afterwards; nothing the
 * client sends is ever resolved as a path. The readers are the ones {@code open_network} uses.
 */
public final class NetworkFiles {

	/** A network read from bytes, with the reader's warnings. */
	public record Loaded(ProbabilisticNetwork network, JSONArray warnings) {
	}

	/** The formats {@link #write} makes (#961): Hugin, Hugin gzipped, XMLBIF and Netica. */
	public static final List<String> EXPORT_FORMATS = List.of("net", "net.gz", "xml", "dne");

	/** The most bytes a gzipped upload may unpack to, so a small file can't fill the disk or memory. */
	static final int MAX_UNPACKED_BYTES = 32 * 1024 * 1024;

	private NetworkFiles() {
	}

	/**
	 * The file's extension in lower case ({@code net}, {@code net.gz}, {@code dne}, {@code xml}), or
	 * null if it has none we read.
	 */
	static String readableExtension(String fileName) {
		String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
		for (String ext : List.of("net.gz", "net", "dne", "xml")) {
			if (lower.endsWith("." + ext)) {
				return ext;
			}
		}
		return null;
	}

	/**
	 * Reads a .net (Hugin), .net.gz (Hugin, gzipped), .dne (Netica) or .xml (XMLBIF) network.
	 *
	 * @param fileName the client's file name; only its extension is used
	 * @param content  the file's bytes
	 * @param maxNodes the most nodes a network may have here
	 */
	public static Loaded read(String fileName, byte[] content, int maxNodes) throws ActionException {
		String ext = readableExtension(fileName);
		if (ext == null) {
			throw new ActionException(ActionException.UNSUPPORTED_FORMAT, "cannot read " + fileName,
					"Send a .net, .net.gz, .dne or .xml (XMLBIF) file.");
		}
		if (ext.equals("net.gz")) {
			content = gunzip(fileName, content);
			ext = "net";
		}
		Path folder = null;
		try {
			folder = Files.createTempDirectory("unbbayes-web-import-");
			File file = folder.resolve("network." + ext).toFile();
			Files.write(file.toPath(), content);
			FileExtensionIODelegator io = FileExtensionIODelegator.newInstance();
			io.getDelegators().add(new CountCompatibleNetIO());
			io.getDelegators().add(new DneIO());
			io.getDelegators().add(new XMLBIFIO());
			Graph graph;
			try {
				graph = io.load(file);
			} catch (Exception e) {
				throw new ActionException(ActionException.IO_ERROR, "could not read " + fileName + ": " + message(e),
						"Check that the file is a valid ." + ext + " network.", e);
			}
			if (!(graph instanceof ProbabilisticNetwork net)) {
				throw new ActionException(ActionException.UNSUPPORTED_FORMAT,
						fileName + " is not a Bayesian network or influence diagram");
			}
			if (net.getNodeCount() > maxNodes) {
				throw new ActionException(ActionException.TOO_LARGE,
						fileName + " has " + net.getNodeCount() + " nodes; the limit here is " + maxNodes);
			}
			JSONArray warnings = new JSONArray();
			List<LoadWarning> loaded = io.getLoadWarnings();
			for (LoadWarning warning : loaded == null ? Collections.<LoadWarning>emptyList() : loaded) {
				warnings.put(new JSONObject().put("code", warning.getCode()).put("node", warning.getNodeName())
						.put("line", warning.getLine()).put("message", warning.getMessage(Locale.ENGLISH)));
			}
			return new Loaded(net, warnings);
		} catch (IOException e) {
			throw new ActionException(ActionException.IO_ERROR, "could not store the upload: " + e.getMessage(), null,
					e);
		} finally {
			deleteQuietly(folder);
		}
	}

	/**
	 * Writes a network as .net (Hugin), .net.gz (Hugin, gzipped), .xml (XMLBIF) or .dne (Netica).
	 *
	 * @param format one of {@link #EXPORT_FORMATS}
	 */
	public static byte[] write(ProbabilisticNetwork net, String format) throws ActionException {
		if ("net.gz".equals(format)) {
			return gzip(write(net, "net"));
		}
		BaseIO io;
		if ("net".equals(format)) {
			io = new NetIO();
		} else if ("xml".equals(format)) {
			io = new XMLBIFIO();
		} else if ("dne".equals(format)) {
			io = new DneIO();
		} else {
			throw new ActionException(ActionException.UNSUPPORTED_FORMAT, "cannot export as " + format,
					"Use one of " + String.join(", ", EXPORT_FORMATS) + ".");
		}
		Path folder = null;
		try {
			folder = Files.createTempDirectory("unbbayes-web-export-");
			File file = folder.resolve("network." + format).toFile();
			try {
				io.save(file, net);
			} catch (Exception e) {
				throw new ActionException(ActionException.IO_ERROR, "could not write the network: " + message(e), null,
						e);
			}
			return Files.readAllBytes(file.toPath());
		} catch (IOException e) {
			throw new ActionException(ActionException.IO_ERROR, "could not write the network: " + e.getMessage(), null,
					e);
		} finally {
			deleteQuietly(folder);
		}
	}

	/** A file name for a network: its name with only letters, digits, _ and -, and the format's extension. */
	public static String fileName(ProbabilisticNetwork net, String format) {
		String name = net.getName() == null ? "" : net.getName().replaceAll("[^A-Za-z0-9_-]", "_");
		return (name.isEmpty() ? "network" : name) + "." + format;
	}

	/** Unpacks a gzipped upload, refusing one that unpacks to more than {@link #MAX_UNPACKED_BYTES}. */
	static byte[] gunzip(String fileName, byte[] content) throws ActionException {
		try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(content))) {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[64 * 1024];
			for (int n; (n = in.read(buffer)) > 0;) {
				if (out.size() + n > MAX_UNPACKED_BYTES) {
					throw new ActionException(ActionException.TOO_LARGE,
							fileName + " unpacks to more than " + MAX_UNPACKED_BYTES / (1024 * 1024) + " MB");
				}
				out.write(buffer, 0, n);
			}
			return out.toByteArray();
		} catch (IOException e) {
			throw new ActionException(ActionException.IO_ERROR, "could not unpack " + fileName + ": " + message(e),
					"Check that the file is a gzipped .net network.", e);
		}
	}

	private static byte[] gzip(byte[] content) throws ActionException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
			zip.write(content);
		} catch (IOException e) {
			throw new ActionException(ActionException.IO_ERROR, "could not compress the network: " + message(e), null, e);
		}
		return out.toByteArray();
	}

	private static String message(Exception e) {
		return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
	}

	private static void deleteQuietly(Path folder) {
		if (folder == null) {
			return;
		}
		try (Stream<Path> paths = Files.walk(folder)) {
			paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
		} catch (IOException e) {
			// a temp folder left behind is harmless
		}
	}
}
