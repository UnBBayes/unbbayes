package unbbayes.simulation.montecarlo.yaml;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.montecarlo.yaml.control.MissionManager;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Playbook;
import unbbayes.simulation.montecarlo.yaml.utils.tools.BNUtils;

public class TestBNGenerator {
	
	private MissionManager man=null;
	private String missionFolder = null;
	
	
	@Before
	public void setUp() throws Exception {
		
		missionFolder = "resources/yaml/usecase2/playbookdb";
		
		man = new MissionManager();
	
		
	}
	
	@Test
	@Ignore("Ignoring test because it won't pass -- resource files excluded due to security policy")
	public void bnGenerator() {
		String pbName="space02.yaml";
		String goalName = "SatImageIdentify";
		
		man.loadPlaybooks(missionFolder);
		Playbook pb = man.getPlaybook(pbName);
		assertNotNull(pb);
		
		ProbabilisticNetwork bn = BNUtils.generateBN(pb, goalName);
		assertNotNull(bn);
		
	}
	
	
	@Test
	@Ignore("Ignoring test because it won't pass -- resource files excluded due to security policy")
	public void bnSave() {
		String pbName="space02.yaml";
		String goalName = "SatImageIdentify";
		
		man.loadPlaybooks(missionFolder);
		Playbook pb = man.getPlaybook(pbName);
		assertNotNull(pb);
		
		
		ProbabilisticNetwork bn = BNUtils.generateBN(pb, goalName);
		assertNotNull(bn);
		
		
		String bnPath = "resources/bn/";
		String bnName = "satimg";
		
		
		boolean result = BNUtils.saveBN(bnPath, bnName, bn, false);
		assertTrue(result);
		
		String directory = bnPath + bnName + "/";
		String bnName_net = directory + bnName + ".net";
		String bnName_xml = directory + bnName + ".xml";
		
		File fileNET = new File(bnName_net);
		File fileXML =  new File(bnName_xml);
		
		assertTrue(fileNET.exists());
		assertTrue(fileXML.exists());
		
	}
	

}
