package unbbayes.simulation.montecarlo.yaml;

import static org.junit.Assert.*;


import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import unbbayes.simulation.montecarlo.yaml.run.Main;

public class TestMain {
	private String playbooksFolder = null;
	private String outputFolderAll = null;
	private boolean autoarrange = true;
	
	
	private int numberOfMCInteraction;

	@Before
	public void setUp() throws Exception {

		playbooksFolder = "resources/yaml/usecase2/playbookdb";
		outputFolderAll= "resources/exercise2-all/";
		
		
		numberOfMCInteraction = 1000;

	}

	@Test
	@Ignore("Ignoring test because it won't pass -- resource files excluded due to security policy")
	public void testMainModeAll() {
		boolean result = Main.runAllPlaybooks(playbooksFolder, outputFolderAll, numberOfMCInteraction, autoarrange);
		assertTrue(result);
				
		
	}
	
	

}
