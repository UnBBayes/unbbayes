package unbbayes.learning.bench;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The networks of the benchmark (issue #828), from the bnlearn Bayesian network repository
 * (https://www.bnlearn.com/bnrepository/, by Marco Scutari).
 * <p>
 * Five of them are bundled in the plug-in's jar (#1895): Sachs, Child, Insurance, Hailfinder and Win95pts, the
 * copies the gallery ships in {@code examples/gallery/bnlearn/} (#1894). Prof. Marco Scutari, bnlearn's author,
 * permitted their redistribution (permission from M. Scutari by email, 14 Dec 2026). Their parameters come from
 * the HUJI Bayesian network repository (Gal Elidan, https://www.cs.huji.ac.il/w~galel/Repository/) for
 * Insurance, Hailfinder and Win95pts, from Spiegelhalter and Cowell (1992) for Child, and, for Sachs, from
 * bnlearn's re-learning on the data of K. Sachs, O. Perez, D. Pe'er, D. A. Lauffenburger and G. P. Nolan,
 * "Causal protein-signaling networks derived from multiparameter single-cell data", Science 308:523-529 (2005).
 * The citations and attributions of each file are in {@code examples/gallery/bnlearn/README.md}, which the jar
 * carries next to them. {@link #load(String)} reads them with no network access and checks each file's SHA-256
 * against the value pinned here, the same as {@code examples/gallery/bnlearn/gallery.yaml}.
 * <p>
 * Asia and Alarm are not bundled (the repository's own copies of them are not bnlearn's, and Alarm's numbers
 * differ). {@link #loadOrDownload(String, File)} downloads them, only when asked, into a cache folder, in Hugin
 * {@code .net} format, and checks the {@code .net.gz} file against its SHA-256 digest, so every run uses the same
 * files.
 */
public final class BenchmarkNetworks {

	/** The repository's base address; a network is at {@code BASE + name + "/" + name + ".net.gz"}. */
	public static final String BASE = "https://www.bnlearn.com/bnrepository/";

	/** Where the bundled files are on the class path. */
	static final String RESOURCES = "/unbbayes/learning/bench/bnlearn/";

	/** The networks of the benchmark's default run, smallest first. */
	private static final List<String> DEFAULT = Collections
			.unmodifiableList(Arrays.asList("asia", "sachs", "child", "insurance", "alarm"));

	/** Bundled name -&gt; SHA-256 of its {@code .net} file, as in {@code examples/gallery/bnlearn/gallery.yaml}. */
	private static final Map<String, String> BUNDLED = new LinkedHashMap<String, String>();
	static {
		BUNDLED.put("sachs", "96c3e9cb586879dafa552a4ce17cc47751ef8ffc1b7283b590999c40badc9fa7");
		BUNDLED.put("child", "73575a195da2c01787e229ffc312c17eec0ca37c9d6f045073bd2a23a31a1406");
		BUNDLED.put("insurance", "218529b2a7fdc6890f956595d26254e197c37dc7c33273db3d12b3d8e97eb13c");
		BUNDLED.put("hailfinder", "c4ebbee6558f8f753ff11c24f19bbac34a0bbd7f37e07b00d766a94d5f32c686");
		BUNDLED.put("win95pts", "fcaf1383d06cbb9dd8845e310d8a881c50382786a989293577c829ab80ffe3ae");
	}

	/** Downloaded name -&gt; SHA-256 of the {@code .net.gz} file, as downloaded on 2026-12-07. */
	private static final Map<String, String> DOWNLOADED = new LinkedHashMap<String, String>();
	static {
		DOWNLOADED.put("asia", "6a33b310ba39f7ea237bd4430ce1da423bb83446bc25e0ae32b168ba025f3008");
		DOWNLOADED.put("alarm", "bb4f862efaee9ee0d979066ee043353c4426d5f2cf665faee5722fb866efb5f6");
	}

	private BenchmarkNetworks() {
	}

	/** @return the networks of the benchmark's default run, smallest first. */
	public static List<String> names() {
		return DEFAULT;
	}

	/** @return the networks bundled in the jar, which {@link #load(String)} reads offline. */
	public static List<String> bundled() {
		return Collections.unmodifiableList(new ArrayList<String>(BUNDLED.keySet()));
	}

	/** @return true if the network is bundled in the jar. */
	public static boolean isBundled(String name) {
		return BUNDLED.containsKey(name);
	}

	/**
	 * Returns a bundled network, read from the class path, with no network access.
	 *
	 * @param name one of {@link #bundled()}.
	 * @throws IOException if the network is not bundled (Asia and Alarm: see {@link #loadOrDownload(String, File)}),
	 *                     or the bundled file's digest is not the expected one.
	 */
	public static ProbabilisticNetwork load(String name) throws IOException {
		String digest = BUNDLED.get(name);
		if (digest == null) {
			if (DOWNLOADED.containsKey(name)) {
				throw new IOException(name + " is not bundled: download bnlearn's copy explicitly"
						+ " (LearningBenchmark --download true, or BenchmarkNetworks.loadOrDownload)");
			}
			throw unknown(name);
		}
		byte[] bytes = resource(name + ".net");
		check(name + ".net in the jar", bytes, digest);
		File net = File.createTempFile(name, ".net");
		try {
			Files.write(net.toPath(), bytes);
			return read(net, name);
		} finally {
			net.delete();
		}
	}

	/**
	 * Returns a network: a bundled one from the class path, any other downloaded into {@code cache} first if it is
	 * not there. This is the only path that uses the network.
	 *
	 * @param name  one of {@link #names()} or {@link #bundled()}.
	 * @param cache the folder that keeps downloaded files.
	 * @throws IOException if the download fails or a file's digest is not the expected one.
	 */
	public static ProbabilisticNetwork loadOrDownload(String name, File cache) throws IOException {
		if (BUNDLED.containsKey(name)) {
			return load(name);
		}
		String digest = DOWNLOADED.get(name);
		if (digest == null) {
			throw unknown(name);
		}
		File gz = new File(cache, name + ".net.gz");
		if (!gz.isFile()) {
			if (!cache.isDirectory() && !cache.mkdirs()) {
				throw new IOException("cannot create " + cache);
			}
			download(new URL(BASE + name + "/" + name + ".net.gz"), gz);
		}
		check(gz.getPath(), Files.readAllBytes(gz.toPath()), digest);
		File net = new File(cache, name + ".net");
		try (InputStream in = new GZIPInputStream(Files.newInputStream(gz.toPath()));
				OutputStream out = new FileOutputStream(net)) {
			copy(in, out);
		}
		return read(net, name);
	}

	/**
	 * The former name of {@link #loadOrDownload(String, File)}, kept for programs that call it.
	 *
	 * @deprecated use {@link #load(String)} for a bundled network, or {@link #loadOrDownload(String, File)}.
	 */
	@Deprecated
	public static ProbabilisticNetwork load(String name, File cache) throws IOException {
		return loadOrDownload(name, cache);
	}

	private static IllegalArgumentException unknown(String name) {
		List<String> known = new ArrayList<String>(DEFAULT);
		for (String b : BUNDLED.keySet()) {
			if (!known.contains(b)) {
				known.add(b);
			}
		}
		return new IllegalArgumentException("unknown network " + name + "; known: " + known);
	}

	private static void check(String what, byte[] bytes, String digest) throws IOException {
		String actual = sha256(bytes);
		if (!actual.equals(digest)) {
			throw new IOException(what + " has SHA-256 " + actual + ", expected " + digest
					+ ". Delete a downloaded file to download it again, or update the digest in a reviewed change"
					+ " if the file changed.");
		}
	}

	private static byte[] resource(String file) throws IOException {
		try (InputStream in = BenchmarkNetworks.class.getResourceAsStream(RESOURCES + file)) {
			if (in == null) {
				throw new IOException(RESOURCES + file + " is not on the class path");
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			copy(in, out);
			return out.toByteArray();
		}
	}

	private static ProbabilisticNetwork read(File net, String name) throws IOException {
		ProbabilisticNetwork ret = (ProbabilisticNetwork) new NetIO().load(net);
		ret.setName(name);
		return ret;
	}

	private static void download(URL url, File target) throws IOException {
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		connection.setConnectTimeout(30000);
		connection.setReadTimeout(60000);
		connection.setRequestProperty("User-Agent", "unbbayes-learning-benchmark");
		if (connection.getResponseCode() != 200) {
			throw new IOException(url + " answered " + connection.getResponseCode());
		}
		File partial = new File(target.getPath() + ".part");
		try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(partial)) {
			copy(in, out);
		}
		if (!partial.renameTo(target)) {
			throw new IOException("cannot rename " + partial + " to " + target);
		}
	}

	private static void copy(InputStream in, OutputStream out) throws IOException {
		byte[] buffer = new byte[8192];
		int read;
		while ((read = in.read(buffer)) > 0) {
			out.write(buffer, 0, read);
		}
	}

	/** @return the lower-case hexadecimal SHA-256 digest of the bytes. */
	static String sha256(byte[] bytes) {
		try {
			StringBuilder ret = new StringBuilder();
			for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) {
				ret.append(String.format("%02x", b));
			}
			return ret.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
