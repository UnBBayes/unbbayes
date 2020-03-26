package unbbayes.simulation.montecarlo.yaml;

import static org.junit.Assert.*;

import java.util.Hashtable;

import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import unbbayes.simulation.montecarlo.yaml.model.scenarios.Actor;
import unbbayes.simulation.montecarlo.yaml.model.scenarios.IExeElement;
import unbbayes.simulation.montecarlo.yaml.utils.parser.ExerciseParser;

public class TestExerciseLoad {
	
	private Hashtable<String, IExeElement> exeDB;
	private String actorListFilePath;
	private String blueTeamListFilePath;
	private String redTeamListFilePath;
	private String grayTeamListFilePath;
	

	@Before
	public void setUp() throws Exception {
		actorListFilePath="resources/scenarios/initial-state-idtarget.csv";
		blueTeamListFilePath="resources/scenarios/useCase2BlueState.triples";
		redTeamListFilePath="resources/scenarios/useCase2RedState.triples";
		grayTeamListFilePath="resources/scenarios/useCase2OtherState.triples";
		
	}

	@Test
	public void testExerciseLoad() {
		exeDB = ExerciseParser.loadExerciseDB(actorListFilePath, blueTeamListFilePath, redTeamListFilePath, grayTeamListFilePath);
		assertNotNull(exeDB);
	}
	
	@Test
	@Ignore("Ignoring test because it won't pass -- resource files excluded due to security policy")
	public void testGrayTeamsLoad() {
		exeDB = ExerciseParser.loadExerciseDB(actorListFilePath, blueTeamListFilePath, redTeamListFilePath, grayTeamListFilePath);
		assertNotNull(exeDB);
		Actor actor = (Actor)exeDB.get("DT01");
		assertEquals("HVT", actor.getType());
	}
	
	@Test
	@Ignore("Ignoring test because it won't pass -- resource files excluded due to security policy")
	public void testRedTeamsLoad() {
		exeDB = ExerciseParser.loadExerciseDB(actorListFilePath, blueTeamListFilePath, redTeamListFilePath, grayTeamListFilePath);
		assertNotNull(exeDB);
		Actor actor = (Actor)exeDB.get("SAM1");
		assertEquals(37.6, actor.getLocation().getLatitude(),0.0D);
		assertEquals("RedTeam",actor.getTeam());
	}
	
	
	@Test
	@Ignore("Ignoring test because it won't pass -- resource files excluded due to security policy")
	public void testBlueTeamsLoad() {
		exeDB = ExerciseParser.loadExerciseDB(actorListFilePath, blueTeamListFilePath, redTeamListFilePath, grayTeamListFilePath);
		assertNotNull(exeDB);
		Actor ux02 = (Actor)exeDB.get("UX02");
		assertEquals(20000, ux02.getLocation().getAltitude(),0.0D);
		assertEquals(-117.7, ux02.getLocation().getLongitude(),0.0D);
		assertTrue(ux02.isAvailable());
		assertEquals("BlueTeam",ux02.getTeam());
		
		Actor sat1 = (Actor)exeDB.get("Sat01");
		assertEquals("Orbit1", sat1.getLocation().getId());
		assertTrue(sat1.getLocation().isOrbitalParams());
	}


}
