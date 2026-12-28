package unbbayes.web.sbn.springframework.boot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Starts the packaged server with <code>java -jar</code>, as a user does, and asks it for its first page (#3120).
 * <p>
 * The other tests run from the class path, so they can't see a fault of the packaging. With Spring Boot 2.7.18 the
 * jar kept only one of the libraries' <code>META-INF/spring.factories</code> files, and the server ended at once
 * without a message and with exit code 0.
 * <p>
 * The jar is made in Maven's <code>package</code> phase, after the tests. So this test needs an earlier
 * <code>mvn -DskipTests package</code> and is skipped without one. On GitHub the build packages first, and there a
 * missing jar is a failure.
 */
class PackagedServerTest {

	/** How long the server may take to start; it needs about 2 seconds. */
	private static final Duration START_LIMIT = Duration.ofSeconds(60);

	/** The output of the server, for the message of a failure. */
	@TempDir
	Path folder;

	@Test
	void theJarStartsAndAnswers() throws Exception {
		Path jar = packagedJar();
		boolean onGitHub = "true".equals(System.getenv("GITHUB_ACTIONS"));
		assertTrue(jar != null || !onGitHub, "no packaged jar in target: the build must package the module before its tests");
		assumeTrue(jar != null, "no packaged jar in target; run mvn -DskipTests package first");

		int port = freePort();
		File output = folder.resolve("server.log").toFile();
		String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
		Process server = new ProcessBuilder(java, "-Djava.awt.headless=true", "-jar", jar.toString(), "--server.port=" + port,
				"--server.address=127.0.0.1").redirectErrorStream(true).redirectOutput(output).start();
		try {
			HttpResponse<String> answer = firstAnswer(server, URI.create("http://127.0.0.1:" + port + "/"), output);
			assertEquals(200, answer.statusCode());
			assertTrue(answer.body().contains("Welcome to UnBBayes-SBN web interface."), answer.body());
		} finally {
			// wait for the end, so that the temporary folder can be deleted on Windows too
			server.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
		}
	}

	/** Asks until the server answers. Fails as soon as the server has ended, or when the time is over. */
	private static HttpResponse<String> firstAnswer(Process server, URI page, File output) throws Exception {
		HttpClient client = HttpClient.newHttpClient();
		HttpRequest request = HttpRequest.newBuilder(page).timeout(Duration.ofSeconds(10)).build();
		long end = System.nanoTime() + START_LIMIT.toNanos();
		while (System.nanoTime() < end) {
			if (!server.isAlive()) {
				return fail("the server ended with exit code " + server.exitValue() + " and wrote:\n" + Files.readString(output.toPath()));
			}
			try {
				return client.send(request, HttpResponse.BodyHandlers.ofString());
			} catch (IOException notYet) {
				Thread.sleep(100);
			}
		}
		return fail("no answer after " + START_LIMIT.toSeconds() + " seconds; the server wrote:\n" + Files.readString(output.toPath()));
	}

	/** The jar with all libraries in Maven's <code>target</code> folder, or null if the module wasn't packaged. */
	private static Path packagedJar() throws IOException {
		try (DirectoryStream<Path> jars = Files.newDirectoryStream(Path.of("target"), "*-jar-with-dependencies.jar")) {
			for (Path jar : jars) {
				return jar.toAbsolutePath();
			}
		}
		return null;
	}

	/** A port that is free now. */
	private static int freePort() throws IOException {
		try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			return socket.getLocalPort();
		}
	}
}
