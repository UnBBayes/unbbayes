package unbbayes.simulation.montecarlo.yaml;


import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import unbbayes.simulation.montecarlo.yaml.control.MissionManager;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Playbook;
import unbbayes.simulation.montecarlo.yaml.utils.checker.Checker;

public class TestPlaybookGenerator {
	MissionManager man=null;
	String missionFolder = null;
	
	@Before
	public void setUp() throws Exception {
		man = new MissionManager();
		missionFolder = "resources/yaml/usecase2/playbookdb";
	}

	@Test
	@Ignore("Ignoring test because it won't pass -- resource files excluded due to security policy")
	public void testPlaybookGenerator() {
		man.loadPlaybooks(missionFolder);
		List<Playbook> pbDBList = new ArrayList<Playbook>(man.getPlaybookDatabase().values());
		Checker.checkPlaybookReport(pbDBList);
	}
}
