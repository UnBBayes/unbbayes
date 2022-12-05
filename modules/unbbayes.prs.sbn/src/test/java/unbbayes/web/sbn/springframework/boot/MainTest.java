package unbbayes.web.sbn.springframework.boot;

import static org.hamcrest.Matchers.*;
import static org.junit.Assert.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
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

/**
 * 
 * This is a JUnit test for the HTTP/REST API of UnBBayes-SBN.
 * 
 * @author Shou Matsumoto
 *
 */
@SpringBootTest
@AutoConfigureMockMvc
class MainTest {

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
				.andExpect(content().string(startsWith("Welcome to UnBBayes-SBN web interface.")));
	}

	/**
	 * Tests the access to the main functionalities:
	 * <ol>
	 * <li>/load</li>
	 * <li>/compile</li>
	 * <li>/propagate</li>
	 * <li>/marginals</li>
	 * </ol>
	 * 
	 * @throws Exception
	 */
	@Test
	void test() throws Exception {

		// load the network
		ResultActions result = mvc
				.perform(MockMvcRequestBuilders.get("/load?path=test.net").accept(MediaType.APPLICATION_JSON));
		result.andExpect(status().isOk()).andExpect(content().string(not(emptyOrNullString())));

		// extract the net ID
		String netID = result.andReturn().getResponse().getContentAsString();

		// compile the network
		mvc.perform(MockMvcRequestBuilders.get("/compile?netID=" + netID).accept(MediaType.TEXT_PLAIN_VALUE))
				.andExpect(status().isOk());

		// prepare evidence
		CSVFormat csvFormat = CSVFormat.DEFAULT.withDelimiter(',').withQuote('"');
		String evidence = "\"A\",\"true\"";

		// insert and propagate evidence
		result = mvc
				.perform(MockMvcRequestBuilders.get("/propagate?netID=" + netID + "&evidence=" + evidence)
						.accept(MediaType.TEXT_PLAIN_VALUE))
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

}
