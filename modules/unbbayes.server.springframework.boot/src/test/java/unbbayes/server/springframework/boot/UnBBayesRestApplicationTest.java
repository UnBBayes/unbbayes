package unbbayes.server.springframework.boot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
@TestPropertySource(locations = { "classpath:application-test.properties" })
@ImportResource("classpath:beans.xml")
@ComponentScan(basePackages = { "unbbayes.server.springframework.boot.rest" })
class UnBBayesRestApplicationTest {

	private Logger logger = LoggerFactory.getLogger(UnBBayesRestApplicationTest.class);

	@Autowired
	private TestRestTemplate restTemplate;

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
		assertTrue(ret.contains("<html>"));
		assertTrue(ret.contains("<body>"));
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

		fail("Not implemented yet");
	}

	/**
	 * Test method for
	 * {@link unbbayes.server.springframework.boot.rest.UnBBayesRestController#dispose(java.util.Optional)}.
	 */
	@Test
	final void testDispose() {
		fail("Not implemented yet");
	}

}
