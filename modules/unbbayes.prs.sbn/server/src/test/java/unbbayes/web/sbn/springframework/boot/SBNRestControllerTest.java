package unbbayes.web.sbn.springframework.boot;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.util.UriUtils;

/**
 * 
 * This is a JUnit test for the HTTP/REST API of UnBBayes-SBN.
 * 
 * @author Shou Matsumoto
 *
 */
@SpringBootTest
@AutoConfigureMockMvc
class SBNRestControllerTest {

	@Autowired
	private MockMvc mvc;

	/**
	 * Tests the access to the root index.
	 * 
	 * @throws Exception
	 */
	@Test
	void testIndex() throws Exception {
		mvc.perform(MockMvcRequestBuilders.get("/").accept(MediaType.APPLICATION_JSON)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Welcome to UnBBayes-SBN web interface.")));
	}

	/**
	 * Tests the access to the main functionalities:
	 * <ol>
	 * <li>/load</li>
	 * <li>/compile</li>
	 * <li>/propagate</li>
	 * <li>/marginals</li>
	 * <li>/dispose</li>
	 * </ol>
	 * 
	 * @throws Exception
	 */
	@Test
	void test() throws Exception {

		// load the network as a string in NET format
		String netString = Files.readString(Path.of(getClass().getResource("/DEF.net").toURI()));

		// encode to URL-friendly format
		netString = UriUtils.encode(netString, StandardCharsets.UTF_8);

		ResultActions result = mvc
				.perform(MockMvcRequestBuilders.get("/load?net=" + netString).accept(MediaType.APPLICATION_JSON));
		result.andExpect(status().isOk()).andExpect(content().string(not(emptyOrNullString())));

		// extract the net ID
		String netID = result.andReturn().getResponse().getContentAsString();

		// compile the network
		mvc.perform(MockMvcRequestBuilders.get("/compile?netID=" + netID).accept(MediaType.TEXT_PLAIN_VALUE))
				.andExpect(status().isOk());

		// prepare evidence
		CSVFormat csvFormat = CSVFormat.DEFAULT.withDelimiter(',').withQuote('"');
		String evidence = "\"E\",\"true\"";

		// insert and propagate evidence
		mvc.perform(MockMvcRequestBuilders.get("/propagate?netID=" + netID + "&evidence=" + evidence)
				.accept(MediaType.TEXT_PLAIN_VALUE)).andExpect(status().isOk());

		// query the marginals after propagation
		result = mvc.perform(MockMvcRequestBuilders.get("/marginals?netID=" + netID).accept(MediaType.TEXT_PLAIN_VALUE))
				.andExpect(status().isOk()).andExpect(content().string(not(emptyOrNullString())));
		// obtain the posterior marginals
		String marginalsCSV = result.andReturn().getResponse().getContentAsString();
		CSVParser parser = CSVParser.parse(new InputStreamReader(new ByteArrayInputStream(marginalsCSV.getBytes())),
				csvFormat);
		List<CSVRecord> records = parser.getRecords();
		// must have at least 1 entry
		assertFalse(records.isEmpty());
		// 3 columns: Node name, state, probability
		assertEquals(3, records.get(0).size());

		// query the marginals again
		result = mvc.perform(MockMvcRequestBuilders.get("/marginals?netID=" + netID).accept(MediaType.TEXT_PLAIN_VALUE))
				.andExpect(status().isOk()).andExpect(content().string(not(emptyOrNullString())));
		marginalsCSV = result.andReturn().getResponse().getContentAsString();
		parser = CSVParser.parse(new InputStreamReader(new ByteArrayInputStream(marginalsCSV.getBytes())), csvFormat);
		// must have at least 1 entry
		assertFalse(records.isEmpty());
		// 3 columns: Node name, state, probability
		assertEquals(3, records.get(0).size());

		// dispose this network
		mvc.perform(MockMvcRequestBuilders.get("/dispose?netID=" + netID).accept(MediaType.TEXT_PLAIN_VALUE))
				.andExpect(status().isOk());

		// All requests should fail (indicate a bad request)
		// after the network with this ID is disposed
		mvc.perform(MockMvcRequestBuilders.get("/marginals?netID=" + netID).accept(MediaType.TEXT_PLAIN_VALUE))
				.andExpect(status().isBadRequest());
		mvc.perform(MockMvcRequestBuilders.get("/compile?netID=" + netID).accept(MediaType.TEXT_PLAIN_VALUE))
				.andExpect(status().isBadRequest());
		mvc.perform(MockMvcRequestBuilders.get("/propagate?netID=" + netID).accept(MediaType.TEXT_PLAIN_VALUE))
				.andExpect(status().isBadRequest());
	}

	/**
	 * Concurrent /load requests with different networks must each get back their
	 * own network (#315).
	 * 
	 * @throws Exception
	 */
	@Test
	void testConcurrentLoad() throws Exception {
		final String base = Files.readString(Path.of(getClass().getResource("/DEF.net").toURI()));
		final int n = 16;
		java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(n);
		try {
			java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
			List<java.util.concurrent.Future<String>> futures = new java.util.ArrayList<>();
			for (int i = 0; i < n; i++) {
				final int idx = i;
				futures.add(pool.submit(() -> {
					// rename nodes D, E, F to D<idx>, E<idx>, F<idx>
					String net = base.replaceAll("\\b([DEF])\\b", "$1" + idx);
					start.await();
					String netID = mvc
							.perform(MockMvcRequestBuilders
									.post("/load").param("net", UriUtils.encode(net, StandardCharsets.UTF_8))
									.accept(MediaType.APPLICATION_JSON))
							.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
					return mvc.perform(MockMvcRequestBuilders.get("/marginals?netID=" + netID)
							.accept(MediaType.TEXT_PLAIN_VALUE)).andExpect(status().isOk()).andReturn().getResponse()
							.getContentAsString();
				}));
			}
			start.countDown();
			for (int i = 0; i < n; i++) {
				String marginals = futures.get(i).get(60, java.util.concurrent.TimeUnit.SECONDS);
				// every line is "<node>,<state>,<probability>" and node names end with the index
				for (String line : marginals.split("\\R")) {
					if (!line.isBlank()) {
						String node = line.split(",")[0];
						org.junit.jupiter.api.Assertions.assertTrue(node.matches("[DEF]" + i),
								"Network " + i + " was mixed up with another one: " + marginals);
					}
				}
			}
		} finally {
			pool.shutdownNow();
		}
	}

}
