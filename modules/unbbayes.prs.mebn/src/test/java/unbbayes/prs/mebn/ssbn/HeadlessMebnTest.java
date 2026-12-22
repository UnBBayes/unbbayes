package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;
import unbbayes.util.Debug;

/**
 * Issue #358, step 1 (also the first slice of the golden tests of #1771): the headless query API on the shipped UBF /
 * PR-OWL 1 examples {@code VehicleIdentification} and {@code StarTrek}, each with its PowerLoom facts.
 *
 * <p>Golden values are the posteriors of the engine's own SSBN (the one the GUI builds), written to 1e-6, the limit the float
 * marginals of the network allow. Where a hand calculation exists it is given: with one image report of type Wheeled, the
 * posterior is the prior (0.1, 0.8, 0.1) times the likelihood of that report, normalised, which is (1, 20, 10) / 31.</p>
 */
public class HeadlessMebnTest {

	private static final double TOL = 1e-6;
	private static final File VEHICLES = new File("../../examples/mebn/VehicleIdentification");
	private static final File STAR_TREK = new File("../../examples/mebn/StarTrek");

	private static Model vehicles;
	private static Model starTrek;

	@BeforeClass
	public static void load() throws Exception {
		Debug.setDebug(false);
		vehicles = HeadlessMebn.load(new File(VEHICLES, "VehicleIdentification.ubf"), new File(VEHICLES, "VehicleIdentification.plm"));
		starTrek = HeadlessMebn.load(new File(STAR_TREK, "StarTrek.ubf"), new File(STAR_TREK, "KnowledgeBase_Situation1.plm"));
	}

	private static Finding finding(String node, String state, String... args) {
		return new Finding(node, args, state);
	}

	private static List<Finding> none() {
		return Collections.<Finding>emptyList();
	}

	private static Result ask(Model model, List<Finding> findings, Question... questions) throws Exception {
		return HeadlessMebn.query(model, findings, Arrays.asList(questions));
	}

	private static void check(Answer a, String ssbnNode, List<String> states, double... marginals) {
		assertEquals(ssbnNode, a.getSsbnNode());
		assertEquals(states, a.getStates());
		assertArrayEquals(a.getStates().toString(), marginals, a.getMarginals(), TOL);
		double sum = 0;
		for (double m : a.getMarginals()) {
			sum += m;
		}
		assertEquals("marginals of " + ssbnNode + " sum to 1", 1.0, sum, TOL);
	}

	private static final List<String> TYPES = Arrays.asList("NonVehicle", "Tracked", "Wheeled");

	/** The file's own facts alone: two independent objects, one SSBN of four nodes. */
	@Test
	public void vehicleIdentificationWithoutFindings() throws Exception {
		Result r = ask(vehicles, none(), new Question("ObjectType", "Obj1"), new Question("ObjectType", "Obj2"));
		assertEquals(4, r.getSsbnNodes());
		assertEquals(2, r.getLargestClique());
		check(r.getAnswers().get(0), "ObjectType__Obj1", TYPES, 0.1, 0.8, 0.1);
		check(r.getAnswers().get(1), "ObjectType__Obj2", TYPES, 0.1, 0.1, 0.8);
	}

	/** An image report of type Wheeled: the hand calculation of the class comment. */
	@Test
	public void vehicleIdentificationWithAnImageReport() throws Exception {
		Result r = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1")), new Question("ObjectType", "Obj1"));
		assertEquals(4, r.getSsbnNodes());
		assertEquals(3, r.getLargestClique());
		check(r.getAnswers().get(0), "ObjectType__Obj1", TYPES, 1 / 31.0, 20 / 31.0, 10 / 31.0);
	}

