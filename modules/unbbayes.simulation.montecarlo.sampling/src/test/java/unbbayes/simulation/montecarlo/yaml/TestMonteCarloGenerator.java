package unbbayes.simulation.montecarlo.yaml;

import static org.junit.Assert.*;

import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.montecarlo.yaml.control.MissionManager;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Playbook;
import unbbayes.simulation.montecarlo.yaml.utils.tools.BNUtils;
import unbbayes.simulation.montecarlo.yaml.utils.tools.MonteCarloSamplesUtils;

public class TestMonteCarloGenerator {
	private MissionManager man = null;
	private String missionFolder = null;
	private String sampleDestFolder=null;

	@Before
	public void setUp() throws Exception {
		missionFolder = "resources/yaml/usecase2/playbookdb";
		sampleDestFolder = "resources/bn/";
		

		man = new MissionManager();
	}

	@Test
	@Ignore("Ignoring test because it won't pass -- resource files excluded due to security policy")
	public void testMCGenerator() {
		String pbName="space02.yaml";
		String goalName = "SatImageIdentify";
		
		man.loadPlaybooks(missionFolder);
		Playbook pb = man.getPlaybook(pbName);
		assertNotNull(pb);
		
		ProbabilisticNetwork bn = BNUtils.generateBN(pb, goalName);
		assertNotNull(bn);
		
		sampleDestFolder =sampleDestFolder+"satimg"+"/"; 
		boolean result = MonteCarloSamplesUtils.generateSamples(bn, goalName, sampleDestFolder, 100);
		assertTrue(result);
	}

}
