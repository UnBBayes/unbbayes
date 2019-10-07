package unbbayes.example;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm;
import unbbayes.util.Debug;

/**
 * Very basic tests for {@link TextModeRunner}
 * @author cardialfly
 */
public class TextModeRunnerTest {

	/**
	 * Test method for {@link unbbayes.example.TextModeRunner#main(java.lang.String[])}.
	 * @throws URISyntaxException 
	 * @throws IOException 
	 */
	@Test
	public void testMain() throws URISyntaxException, IOException {
		Debug.setDebug(true);

		File outFile = File.createTempFile("output", ".txt");
		
		// load specified network, write probs to output, and write json to <outFile>.cliques.json
		String[] args = {
				"-n", 
				new File(TextModeRunner.class.getResource("/testCases/asia.net").toURI()).getAbsolutePath(),
				"-o", 
				outFile.getAbsolutePath(),
				"-json"	// generate json of cliques & separators
			};
		TextModeRunner runner = TextModeRunner.newInstance(args);
		runner.run();
		
		// check that output was generated
		assertTrue(outFile.exists());
		assertTrue(outFile.isFile());
		assertTrue(outFile.length() > 0);
		
		// check that json file was generated
		File jsonFile = new File(outFile.getAbsolutePath() + ".structure.json");
		assertTrue(jsonFile.exists());
		assertTrue(jsonFile.isFile());
		assertTrue(jsonFile.length() > 0);
		
		// make sure it's a non-empty json which can be parsed as json object
		JSONObject json = new JSONObject(new String(Files.readAllBytes(jsonFile.toPath())));
		assertNotNull(json);
		System.out.println(json.toString());
		assertFalse(json.toString(), json.toString().trim().isEmpty());
		
		// delete the json
		assertTrue(jsonFile.delete());
		assertFalse(jsonFile.exists());
		
		// delete the output (to make sure stream is closed)
		assertTrue(outFile.delete());
		assertFalse(outFile.exists());
	}
	
	/**
	 * This test is similar to {@link #testMain()},
	 * but output will be printed to console instead of temporary file,
	 * and the command line argument "-a unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm" will be used
	 * for testing the feature for changing the inference algorithm to be used.
	 */
	@Test
	public void testMainSystemOut() throws URISyntaxException, IOException {
		Debug.setDebug(true);

		// load specified network, write probs to output, and write json to <outFile>.cliques.json
		String[] args = {
				"-n", 
				new File(TextModeRunner.class.getResource("/testCases/DEF_flat.net").toURI()).getAbsolutePath(),
				"-a", 
				EqualWeightHeuristicsJunctionTreeAlgorithm.class.getName(),
				"-json"	// generate json of cliques & separators
		};
		TextModeRunner runner = TextModeRunner.newInstance(args);
		runner.run();
		
		// check that json file was generated
		File jsonFile = new File("structure.json");
		assertTrue(jsonFile.exists());
		assertTrue(jsonFile.isFile());
		assertTrue(jsonFile.length() > 0);
		
		// make sure it's a non-empty json which can be parsed as json array
		JSONObject json = new JSONObject(new String(Files.readAllBytes(jsonFile.toPath())));
		assertNotNull(json);
		System.out.println(json.toString());
		assertFalse(json.toString(), json.toString().trim().isEmpty());
		
		// delete the json
		assertTrue(jsonFile.delete());
		assertFalse(jsonFile.exists());
		
	}

}