	/** An image report of type Tracked, then one report per object: the objects are independent, so each keeps its own posterior. */
	@Test
	public void vehicleIdentificationWithReportsOnBothObjects() throws Exception {
		Question q1 = new Question("ObjectType", "Obj1");
		Result tracked = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Tracked", "Rpt1")), q1);
		assertEquals(4, tracked.getSsbnNodes());
		// likelihoods of a Tracked report (NonVehicle : Tracked : Wheeled) are 15 : 150 : 25, so (0.1, 0.8, 0.1) gives (1.5, 120, 2.5) / 124
		check(tracked.getAnswers().get(0), "ObjectType__Obj1", TYPES, 1.5 / 124, 120 / 124.0, 2.5 / 124);
		Result both = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1"), finding("ImageTypeReport", "Tracked", "Rpt2")),
				q1, new Question("ObjectType", "Obj2"));
		assertEquals(8, both.getSsbnNodes());
		check(both.getAnswers().get(0), "ObjectType__Obj1", TYPES, 1 / 31.0, 20 / 31.0, 10 / 31.0);
		// the same likelihoods on the prior (0.1, 0.1, 0.8) of Obj2 give (1.5, 15, 20) / 36.5
		check(both.getAnswers().get(1), "ObjectType__Obj2", TYPES, 1.5 / 36.5, 15 / 36.5, 20 / 36.5);
	}

	/** Two questions of different nodes share one SSBN. */
	@Test
	public void twoNodesOnOneSsbn() throws Exception {
		Result r = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1")),
				new Question("ObjectType", "Obj1"), new Question("Speed", "Obj1", "T1"));
		assertEquals(5, r.getSsbnNodes());
		check(r.getAnswers().get(0), "ObjectType__Obj1", TYPES, 1 / 31.0, 20 / 31.0, 10 / 31.0);
		check(r.getAnswers().get(1), "Speed__Obj1_T1", Arrays.asList("Fast", "Medium", "Slow", "Stationary", "VeryFast"),
				0.016129032, 0.31612903, 0.5870968, 0.06451613, 0.016129032);
	}

	/** StarTrek, situation 1: a node with six states (one is Absurd) and a four-node SSBN. */
	@Test
	public void starTrekOperatorSpecies() throws Exception {
		Result r = ask(starTrek, none(), new Question("OperatorSpecies", "ST1"));
		assertEquals(4, r.getSsbnNodes());
		assertEquals(3, r.getLargestClique());
		check(r.getAnswers().get(0), "OperatorSpecies__ST1",
				Arrays.asList("Absurd", "Cardassian", "Friend", "Klingon", "Romulan", "Unknown"),
				0.9604024, 0.0092134, 0.01005642, 0.008773951, 0.008330231, 0.0032236502);
	}

	/** StarTrek: a node the facts decide (probability 1) and one that takes its table as is. */
	@Test
	public void starTrekFactAndTable() throws Exception {
		Result r = ask(starTrek, none(), new Question("StarshipClass", "ST1"));
		assertEquals(1, r.getSsbnNodes());
		check(r.getAnswers().get(0), "StarshipClass__ST1",
				Arrays.asList("Absurd", "Cruiser", "Explorer", "Freighter", "Frigate", "WarBird"), 0, 0, 0, 1, 0, 0);
		r = ask(starTrek, none(), new Question("DangerToSelf", "ST1", "ST0"));
		check(r.getAnswers().get(0), "DangerToSelf__ST1_ST0", Arrays.asList("Hi", "Low", "Medium", "Un"), 0.2, 0.4, 0.3, 0.1);
	}

	/** One model, hundreds of calls in one JVM: same numbers every time, and no finding is left on the model. */
	@Test
	public void repeatedCallsAreIdenticalAndLeaveTheModelAsItWas() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		List<Finding> image = Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1"));
		String baseline = ask(vehicles, none(), q).toJson();
		String withImage = ask(vehicles, image, q).toJson();
		for (int i = 0; i < 100; i++) {
			assertEquals("call " + i, withImage, ask(vehicles, image, q).toJson());
			assertEquals("call " + i, baseline, ask(vehicles, none(), q).toJson());
		}
		for (MFrag f : vehicles.getMebn().getDomainMFragList()) {
			for (ResidentNode n : f.getResidentNodeList()) {
				assertTrue(n + " keeps no finding", n.getRandomVariableFindingList().isEmpty());
			}
		}
	}

	/** The JSON of the plainest call, character for character. */
	@Test
	public void jsonShape() throws Exception {
		String json = ask(vehicles, none(), new Question("ObjectType", "Obj1")).toJson();
		assertEquals("{\"ssbn\":{\"nodes\":2,\"largestClique\":2},\"answers\":[{\"node\":\"ObjectType\",\"arguments\":[\"Obj1\"],"
				+ "\"ssbnNode\":\"ObjectType__Obj1\",\"states\":[\"NonVehicle\",\"Tracked\",\"Wheeled\"],\"marginals\":[0.1,0.8,0.1]}]}", json);
	}

	/** Bad input gives a message that names what is wrong, never a stack trace. */
	@Test
	public void badInputIsReported() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		expect("unknown resident node Nope", vehicles, Arrays.asList(finding("Nope", "true", "Obj1")), q);
		expect("2 arguments expected, 1 given", vehicles, Arrays.asList(finding("Speed", "Fast", "Obj1")), q);
		expect("unknown entity Rpt9", vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt9")), q);
		expect("unknown state Heavy", vehicles, Arrays.asList(finding("ImageTypeReport", "Heavy", "Rpt1")), q);
		expect("Bad query ObjectType", vehicles, none(), new Question("ObjectType", "Obj1", "Obj2"));
		expect("Bad query Nope", vehicles, none(), new Question("Nope", "Obj1"));
		try {
			HeadlessMebn.query(vehicles, none(), Collections.<Question>emptyList());
			fail("no question");
		} catch (HeadlessMebnException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("No question"));
		}
		try {
			HeadlessMebn.load(new File("does-not-exist.ubf"));
			fail("no file");
		} catch (HeadlessMebnException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("No such UBF file"));
		}
	}

	/** A finding that contradicts the file's facts (CloakMode(ST1) is false there) is an error, and the model stays usable. */
	@Test
	public void contradictingFindingIsAnErrorAndTheNextCallStillWorks() throws Exception {
		Question q = new Question("OperatorSpecies", "ST1");
		expect("could not be built", starTrek, Arrays.asList(finding("CloakMode", "true", "ST1")), q);
		check(ask(starTrek, none(), q).getAnswers().get(0), "OperatorSpecies__ST1",
				Arrays.asList("Absurd", "Cardassian", "Friend", "Klingon", "Romulan", "Unknown"),
				0.9604024, 0.0092134, 0.01005642, 0.008773951, 0.008330231, 0.0032236502);
	}

	private static void expect(String messagePart, Model model, List<Finding> findings, Question... questions) {
		try {
			HeadlessMebn.query(model, findings, Arrays.asList(questions));
			fail("expected an error with " + messagePart);
		} catch (HeadlessMebnException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(messagePart));
		}
	}
}
