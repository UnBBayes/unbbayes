package unbbayes.prs.mebn.ssbn;

import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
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
 * <p><b>Golden values (1e-6, the limit of the network's float marginals), derived without UnBBayes.</b> The VehicleIdentification
 * ones come from an exact enumeration of the SSBN for each object, with every table typed from the declarations in
 * {@code VehicleIdentification.owl} and the evidence of {@code VehicleIdentification.plm}: TerrainType(Rgn1) = VeryRough and
 * TerrainType(Rgn2) = Road set the ObjectType priors (0.8, 0.1, 0.1) and (0.1, 0.8, 0.1) over (Tracked, Wheeled, NonVehicle);
 * MTI(Rpt1, T0) = MTI(Rpt1, T1) = Slow and MTI(Rpt2, T0) = Medium, MTI(Rpt2, T1) = Fast weigh the two Speed nodes;
 * Weather is (0.75, 0.25). The enumeration agrees with the engine to about 1e-8. The two objects share no node, so a
 * question on one does not move the other.</p>
 *
 * <p><b>Time runs from T0 to T1 (#2419, #3311).</b> Speed(obj, T1) is conditioned on Speed(obj, T0). Loading the {@code .plm}
 * used to turn the time steps around, and these tests pinned the values of the reversed chain until that was fixed. For
 * Obj1 the MTI evidence is Slow at both times, so the direction does not change its ObjectType posteriors; for Obj2
 * (Medium, then Fast) it does.</p>
 *
 * <p><b>StarTrek</b> builds one SSBN of 30 nodes with a largest clique of 140,625 cells for any question that the file's
 * facts do not answer, which is beyond a hand calculation. Its golden checks are the ones that follow from the files alone:
 * StarshipClass(ST1) = Freighter is a fact, so P(Freighter) = 1; ZoneNature(Z1) = DeepSpace likewise; and the StarshipClass
 * table gives Freighter probability 0 under OperatorSpecies = Absurd, so P(OperatorSpecies(ST1) = Absurd) = 0. The rest
 * of the OperatorSpecies distribution is pinned as a regression value of the engine, not a derived golden.</p>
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

	// hand-derived posteriors (class comment), over (NonVehicle, Tracked, Wheeled); VehicleIdentificationByHandTest re-derives them
	static final double[] OBJ1 = { 0.0328238254, 0.949104701, 0.0180714737 };
	static final double[] OBJ2 = { 0.119121565, 0.0118849092, 0.868993526 };
	static final double[] OBJ1_WHEELED_IMAGE = { 0.0126914207, 0.917434738, 0.0698738409 };
	static final double[] OBJ1_TRACKED_IMAGE = { 0.00343561439, 0.993411868, 0.00315251773 };
	static final double[] OBJ2_TRACKED_IMAGE = { 0.0706410754, 0.0704794943, 0.85887943 };

	// Speed(Obj1, T1) with a Wheeled image, over (Fast, Medium, Slow, Stationary, VeryFast)
	static final double[] OBJ1_SPEED_T1_WHEELED_IMAGE = { 6.70276455e-04, 0.0183390198, 0.979326691, 1.60610396e-03, 5.79093262e-05 };

	/** #4424: {@code #} and {@code ?} inside a name are signs of the name. The network cut a name at #, and ? was taken for a wildcard. */
	@Test
	public void aNameWithAHashOrAQuestionMarkIsAskedAbout() throws Exception {
		String vehicles = "../../examples/mebn/VehicleIdentification/VehicleIdentification";
		String file = new String(java.nio.file.Files.readAllBytes(new java.io.File(vehicles + ".plm").toPath()), java.nio.charset.StandardCharsets.UTF_8);
		for (String name : new String[] { "a#7", "#7", "a#", "a?", "Who?" }) {
			java.io.File kb = java.io.File.createTempFile("names", ".plm");
			kb.deleteOnExit();
			java.nio.file.Files.write(kb.toPath(), file.replaceAll("\\bOBJ1\\b", "|" + name + "|").getBytes(java.nio.charset.StandardCharsets.UTF_8));
			HeadlessMebn.Model model = HeadlessMebn.load(new java.io.File(vehicles + ".ubf"), kb);
			String answer = HeadlessMebn.query(model, null, null, java.util.Arrays.asList(new HeadlessMebn.Question("ObjectType", name)),
					new HeadlessMebn.Options()).toJson();
			org.junit.Assert.assertTrue(name + ": " + answer, answer.contains("Wheeled"));
		}
	}

	/** The file's own facts alone (terrain and MTI reports): two independent objects, six nodes each. */
	@Test
	public void vehicleIdentificationWithoutFindings() throws Exception {
		Result r = ask(vehicles, none(), new Question("ObjectType", "Obj1"), new Question("ObjectType", "Obj2"));
		assertEquals(12, r.getSsbnNodes());
		assertEquals(4, r.getLargestClique());
		check(r.getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1);
		check(r.getAnswers().get(1), "ObjectType__Obj2", TYPES, OBJ2);
	}

	/** An image report of type Wheeled adds the report and the weather: eight nodes. */
	@Test
	public void vehicleIdentificationWithAnImageReport() throws Exception {
		Result r = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1")), new Question("ObjectType", "Obj1"));
		assertEquals(8, r.getSsbnNodes());
		assertEquals(4, r.getLargestClique());
		check(r.getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1_WHEELED_IMAGE);
	}

	/** An image report of type Tracked, then one report per object: the objects are independent, so each keeps its own posterior. */
	@Test
	public void vehicleIdentificationWithReportsOnBothObjects() throws Exception {
		Question q1 = new Question("ObjectType", "Obj1");
		Result tracked = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Tracked", "Rpt1")), q1);
		assertEquals(8, tracked.getSsbnNodes());
		check(tracked.getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1_TRACKED_IMAGE);
		Result both = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1"), finding("ImageTypeReport", "Tracked", "Rpt2")),
				q1, new Question("ObjectType", "Obj2"));
		assertEquals(16, both.getSsbnNodes());
		check(both.getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1_WHEELED_IMAGE);
		check(both.getAnswers().get(1), "ObjectType__Obj2", TYPES, OBJ2_TRACKED_IMAGE);
	}

	/** VehicleIdentification with another text for its facts. */
	private static Model vehiclesWith(String facts) throws Exception {
		File file = File.createTempFile("vehicles", ".plm");
		file.deleteOnExit();
		Files.write(file.toPath(), facts.getBytes(StandardCharsets.UTF_8));
		return HeadlessMebn.load(new File(VEHICLES, "VehicleIdentification.ubf"), file);
	}

	private static String vehicleFacts() throws Exception {
		return new String(Files.readAllBytes(new File(VEHICLES, "VehicleIdentification.plm").toPath()), StandardCharsets.UTF_8);
	}

	/** @return the text without the lines that have one of the words */
	private static String without(String facts, String... words) {
		StringBuilder rest = new StringBuilder();
		for (String line : facts.split("\\r?\\n")) {
			if (Arrays.stream(words).noneMatch(line::contains)) {
				rest.append(line).append('\n');
			}
		}
		assertTrue("the file has " + Arrays.toString(words), rest.length() < facts.length() - words.length * 10);
		return rest.toString();
	}

	/** Puts a finding on the model itself, as a script does. */
	private static void onTheModel(Model model, String node, Entity value, String argument) {
		MultiEntityBayesianNetwork mebn = model.getMebn();
		mebn.getDomainResidentNode(node).addRandomVariableFinding(new RandomVariableFinding(mebn.getDomainResidentNode(node),
				new ObjectEntityInstance[] { mebn.getObjectEntityContainer().getEntityInstanceByName(argument) }, value, mebn));
	}

	/**
	 * A fact on the model itself counts like one of the file (#3388): the context nodes ask the knowledge base, so it has to be
	 * there too. ReportedObject(Rpt1) = Obj1 is in a context node, and without it the reports don't reach Obj1.
	 */
	@Test
	public void aFactOnTheModelReachesTheContextNodes() throws Exception {
		Model model = vehiclesWith(without(vehicleFacts(), "(REPORTEDOBJECT RPT1)"));
		onTheModel(model, "ReportedObject", model.getMebn().getObjectEntityContainer().getEntityInstanceByName("Obj1"), "Rpt1");
		for (int call = 0; call < 2; call++) { // the second one finds the model as it was
			Result r = ask(model, none(), new Question("ObjectType", "Obj1"), new Question("ObjectType", "Obj2"));
			check(r.getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1);
			check(r.getAnswers().get(1), "ObjectType__Obj2", TYPES, OBJ2);
			assertEquals(1, model.getMebn().getDomainResidentNode("ReportedObject").getRandomVariableFindingList().size());
		}
	}

	/** What a rule of the file concludes from a fact on the model is evidence too, as if both were in the file. */
	@Test
	public void aRuleOfTheFileUsesAFactOnTheModel() throws Exception {
		Model model = vehiclesWith(without(vehicleFacts(), "(REPORTEDOBJECT RPT1)", "(MTI RPT1 T0)", "(MTI RPT1 T1)")
				+ "(ASSERT (FORALL (?R) (=> (= (REPORTEDOBJECT ?R) OBJ1) (= (MTI ?R T0) SLOW))))\n"
				+ "(ASSERT (FORALL (?R) (=> (= (REPORTEDOBJECT ?R) OBJ1) (= (MTI ?R T1) SLOW))))\n");
		onTheModel(model, "ReportedObject", model.getMebn().getObjectEntityContainer().getEntityInstanceByName("Obj1"), "Rpt1");
		check(ask(model, none(), new Question("ObjectType", "Obj1")).getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1);
	}

	/** Two questions of different nodes share one SSBN. */
	@Test
	public void twoNodesOnOneSsbn() throws Exception {
		Result r = ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1")),
				new Question("ObjectType", "Obj1"), new Question("Speed", "Obj1", "T1"));
		assertEquals(8, r.getSsbnNodes());
		check(r.getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1_WHEELED_IMAGE);
		check(r.getAnswers().get(1), "Speed__Obj1_T1", Arrays.asList("Fast", "Medium", "Slow", "Stationary", "VeryFast"), OBJ1_SPEED_T1_WHEELED_IMAGE);
	}

	private static final List<String> SPECIES = Arrays.asList("Absurd", "Cardassian", "Friend", "Klingon", "Romulan", "Unknown");
	// engine regression values, not derived by hand (class comment); Absurd = 0 is derived
	private static final double[] SPECIES_ST1 = { 0.0, 0.23573002, 0.20309088, 0.15834253, 0.1487053, 0.2541313 };

	/**
	 * StarTrek, situation 1: StarshipClass(ST1) = Freighter is a fact of the file, and the StarshipClass table gives Freighter
	 * probability 0 under OperatorSpecies = Absurd, so P(Absurd) must be exactly 0 (the #2406 review; before the fix of that
	 * review the file's findings never reached the SSBN and this was 0.96).
	 */
	@Test
	public void starTrekOperatorSpecies() throws Exception {
		Result r = ask(starTrek, none(), new Question("OperatorSpecies", "ST1"));
		assertEquals(32, r.getSsbnNodes());
		Answer a = r.getAnswers().get(0);
		assertEquals(0.0, a.getMarginal("Absurd"), 0.0); // derived golden: exactly 0
		check(a, "OperatorSpecies__ST1", SPECIES, SPECIES_ST1); // regression
	}

	/** StarTrek: nodes the file's facts decide, so their posteriors follow from the files alone. */
	@Test
	public void starTrekFacts() throws Exception {
		Result r = ask(starTrek, none(), new Question("StarshipClass", "ST1"));
		assertEquals(1, r.getSsbnNodes());
		check(r.getAnswers().get(0), "StarshipClass__ST1",
				Arrays.asList("Absurd", "Cruiser", "Explorer", "Freighter", "Frigate", "WarBird"), 0, 0, 0, 1, 0, 0);
		r = ask(starTrek, none(), new Question("ZoneNature", "Z1"));
		assertEquals(1, r.getSsbnNodes());
		check(r.getAnswers().get(0), "ZoneNature__Z1", Arrays.asList("BlackHoleBoundary", "DeepSpace", "PlanetarySystem"), 0, 1, 0);
	}

	/**
	 * Each call's PowerLoom modules are taken out of the engine when it ends (#2617), and that removes nothing a later call
	 * needs: after fifty calls, and fifty more knowledge bases made and destroyed in between, the answers are still the ones
	 * a fresh JVM gives (the constants of this class), and the engine holds no more modules than after the first call.
	 */
	@Test
	public void callsLeaveNoPowerLoomModuleBehindAndLaterAnswersAreAFreshJvms() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		check(ask(vehicles, none(), q).getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1);
		int modules = powerLoomModules();
		for (int i = 0; i < 25; i++) {
			check(ask(vehicles, none(), q).getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1);
			check(ask(vehicles, Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1")), q).getAnswers().get(0), "ObjectType__Obj1", TYPES,
					OBJ1_WHEELED_IMAGE);
			unbbayes.prs.mebn.kb.powerloom.PowerLoomKB.getNewInstanceKB().destroy();
			unbbayes.prs.mebn.kb.powerloom.PowerLoomKB.getNewInstanceKB().destroy();
		}
		assertEquals("no module left behind by 50 calls and 50 knowledge bases", modules, powerLoomModules());
		check(ask(vehicles, none(), q).getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1);
	}

	/** The number of modules the PowerLoom engine holds now. */
	private static int powerLoomModules() {
		int n = 0;
		for (edu.isi.stella.Iterator it = edu.isi.stella.Stella.allModules(); it.nextP();) {
			n++;
		}
		return n;
	}

	/**
	 * One model, hundreds of calls in one JVM: same numbers every time, and the model is left as it was: no finding (neither the
	 * call's nor the knowledge-base file's) and no entity instance the file added.
	 */
	@Test
	public void repeatedCallsAreIdenticalAndLeaveTheModelAsItWas() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		List<Finding> image = Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1"));
		int instancesBefore = vehicles.getMebn().getObjectEntityContainer().getListEntityInstances().size();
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
		assertEquals(instancesBefore, vehicles.getMebn().getObjectEntityContainer().getListEntityInstances().size());
	}

	/** The JSON of the plainest call: the fixed parts character for character, the hashes against the files' own. */
	@Test
	public void jsonShape() throws Exception {
		Result r = ask(vehicles, none(), new Question("ObjectType", "Obj1"));
		String json = r.toJson();
		String modelHash = HeadlessMebn.sha256(java.nio.file.Files.readAllBytes(new File(VEHICLES, "VehicleIdentification.ubf").toPath()));
		String kbHash = HeadlessMebn.sha256(java.nio.file.Files.readAllBytes(new File(VEHICLES, "VehicleIdentification.plm").toPath()));
		String noFindings = HeadlessMebn.sha256(new byte[0]);
		// The marginals are compared within TOL, not as text: the last float32 digit may differ between cores (0.9491047 on
		// this one, 0.9491048 on core 4.37.52, the release's floor; Uber TL on #1773). The rest stays character for character.
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"marginals\":\\[([^\\]]*)\\]").matcher(json);
		assertTrue(json, m.find());
		String[] printed = m.group(1).split(",");
		double[] marginals = new double[printed.length];
		for (int i = 0; i < printed.length; i++) {
			marginals[i] = Double.parseDouble(printed[i]);
		}
		assertArrayEquals(OBJ1, marginals, TOL);
		json = json.substring(0, m.start(1)) + "M" + json.substring(m.end(1));
		assertEquals("{\"precision\":\"float32\",\"algorithm\":\"" + HeadlessMebn.ALGORITHM + "\",\"pruningRan\":true,\"doublePosterior\":null,"
				+ "\"ssbn\":{\"nodes\":6,\"largestClique\":4,\"largestCliqueCells\":225,\"totalCells\":265},"
				+ "\"provenance\":{\"engineVersion\":\"" + HeadlessMebn.engineVersion() + "\",\"buildId\":\"" + HeadlessMebn.buildId()
				+ "\",\"modelSha256\":\"" + modelHash + "\",\"knowledgeBaseSha256\":\"" + kbHash + "\",\"findingsSha256\":\"" + noFindings
				+ "\"},\"answers\":[{\"node\":\"ObjectType\",\"arguments\":[\"Obj1\"],\"ssbnNode\":\"ObjectType__Obj1\","
				+ "\"states\":[\"NonVehicle\",\"Tracked\",\"Wheeled\"],\"marginals\":[M],\"precision\":\"float32\"}]}", json); // M: the marginals, checked above against OBJ1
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

	/** The clique size in cells: the largest clique holds the two five-state Speed nodes and two three-state nodes, 225 cells. */
	@Test
	public void cellsAndTheCap() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		List<Finding> image = Arrays.asList(finding("ImageTypeReport", "Wheeled", "Rpt1"));
		Result r = HeadlessMebn.query(vehicles, image, Arrays.asList(q), null);
		assertEquals(4, r.getLargestClique());
		assertEquals(225, r.getLargestCliqueCells());
		assertTrue(r.getTotalCells() >= r.getLargestCliqueCells());
		HeadlessMebn.query(vehicles, image, Arrays.asList(q), new Options().maxCells(225)); // at the cap: allowed
		try {
			HeadlessMebn.query(vehicles, image, Arrays.asList(q), new Options().maxCells(224));
			fail("cap");
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.CELL_CAP_EXCEEDED, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("225 cells (4 variables)"));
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
		check(ask(starTrek, none(), q).getAnswers().get(0), "OperatorSpecies__ST1", SPECIES, SPECIES_ST1);
	}

	/**
	 * Evidence of probability zero is an error, not a posterior of zeros (#2731). StarTrek_Laxmi's situation file says
	 * OperatorSpecies(ST0) = Romulan, a value its model rules out (with no situation the node is Absurd with probability 1),
	 * so the one-node SSBN has no posterior: the call names the question and the finding. The next call still answers.
	 */
	@Test
	public void evidenceOfProbabilityZeroIsAnError() throws Exception {
		Model laxmi = HeadlessMebn.load(new File(STAR_TREK, "StarTrek_Laxmi.ubf"), new File(STAR_TREK, "KB_Laxmi.plm"));
		expect(ErrorCode.IMPOSSIBLE_EVIDENCE, "OperatorSpecies(ST0) has no posterior: the model rules out the finding OperatorSpecies(ST0) = Romulan",
				laxmi, none(), new Question("OperatorSpecies", "ST0"));
		// several findings that the model rules out, the species of ST1 to ST4: the message names them all
		expect(ErrorCode.IMPOSSIBLE_EVIDENCE, "the model rules out these findings, alone or together: OperatorSpecies(ST4) = Romulan; "
				+ "OperatorSpecies(ST3) = Friend; OperatorSpecies(ST2) = Cardassian; OperatorSpecies(ST1) = Friend", laxmi, none(),
				new Question("DangerToSelf", "ST0", "T0"));
		// also a question that depends on none of them (#4652)
		expect(ErrorCode.IMPOSSIBLE_EVIDENCE, "HarmPotential(ST0,T0) has no posterior: the model rules out these findings", laxmi, none(),
				new Question("HarmPotential", "ST0", "T0"));
		// the next call, on another model, still answers
		check(ask(starTrek, none(), new Question("OperatorSpecies", "ST1")).getAnswers().get(0), "OperatorSpecies__ST1", SPECIES, SPECIES_ST1);
	}

	/**
	 * VehicleIdentification with {@code n} more reports on Obj1, each an ImageTypeReport of NonVehicle, or, when {@code mixed},
	 * of NonVehicle and Wheeled in turn (#2792). With NonVehicle only, the posterior of the other types underflows the junction
	 * tree's floats; mixed, the probability of the findings itself falls by a large factor for each pair of reports.
	 */
	private static Model manyReports(int n, boolean mixed) throws Exception {
		StringBuilder plm = new StringBuilder(new String(java.nio.file.Files.readAllBytes(new File(VEHICLES, "VehicleIdentification.plm").toPath()), "UTF-8"));
		for (int i = 3; i < 3 + n; i++) {
			plm.append("\n(ASSERT (REPORT_LABEL RPT").append(i).append("))")
					.append("\n(ASSERT (= (REPORTEDOBJECT RPT").append(i).append(") OBJ1))")
					.append("\n(ASSERT (= (REPORTEDREGION RPT").append(i).append(") RGN1))")
					.append("\n(ASSERT (= (IMAGETYPEREPORT RPT").append(i).append(") ").append(mixed && i % 2 == 0 ? "WHEELED" : "NONVEHICLE").append("))\n");
		}
		File f = File.createTempFile("vehicles-many-reports", ".plm");
		f.deleteOnExit();
		java.nio.file.Files.write(f.toPath(), plm.toString().getBytes("UTF-8"));
		return HeadlessMebn.load(new File(VEHICLES, "VehicleIdentification.ubf"), f);
	}

	/**
	 * Evidence too improbable for floats is answered, not returned as zeros (#2792). With 60 NonVehicle reports on Obj1 the
	 * junction tree's floats give ObjectType(Obj1) = [NaN, 0, 0]; the answer comes from the double-precision pass instead, the
	 * same numbers as {@link Options#doublePosterior(boolean)} gives. With 800 mixed reports the probability of the findings is
	 * below the range of doubles too (without the rescaled messages the pass gave NaN, read as impossible evidence), and the
	 * pass still answers.
	 */
	@Test
	public void evidenceTooImprobableForFloatsIsAnswered() throws Exception {
		Question q = new Question("ObjectType", "Obj1");
		Model sixty = manyReports(60, false);
		Result r = HeadlessMebn.query(sixty, none(), Arrays.asList(q), new Options().doublePosterior(true));
		Answer a = r.getAnswers().get(0);
		assertEquals(TYPES, a.getStates());
		// the answer says it came from the double-precision pass; a question the floats answer says float32
		assertEquals("float64", a.getPrecision());
		assertTrue(r.toJson(), r.toJson().contains("\"marginals\":[" + a.getMarginals()[0] + "," + a.getMarginals()[1] + ","
				+ a.getMarginals()[2] + "],\"precision\":\"float64\""));
		Result plain = ask(vehicles, none(), q);
		assertEquals("float32", plain.getAnswers().get(0).getPrecision());
		assertTrue(plain.toJson(), plain.toJson().contains("],\"precision\":\"float32\"}"));
		assertArrayEquals(a.getDoubleMarginals(), a.getMarginals(), 0);
		assertEquals(1.0, a.getMarginals()[0], 1e-12);
		assertEquals(1.0, a.getMarginals()[1] / 5.36357272459146E-57, 1e-6);
		assertEquals(1.0, a.getMarginals()[2] / 1.1774252790781458E-40, 1e-6);
		Answer far = ask(manyReports(800, true), none(), q).getAnswers().get(0);
		double sum = 0;
		for (double m : far.getMarginals()) {
			sum += m;
		}
		assertEquals(Arrays.toString(far.getMarginals()), 1.0, sum, 1e-12);
	}

	/**
	 * When the double-precision check cannot run, a question with findings fails with EVIDENCE_UNDERFLOW (#2792), also when the
	 * floats look normal, since they can be wrong without a sign (#2926). The check is made to fail here; in use it fails on a
	 * clique too large for one array, or lack of memory.
	 */
	@Test
	public void aFailedDoubleCheckIsEvidenceUnderflow() throws Exception {
		Model sixty = manyReports(60, false);
		java.util.function.BiFunction<unbbayes.prs.bn.ProbabilisticNetwork, unbbayes.prs.bn.ProbabilisticNode, double[]> pass = HeadlessMebn.exactPass;
		try {
			HeadlessMebn.exactPass = (net, node) -> {
				throw new IllegalStateException("stubbed failure");
			};
			expect(ErrorCode.EVIDENCE_UNDERFLOW, "could not run: stubbed failure", sixty, none(), new Question("ObjectType", "Obj1"));
			expect(ErrorCode.EVIDENCE_UNDERFLOW, "could not run: stubbed failure", vehicles, none(), new Question("ObjectType", "Obj1"));
			// a question without findings does not need the check
			Model noFindings = HeadlessMebn.load(new File(VEHICLES, "VehicleIdentification.ubf"));
			assertEquals("float32", ask(noFindings, none(), new Question("ObjectType", "Obj1")).getAnswers().get(0).getPrecision());
		} finally {
			HeadlessMebn.exactPass = pass;
		}
	}

	/**
	 * A finding of the call that PowerLoom refuses is named (#2731): UNKNOWN is a STELLA class, so PowerLoom cannot assert
	 * OperatorSpecies(ST2) = Unknown, a state the model declares.
	 */
	@Test
	public void aFindingPowerLoomRefusesIsNamed() throws Exception {
		Model laxmi = HeadlessMebn.load(new File(STAR_TREK, "StarTrek_Laxmi.ubf"));
		expect(ErrorCode.SSBN_FAILED, "PowerLoom refused the finding OperatorSpecies(ST2) = Unknown", laxmi,
				Arrays.asList(finding("OperatorSpecies", "Unknown", "ST2")), new Question("OperatorSpecies", "ST2"));
	}

	/**
	 * A call whose SSBN fails on another model leaves nothing behind (#1771): LahoreBombing30, given one entity of each type,
	 * fails on a resident node with no states; before the fix, PowerLoom kept that call's definitions and every later call
	 * in the JVM failed on any model ("Can't evaluate the term null"), so the VehicleIdentification golden below failed too.
	 */
	@Test
	public void aFailedCallOnAnotherModelLeavesTheNextCallAlone() throws Exception {
		Model lahore = HeadlessMebn.load(new File("../../examples/mebn/LahoreBombing/LahoreBombing30.ubf"));
		java.util.Map<String, List<String>> entities = new java.util.LinkedHashMap<String, List<String>>();
		for (String type : new String[] { "AttackPlan", "CellPhone", "PrsnOfIntrst", "Venue" }) {
			entities.put(type, Arrays.asList(type.toLowerCase() + "1"));
		}
		try {
			HeadlessMebn.query(lahore, entities, none(), Arrays.asList(new Question("IsActivePlan", "attackplan1")), null);
			fail("LahoreBombing30 has a node with no states: its SSBN cannot be built");
		} catch (HeadlessMebnException e) {
			assertEquals(e.getMessage(), ErrorCode.SSBN_FAILED, e.getCode());
		}
		check(ask(vehicles, none(), new Question("ObjectType", "Obj1")).getAnswers().get(0), "ObjectType__Obj1", TYPES, OBJ1);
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
		// the tables hold float32 numbers (0.1f is 0.10000000149...), so the double answer is within 1e-7 of the hand derivation
		assertArrayEquals(OBJ1_WHEELED_IMAGE, a.getDoubleMarginals(), 1e-7);
		assertArrayEquals(a.getMarginals(), a.getDoubleMarginals(), TOL);
		assertArrayEquals("float32 answer unchanged", plain.getMarginals(), a.getMarginals(), 0);
		assertTrue(r.toJson(), r.toJson().contains("\"doublePosterior\":\"" + HeadlessMebn.DOUBLE_LABEL + "\""));
		assertTrue(r.toJson(), r.toJson().contains("\"doubleMarginals\":["));
		// StarTrek: 32 nodes since ST0 counts wherever it may be (#4183), 30 since the findings reach it (#2406); it used to be four nodes
		Result starTrekResult = HeadlessMebn.query(starTrek, none(), Arrays.asList(new Question("OperatorSpecies", "ST1")),
				new Options().doublePosterior(true));
		assertEquals(32, starTrekResult.getSsbnNodes());
		Answer st = starTrekResult.getAnswers().get(0);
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
		// Obj1 is an Object of the model: given as a Region it is an error naming both types, not silently an Object (#2437)
		entities.clear();
		entities.put("Region", Arrays.asList("Obj1"));
		try {
			HeadlessMebn.query(vehicles, entities, none(), Arrays.asList(new Question("ObjectType", "Obj1")), null);
			fail("Obj1 given under another type");
		} catch (HeadlessMebnException e) {
			assertEquals(e.getMessage(), ErrorCode.BAD_ARGUMENTS, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("Region") && e.getMessage().contains("Object"));
		}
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

	/**
	 * #2480: a context node that PowerLoom can only answer UNKNOWN (no fact says it is true or false) while the generator
	 * searches for an ordinary variable's entities. The evaluator unboxed the null answer, so every query on CGU/Licitacao
	 * with its situation file failed with a NullPointerException. Reading UNKNOWN as false would invent an answer, so the query
	 * fails with an error that names the context node, its MFrag and the entities (Uber TL ruling on #2536; #2549).
	 */
	@Test
	public void unknownContextNodeFailsWithAClearError() throws Exception {
		Model m = HeadlessMebn.load(new File("../../examples/mebn/CGU/Licitacao.ubf"), new File("../../examples/mebn/CGU/kb.plm"));
		try {
			HeadlessMebn.query(m, null, Collections.singletonList(new Question("IrregularidadeLicitacao", "Licitacao1")),
					new Options().timeoutMillis(120000));
			fail("an UNKNOWN context node must not be read as false (Uber TL ruling on #2536)");
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.SSBN_FAILED, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("is unknown for") && e.getMessage().contains("of MFrag")
					&& e.getMessage().contains("#2480"));
			assertTrue(e.getMessage(), !e.getMessage().contains("NullPointerException"));
		}
	}

	/**
	 * #2480: a model with resident nodes that declare no states is unfinished, and the generator refuses it as a whole. With a
	 * situation file the error came from PowerLoom ("Can't evaluate the term null", from the node's empty state concept); it
	 * now names the nodes before PowerLoom is reached.
	 */
	@Test
	public void unfinishedModelNamesTheNodesWithNoStates() throws Exception {
		Model m = HeadlessMebn.load(new File("examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf"),
				new File("examples/mebn/StarTrek/KnowledgeBase_Simple_HP_ST1_T1.plm"));
		try {
			HeadlessMebn.query(m, null, Collections.singletonList(new Question("Subject", "R0")), new Options());
			fail("a model with nodes that declare no states must not answer");
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.SSBN_FAILED, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("declare no states") && e.getMessage().contains("SRDistance_1"));
			assertTrue(e.getMessage(), !e.getMessage().contains("Can't evaluate"));
		}
	}
	/** The query of the command line has no window: nothing there could raise the limit that the window has (#3281). */
	@Test
	public void theNumberOfNodesHasNoLimit() {
		assertEquals(String.valueOf(Long.MAX_VALUE),
				HeadlessMebn.newGenerator(true, 0).getParameters().getParameterValue(LaskeyAlgorithmParameters.NUMBER_NODES_LIMIT));
	}

}
