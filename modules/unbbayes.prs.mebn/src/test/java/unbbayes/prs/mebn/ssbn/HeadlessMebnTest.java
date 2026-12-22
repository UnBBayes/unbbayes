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
import unbbayes.prs.mebn.ssbn.HeadlessMebn.ErrorCode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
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

	/** The JSON of the plainest call: the fixed parts character for character, the hashes against the files' own. */
	@Test
	public void jsonShape() throws Exception {
		Result r = ask(vehicles, none(), new Question("ObjectType", "Obj1"));
		String json = r.toJson();
		String modelHash = HeadlessMebn.sha256(java.nio.file.Files.readAllBytes(new File(VEHICLES, "VehicleIdentification.ubf").toPath()));
		String kbHash = HeadlessMebn.sha256(java.nio.file.Files.readAllBytes(new File(VEHICLES, "VehicleIdentification.plm").toPath()));
		String noFindings = HeadlessMebn.sha256(new byte[0]);
		assertEquals("{\"precision\":\"float32\",\"algorithm\":\"" + HeadlessMebn.ALGORITHM + "\",\"pruningRan\":true,\"doublePosterior\":null,"
				+ "\"ssbn\":{\"nodes\":2,\"largestClique\":2,\"largestCliqueCells\":9,\"totalCells\":9},"
				+ "\"provenance\":{\"engineVersion\":\"" + HeadlessMebn.engineVersion() + "\",\"buildId\":\"" + HeadlessMebn.buildId()
				+ "\",\"modelSha256\":\"" + modelHash + "\",\"knowledgeBaseSha256\":\"" + kbHash + "\",\"findingsSha256\":\"" + noFindings
				+ "\"},\"answers\":[{\"node\":\"ObjectType\",\"arguments\":[\"Obj1\"],\"ssbnNode\":\"ObjectType__Obj1\","
				+ "\"states\":[\"NonVehicle\",\"Tracked\",\"Wheeled\"],\"marginals\":[0.1,0.8,0.1]}]}", json);
		assertEquals(64, modelHash.length());
		assertEquals("float32", r.getPrecision());
	}

	/** The findings' hash follows the findings, in the order given. */
	@Test
	public void findingsHashFollowsTheFindings() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		String a = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1")), q).getFindingsSha256();
		String b = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Tracked", "Rpt1")), q).getFindingsSha256();
		assertTrue(!a.equals(b));
		assertEquals(a, HeadlessMebn.sha256("ImageTypeReport(Rpt1)=Wheeled\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		assertEquals(a, ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1")), q).getFindingsSha256());
	}

	/** Pruning can be switched off and the result says whether it ran; the posteriors of a question do not change. */
	@Test
	public void pruningSwitch() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		List<Finding> image = Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1"));
		Result on = HeadlessMebn.query(vehicles, image, Arrays.asList(q), new Options());
		Result off = HeadlessMebn.query(vehicles, image, Arrays.asList(q), new Options().prune(false));
		assertTrue(on.isPruningRan());
		assertTrue(!off.isPruningRan());
		assertTrue("pruning off keeps at least the nodes pruning on keeps", off.getSsbnNodes() >= on.getSsbnNodes());
		assertArrayEquals(on.getAnswers().get(0).getMarginals(), off.getAnswers().get(0).getMarginals(), TOL);
	}

	/** The clique size in cells: a table over two three-state variables and one two-state variable has 18 cells. */
	@Test
	public void cellsAndTheCap() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		List<Finding> image = Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1"));
		Result r = HeadlessMebn.query(vehicles, image, Arrays.asList(q), null);
		assertEquals(3, r.getLargestClique());
		assertEquals(18, r.getLargestCliqueCells());
		assertTrue(r.getTotalCells() >= r.getLargestCliqueCells());
		HeadlessMebn.query(vehicles, image, Arrays.asList(q), new Options().maxCells(18)); // at the cap: allowed
		try {
			HeadlessMebn.query(vehicles, image, Arrays.asList(q), new Options().maxCells(17));
			fail("cap");
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.CELL_CAP_EXCEEDED, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("18 cells (3 variables)"));
		}
	}

	/** A time limit that is never reached changes nothing; one that is gives its own code (here 1 ms, then the next call works). */
	@Test
	public void timeLimit() throws Exception {
		Question q = new Question("OperatorSpecies", "ST1");
		String plain = ask(starTrek, none(), q).toJson();
		assertEquals(plain, HeadlessMebn.query(starTrek, none(), Arrays.asList(q), new Options().timeoutMillis(60000)).toJson());
		try {
			HeadlessMebn.query(starTrek, none(), Arrays.asList(q), new Options().timeoutMillis(1));
			// a very fast machine may finish in 1 ms: then the answer is the plain one, which is also correct
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.TIMEOUT, e.getCode());
		}
		assertEquals(plain, ask(starTrek, none(), q).toJson()); // waits for the engine's thread, then answers
	}

	/** Bad input gives a code and a message that names what is wrong, never a stack trace or a silent drop. */
	@Test
	public void badInputIsReported() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		expect(ErrorCode.UNKNOWN_NODE, "unknown resident node Nope", vehicles, Arrays.asList(finding("Nope", "true", "Obj1")), q);
		expect(ErrorCode.BAD_ARGUMENTS, "2 arguments expected, 1 given", vehicles, Arrays.asList(finding("Speed", "Fast", "Obj1")), q);
		expect(ErrorCode.UNKNOWN_ENTITY, "unknown entity Rpt9", vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt9")), q);
		expect(ErrorCode.UNKNOWN_STATE, "unknown state Heavy", vehicles, Arrays.asList(finding("ImageTypeReport", "Heavy", "Rpt1")), q);
		expect(ErrorCode.BAD_ARGUMENTS, "Query on ObjectType: 1 arguments expected, 2 given", vehicles, none(), new Question("ObjectType", "Obj1", "Obj2"));
		expect(ErrorCode.UNKNOWN_NODE, "Query on unknown resident node Nope", vehicles, none(), new Question("Nope", "Obj1"));
		expect(ErrorCode.UNKNOWN_ENTITY, "unknown entity Obj9", vehicles, none(), new Question("ObjectType", "Obj9"));
		try {
			HeadlessMebn.query(vehicles, none(), Collections.<Question>emptyList());
			fail("no question");
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.BAD_INPUT, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("No question"));
		}
		try {
			HeadlessMebn.load(new File("does-not-exist.ubf"));
			fail("no file");
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.BAD_INPUT, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("No such UBF file"));
		}
	}

	/** A finding that contradicts the file's facts (CloakMode(ST1) is false there) is an error, and the model stays usable. */
	@Test
	public void contradictingFindingIsAnErrorAndTheNextCallStillWorks() throws Exception {
		Question q = new Question("OperatorSpecies", "ST1");
		expect(ErrorCode.SSBN_FAILED, "could not be built", starTrek, Arrays.asList(finding("CloakMode", "true", "ST1")), q);
		check(ask(starTrek, none(), q).getAnswers().get(0), "OperatorSpecies__ST1",
				Arrays.asList("Absurd", "Cardassian", "Friend", "Klingon", "Romulan", "Unknown"),
				0.9604024, 0.0092134, 0.01005642, 0.008773951, 0.008330231, 0.0032236502);
	}

	/** The labelled double-precision posterior: off by default; on, it is within float steps of the float32 one and of the hand calculation. */
	@Test
	public void doublePosterior() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		List<Finding> image = Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1"));
		Answer plain = ask(vehicles, image, q).getAnswers().get(0);
		assertEquals(null, plain.getDoubleMarginals());
		Result r = HeadlessMebn.query(vehicles, image, Arrays.asList(q), new Options().doublePosterior(true));
		assertTrue(r.isDoublePosterior());
		Answer a = r.getAnswers().get(0);
		assertEquals(null, a.getDoubleError());
		// the tables hold float32 numbers (0.1f is 0.10000000149...), so the double answer is within 1e-7 of the exact fractions
		assertArrayEquals(new double[] { 1 / 31.0, 20 / 31.0, 10 / 31.0 }, a.getDoubleMarginals(), 1e-7);
		assertArrayEquals(a.getMarginals(), a.getDoubleMarginals(), TOL);
		assertArrayEquals("float32 answer unchanged", plain.getMarginals(), a.getMarginals(), 0);
		assertTrue(r.toJson(), r.toJson().contains("\"doublePosterior\":\"" + HeadlessMebn.DOUBLE_LABEL + "\""));
		assertTrue(r.toJson(), r.toJson().contains("\"doubleMarginals\":["));
		// StarTrek: a four-node SSBN with a clique of three
		Answer st = HeadlessMebn.query(starTrek, none(), Arrays.asList(new Question("OperatorSpecies", "ST1")),
				new Options().doublePosterior(true)).getAnswers().get(0);
		assertArrayEquals(st.getMarginals(), st.getDoubleMarginals(), TOL);
	}

	/** Entities of the call: a new object is queried, then it is gone from the model. */
	@Test
	public void entitiesOfTheCall() throws Exception {
		Question q = new Question("ObjectType", "Obj9");
		expect(ErrorCode.UNKNOWN_ENTITY, "unknown entity Obj9", vehicles, none(), q);
		java.util.Map<String, List<String>> entities = new java.util.LinkedHashMap<String, List<String>>();
		entities.put("Object", Arrays.asList("Obj9"));
		Result r = HeadlessMebn.query(vehicles, entities, none(), Arrays.asList(q), null);
		assertEquals("ObjectType__Obj9", r.getAnswers().get(0).getSsbnNode());
		assertEquals(null, vehicles.getMebn().getObjectEntityContainer().getEntityInstanceByName("Obj9"));
		expect(ErrorCode.UNKNOWN_ENTITY, "unknown entity Obj9", vehicles, none(), q);
		entities.clear();
		entities.put("Spaceship", Arrays.asList("X"));
		try {
			HeadlessMebn.query(vehicles, entities, none(), Arrays.asList(q), null);
			fail("unknown type");
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.UNKNOWN_TYPE, e.getCode());
		}
	}

	private static void expect(ErrorCode code, String messagePart, Model model, List<Finding> findings, Question... questions) {
		try {
			HeadlessMebn.query(model, findings, Arrays.asList(questions));
			fail("expected an error with " + messagePart);
		} catch (HeadlessMebnException e) {
			assertEquals(e.getMessage(), code, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains(messagePart));
		}
	}
}
