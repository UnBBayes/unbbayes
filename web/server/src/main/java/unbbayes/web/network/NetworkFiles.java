package unbbayes.web.network;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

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

	private NetworkFiles() {
	}

	/** The file's extension in lower case ({@code net}, {@code dne}, {@code xml}), or null if it has none we read. */
	static String readableExtension(String fileName) {
		String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
		for (String ext : List.of("net", "dne", "xml")) {
			if (lower.endsWith("." + ext)) {
				return ext;
			}
		}
		return null;
	}

	/**
	 * Reads a .net (Hugin), .dne (Netica) or .xml (XMLBIF) network.
	 *
	 * @param fileName the client's file name; only its extension is used
	 * @param content  the file's bytes
	 * @param maxNodes the most nodes a network may have here
	 */
	public static Loaded read(String fileName, byte[] content, int maxNodes) throws ActionException {
		String ext = readableExtension(fileName);
		if (ext == null) {
			throw new ActionException(ActionException.UNSUPPORTED_FORMAT, "cannot read " + fileName,
					"Send a .net, .dne or .xml (XMLBIF) file.");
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
	 * Writes a network as .net (Hugin) or .xml (XMLBIF).
	 *
	 * @param format {@code net} or {@code xml}
	 */
	public static byte[] write(ProbabilisticNetwork net, String format) throws ActionException {
		BaseIO io;
		if ("net".equals(format)) {
			io = new NetIO();
		} else if ("xml".equals(format)) {
			io = new XMLBIFIO();
		} else {
			throw new ActionException(ActionException.UNSUPPORTED_FORMAT, "cannot export as " + format,
					"Use net or xml.");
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
