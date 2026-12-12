package unbbayes.learning.bench;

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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The networks of the benchmark (issue #828), from the bnlearn Bayesian network repository
 * (https://www.bnlearn.com/bnrepository/). They are not kept in the repository: their licences
 * vary by source, so they are downloaded at run time, in Hugin {@code .net} format, into a cache
 * folder, and checked against the SHA-256 digests below, so every run uses the same files.
 */
public final class BenchmarkNetworks {

	/** The repository's base address; a network is at {@code BASE + name + "/" + name + ".net.gz"}. */
	public static final String BASE = "https://www.bnlearn.com/bnrepository/";

	/** Name -&gt; SHA-256 of the {@code .net.gz} file, as downloaded on 2026-12-07. */
	private static final Map<String, String> DIGESTS = new LinkedHashMap<String, String>();
	static {
		DIGESTS.put("asia", "6a33b310ba39f7ea237bd4430ce1da423bb83446bc25e0ae32b168ba025f3008");
		DIGESTS.put("sachs", "3aa4b51d4ac5dc402a0ae4a5bc081136305dc68d93c522334f6abe5ececb2f1d");
		DIGESTS.put("child", "4697e600b0099bef5f2e554052c15ed2d1e289300f31e54cfad162d556a095ea");
		DIGESTS.put("insurance", "f2904bc5db503397e99d64b46f2935a6a817c377ccd4b9d4946272a132f50c73");
		DIGESTS.put("alarm", "bb4f862efaee9ee0d979066ee043353c4426d5f2cf665faee5722fb866efb5f6");
	}

	private BenchmarkNetworks() {
	}

	/** @return the names of the benchmark's networks, smallest first. */
	public static List<String> names() {
		return Arrays.asList(DIGESTS.keySet().toArray(new String[0]));
	}

	/**
	 * Returns a network, downloading it into {@code cache} first if it is not there.
	 *
	 * @param name  one of {@link #names()}.
	 * @param cache the folder that keeps downloaded files.
	 * @throws IOException if the download fails or the file's digest is not the expected one.
	 */
	public static ProbabilisticNetwork load(String name, File cache) throws IOException {
		String digest = DIGESTS.get(name);
		if (digest == null) {
			throw new IllegalArgumentException("unknown network " + name + "; known: " + names());
		}
		File gz = new File(cache, name + ".net.gz");
		if (!gz.isFile()) {
			if (!cache.isDirectory() && !cache.mkdirs()) {
				throw new IOException("cannot create " + cache);
			}
			download(new URL(BASE + name + "/" + name + ".net.gz"), gz);
		}
		String actual = sha256(Files.readAllBytes(gz.toPath()));
		if (!actual.equals(digest)) {
			throw new IOException(gz + " has SHA-256 " + actual + ", expected " + digest
					+ ". Delete it to download it again, or update the digest if the repository changed the file.");
		}
		File net = new File(cache, name + ".net");
		try (InputStream in = new GZIPInputStream(Files.newInputStream(gz.toPath()));
				OutputStream out = new FileOutputStream(net)) {
			copy(in, out);
		}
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
