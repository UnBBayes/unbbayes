package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Tests {@link ServerAddress} (issue #3475): what the screens promise about the user's data goes by it. */
public class ServerAddressTest {

	@Test
	public void thisComputer() {
		for (String url : new String[] { "http://localhost:11434/v1", " http://LOCALHOST ", "http://127.0.0.1:11434",
				"http://127.0.1.1:11434", "http://[::1]:11434/v1" }) {
			assertTrue(url, ServerAddress.isThisComputer(url));
		}
	}

	/** Names that only look like this computer, and addresses in which no computer can be found, promise nothing. */
	@Test
	public void anythingElseIsNot() {
		for (String url : new String[] { "http://192.168.1.20:11434/v1", "http://lab-server:11434", "http://127.example.org",
				"http://127.0.0.1.example.org", "http://localhost.example.org", "http://localhost@example.org/v1",
				"http://0.0.0.0:11434", "localhost:11434/v1", "http://", "", null }) {
			assertFalse(url, ServerAddress.isThisComputer(url));
		}
	}

	@Test
	public void theSameServer() {
		assertEquals("localhost:11434", ServerAddress.server("http://127.0.0.1:11434/v1"));
		assertEquals("localhost:11434", ServerAddress.server(" http://LocalHost:11434"));
		assertEquals("lab-server:80", ServerAddress.server("http://Lab-Server/v1"));
		assertEquals("example.org:443", ServerAddress.server("https://example.org/v1"));
		assertNull(ServerAddress.server("http://"));
		assertNull(ServerAddress.server(null));
	}

	@Test
	public void theComputerAsTyped() {
		assertEquals("lab_server", ServerAddress.host("http://lab_server:11434/v1"));
		assertEquals("192.168.1.20", ServerAddress.host(" http://192.168.1.20:11434/v1 "));
		assertEquals("example.org", ServerAddress.host("http://localhost@example.org/v1"));
		for (String url : new String[] { "h", "https:", "https://", "my address", "http://my address/v1", "", null }) {
			assertNull(url, ServerAddress.host(url));
		}
	}
}
