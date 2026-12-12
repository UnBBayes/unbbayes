package unbbayes.server.springframework.boot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ImportResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

import unbbayes.server.springframework.boot.rest.UnBBayesRestController;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
@TestPropertySource(locations = { "classpath:application-test.properties" })
@ImportResource("classpath:beans.xml")
@ComponentScan(basePackages = { "unbbayes.server.springframework.boot.rest" })
class UnBBayesRestApplicationTest {

	private Logger logger = LoggerFactory.getLogger(UnBBayesRestApplicationTest.class);

	@Autowired
	private TestRestTemplate restTemplate;

	@Autowired
	private UnBBayesRestController controller;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeAll
	static void setUpBeforeClass() throws Exception {
		// No set up required
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterAll
	static void tearDownAfterClass() throws Exception {
		// No set up required
	}

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeEach
	void setUp() throws Exception {
		// No set up required
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterEach
	void tearDown() throws Exception {
		// No set up required
	}

	/**
	 * Test method for
	 * {@link unbbayes.server.springframework.boot.rest.UnBBayesRestController#index()}.
	 */
	@Test
	final void testIndex() {
		logger.debug("Sending a get request to the root/index...");
		String ret = restTemplate.getForObject("/", String.class);
		logger.debug("Root/index returned: {}", ret);
		assertFalse(ret.trim().isEmpty());
		// the page's tags carry attributes (<html lang="en">, <body class=...>), so look for the tag names
		assertTrue(ret.contains("<html"));
		assertTrue(ret.contains("</html>"));
		assertTrue(ret.contains("<body"));
		assertTrue(ret.contains("</body>"));
	}

	/**
	 * Test method for
	 * {@link unbbayes.server.springframework.boot.rest.UnBBayesRestController#initialize(java.util.Optional)}.
	 */
	@Test
	final void testInitialize() throws Exception {

		logger.debug("Sending an empty get request to ./initialize");
		String ret = restTemplate.getForObject("/initialize", String.class);
		logger.debug("Request returned: {}", ret);

		assertFalse(ret.trim().isEmpty());
		assertTrue(new JSONObject(ret).has("id"));

		logger.debug("Sending an empty post request to ./initialize");

		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.TEXT_PLAIN);

		HttpEntity<String> request = new HttpEntity<String>("", headers);

		// Test the post message to /run
		ResponseEntity<String> response = restTemplate.postForEntity("/initialize", request, String.class);

		// the return status must be "OK" (200)
		assertEquals(200, response.getStatusCode().value());

		// the content should be a JSON like '{"success":true}'
		logger.debug("Request returned: {}", response);
		assertTrue(new JSONObject(response.getBody()).has("id"));

		// each call creates its own network
		String firstId = String.valueOf(new JSONObject(ret).get("id"));
		String secondId = String.valueOf(new JSONObject(response.getBody()).get("id"));
		assertNotEquals(firstId, secondId);

		// a NET specification in the body is loaded into the new network
		String net = "net\n{\n}\nnode A\n{\n label = \"A\";\n states = (\"yes\" \"no\");\n}\n"
				+ "potential (A)\n{\n data = ( 0.3 0.7 );\n}\n";
		response = restTemplate.postForEntity("/initialize", new HttpEntity<String>(net, headers), String.class);
		assertEquals(200, response.getStatusCode().value());
		String netId = String.valueOf(new JSONObject(response.getBody()).get("id"));
		assertNotNull(controller.getNetwork(netId));
		assertNotNull(controller.getNetwork(netId).getNode("A"));
		assertNull(controller.getNetwork(firstId).getNode("A"));

		// clean up
		for (String id : new String[] { firstId, secondId, netId }) {
			assertEquals("true", new JSONObject(restTemplate.getForObject("/dispose?id=" + id, String.class)).get("success"));
		}
	}

	/**
	 * Test method for
	 * {@link unbbayes.server.springframework.boot.rest.UnBBayesRestController#dispose(java.util.Optional)}.
	 */
	@Test
	final void testDispose() throws Exception {
		String id = String.valueOf(new JSONObject(restTemplate.getForObject("/initialize", String.class)).get("id"));
		assertNotNull(controller.getNetwork(id));

		// disposing a network frees it
		assertEquals("true", new JSONObject(restTemplate.getForObject("/dispose?id=" + id, String.class)).get("success"));
		assertNull(controller.getNetwork(id));

		// it can't be disposed twice
		assertEquals("false", new JSONObject(restTemplate.getForObject("/dispose?id=" + id, String.class)).get("success"));

		// without an id, every network is disposed
		String id1 = String.valueOf(new JSONObject(restTemplate.getForObject("/initialize", String.class)).get("id"));
		String id2 = String.valueOf(new JSONObject(restTemplate.getForObject("/initialize", String.class)).get("id"));
		assertEquals("true", new JSONObject(restTemplate.getForObject("/dispose", String.class)).get("success"));
		assertNull(controller.getNetwork(id1));
		assertNull(controller.getNetwork(id2));
	}

}
