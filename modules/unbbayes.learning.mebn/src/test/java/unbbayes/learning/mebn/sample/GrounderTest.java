package unbbayes.learning.mebn.sample;

import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;

/**
 * {@link Grounder} on Vehicle Identification (#1911): the population's world, and only it, is grounded by UnBBayes, its contexts are decided
 * by the given relations, and the time steps are chained in the population's order.
 */
public class GrounderTest {

	/** The example MTheory, from the module's folder (the test runs with the module as working directory). */
	static final File VEHICLES = new File("../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf");

	/** The spike's world: 2 regions, 3 objects (two in r1), 3 reports (one per object), 2 time steps. */
	static Population tiny() {
		Map<String, List<String>> entities = new LinkedHashMap<String, List<String>>();
		entities.put("Region", Arrays.asList("r1", "r2"));
		entities.put("Object", Arrays.asList("o1", "o2", "o3"));
		entities.put("Report", Arrays.asList("p1", "p2", "p3"));
		entities.put("TimeStep", Arrays.asList("T0", "T1"));
		List<Population.Relation> relations = new ArrayList<Population.Relation>();
		String[][] given = { { "Location", "o1", "r1" }, { "Location", "o2", "r1" }, { "Location", "o3", "r2" }, { "ReportedObject", "p1", "o1" },
				{ "ReportedObject", "p2", "o2" }, { "ReportedObject", "p3", "o3" }, { "ReportedRegion", "p1", "r1" }, { "ReportedRegion", "p2", "r1" },
				{ "ReportedRegion", "p3", "r2" } };
		for (String[] g : given) {
			relations.add(new Population.Relation(g[0], Arrays.asList(g[1]), g[2]));
		}
		return new Population(entities, relations);
	}

	static MultiEntityBayesianNetwork vehicles() throws Exception {
		return UbfIO.getInstance().loadMebn(VEHICLES.getCanonicalFile());
	}

	/**
	 * The parents of a node, names in upper case and sorted. PowerLoom returns instance names in upper case, so a node grounded from a query is
	 * {@code GISReport__P1} while one reached through a finding keeps {@code o1}: names are compared without case.
	 */
	private static List<String> parents(ProbabilisticNetwork net, String node) {
		Node n = null;
		for (Node candidate : net.getNodes()) {
			if (candidate.getName().equalsIgnoreCase(node)) {
				n = candidate;
			}
		}
		assertNotNull(node + " is not in the ground network: " + net.getNodes(), n);
		List<String> names = new ArrayList<String>();
		for (unbbayes.prs.INode p : n.getParentNodes()) {
			names.add(p.getName().toUpperCase());
		}
		java.util.Collections.sort(names);
		return names;
	}

	/**
	 * #2592: the MEBN plug-in's cell budgets are off for grounding, so a world is grounded and sampled whatever the heap. Both budgets are set
	 * to 1 cell here, which refuses every SSBN where they apply.
	 */
	@Test
	public void aWorldOverTheMebnCellBudgetsIsStillGrounded() throws Exception {
		String[] keys = { "unbbayes.mebn.maxTableCells", "unbbayes.mebn.maxJunctionTreeCells" };
		String[] old = { System.getProperty(keys[0]), System.getProperty(keys[1]) };
		try {
			System.setProperty(keys[0], "1");
			System.setProperty(keys[1], "1");
			ProbabilisticNetwork net = Grounder.ground(vehicles(), tiny());
			assertEquals(Arrays.asList("TERRAINTYPE__R1"), parents(net, "ObjectType__o1"));
		} finally {
			for (int i = 0; i < keys.length; i++) {
				if (old[i] == null) {
					System.clearProperty(keys[i]);
				} else {
					System.setProperty(keys[i], old[i]);
				}
			}
		}
	}

	/** Each context is decided by the population: a node's parents are its own object's and region's, with no reference uncertainty. */
	@Test
	public void contextsAreDecidedByTheGivenRelations() throws Exception {
		ProbabilisticNetwork net = Grounder.ground(vehicles(), tiny());
		assertEquals(Arrays.asList("TERRAINTYPE__R1"), parents(net, "ObjectType__o1"));
		assertEquals(Arrays.asList("TERRAINTYPE__R2"), parents(net, "ObjectType__o3"));
		assertEquals(Arrays.asList("TERRAINTYPE__R1"), parents(net, "GISReport__p2"));
		assertEquals(Arrays.asList("OBJECTTYPE__O3", "WEATHER__R2"), parents(net, "ImageTypeReport__p3"));
	}

	/** The instances the example file ships with (RPT1, OBJ1, RGN1, ...) are gone: they would add unknown references (spike finding 2). */
	@Test
	public void onlyThePopulationsEntitiesAreGrounded() throws Exception {
		ProbabilisticNetwork net = Grounder.ground(vehicles(), tiny());
		for (Node n : net.getNodes()) {
			// the instances follow "__" in a node's name, for example ObjectType__o1 or MTI__P1_T0
			String instances = n.getName().toUpperCase().replaceFirst("^[^_]*__", "");
			assertFalse("a shipped instance is grounded: " + n.getName(), instances.contains("RPT") || instances.contains("OBJ") || instances.contains("RGN"));
			// each node is asked, also the relations; an unknown one would be a parent of the nodes that need it (#4173)
			assertFalse("an unknown relation: " + n.getName(), !n.getChildNodes().isEmpty() && n.getName().toUpperCase().matches("(REPORTEDOBJECT|REPORTEDREGION|LOCATION)__.*"));
		}
		assertNull(net.getNode("ObjectType__o4"));
		assertNull(net.getNode("OBJECTTYPE__O4"));
	}

	/** The time steps are chained in the population's order, so the recursive Speed grounds T1 on T0 (spike finding 4). */
	@Test
	public void orderedTypesFollowThePopulationsOrder() throws Exception {
		ProbabilisticNetwork net = Grounder.ground(vehicles(), tiny());
		assertTrue(parents(net, "Speed__o1_T1").contains("SPEED__O1_T0"));
		assertFalse(parents(net, "Speed__o1_T0").contains("SPEED__O1_T1"));
		assertTrue(parents(net, "MTI__p1_T1").contains("SPEED__O1_T1"));
	}

	/** Leaf queries: every combination of argument instances, in a stable order, and a leaf only (no node with a child). */
	@Test
	public void leafQueriesCoverEveryCombination() throws Exception {
		MultiEntityBayesianNetwork mebn = vehicles();
		Grounder.emptyWorld(mebn);
		JSONObject json = new JSONObject("{\"entities\": {\"Report\": [\"p1\", \"p2\"], \"TimeStep\": [\"T0\", \"T1\", \"T2\"]}}");
		Population population = Population.fromJson(json);
		for (Map.Entry<String, List<String>> e : population.getEntities().entrySet()) {
			for (String name : e.getValue()) {
				mebn.getObjectEntityContainer().addEntityInstance(mebn.getObjectEntityContainer().getObjectEntityByName(e.getKey()).addInstance(name));
			}
		}
		KnowledgeBase kb = new MEBNQueryService().fillKnowledgeBase(mebn, PowerLoomKB.getNewInstanceKB());
		List<String> mti = new ArrayList<String>();
		for (Query q : Grounder.leafQueries(mebn, kb)) {
			assertFalse("Speed has a child, so it is no leaf", q.getResidentNode().getName().equals("Speed"));
			if (q.getResidentNode().getName().equals("MTI")) {
				mti.add((q.getArguments().get(0).getEntity().getInstanceName() + "," + q.getArguments().get(1).getEntity().getInstanceName()).toLowerCase());
			}
		}
		assertEquals(Arrays.asList("p1,t0", "p2,t0", "p1,t1", "p2,t1", "p1,t2", "p2,t2"), mti);
	}

	/** A population that names something the MTheory lacks fails with the name, before any grounding. */
	@Test
	public void unknownNamesFailLoudly() throws Exception {
		Map<String, List<String>> entities = new LinkedHashMap<String, List<String>>();
		entities.put("Vessel", Arrays.asList("v1"));
		try {
			Grounder.ground(vehicles(), new Population(entities, new ArrayList<Population.Relation>()));
			fail("an unknown type was accepted");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Vessel"));
		}
		List<Population.Relation> relations = Arrays.asList(new Population.Relation("Location", Arrays.asList("o9"), "r1"));
		try {
			Grounder.ground(vehicles(), new Population(tiny().getEntities(), relations));
			fail("an unknown entity was accepted");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("o9"));
		}
	}

	/** Fraud in Public Procurement version 04, from the CGU examples. */
	static final File FRAUD = new File("../../examples/mebn/CGU/FraudInPublicProcurement-v04.ubf");

	/** The committed sample populations (#1911). */
	static final File SAMPLES = new File("samples");

	static Population population(String name) throws Exception {
		return Population.fromJson(new JSONObject(new String(java.nio.file.Files.readAllBytes(new File(SAMPLES, name + ".population.json").toPath()),
				java.nio.charset.StandardCharsets.UTF_8)));
	}

	static MultiEntityBayesianNetwork fraud() throws Exception {
		return UbfIO.getInstance().loadMebn(FRAUD.getCanonicalFile());
	}

	/** Arguments come in argument-number order, not in the order the resident node happens to list them. */
	@Test
	public void argumentsFollowTheirNumbers() throws Exception {
		List<String> names = new ArrayList<String>();
		for (unbbayes.prs.mebn.Argument a : Grounder.orderedArguments(fraud().getDomainResidentNode("isMemberOfCommittee"))) {
			names.add(a.getOVariable().getName());
		}
		assertEquals(Arrays.asList("person", "procurement"), names);
	}

	/**
	 * A given relation with its arguments in the wrong order is refused while building the world. UnBBayes itself would accept it, type the
	 * entities by the finding, and fail later in a context with no hint of the cause.
	 */
	@Test
	public void aWronglyTypedGivenArgumentIsRefused() throws Exception {
		Map<String, List<String>> entities = new LinkedHashMap<String, List<String>>();
		entities.put("Person", Arrays.asList("p1"));
		entities.put("Procurement", Arrays.asList("c1"));
		Population swapped = new Population(entities,
				Arrays.asList(new Population.Relation("isMemberOfCommittee", Arrays.asList("c1", "p1"), "true")));
		try {
			Grounder.groundWorld(fraud(), swapped);
			fail("the procurement was given as the person");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("argument 1 of isMemberOfCommittee is Person_label, not Procurement_label"));
		}
	}

	/**
	 * Every ground node's variable comes from the SSBN and spells the node's own name, also for a node reached through an input node with other
	 * ordinary variables ({@code Speed(obj, tPrev)}).
	 */
	@Test
	public void everyNodeKnowsItsVariable() throws Exception {
		GroundWorld world = Grounder.groundWorld(vehicles(), tiny());
		for (Node n : world.getNetwork().getNodes()) {
			GroundWorld.Variable v = world.variable(n.getName());
			assertNotNull(n.getName(), v);
			assertTrue(n.getName() + " vs " + v, n.getName().equalsIgnoreCase(v.getResident() + "__" + String.join("_", v.getArgs())));
		}
		boolean speed = false;
		for (Node n : world.getNetwork().getNodes()) {
			GroundWorld.Variable v = world.variable(n.getName());
			speed |= v.getResident().equals("Speed") && v.getArgs().size() == 2 && v.getArgs().get(1).equalsIgnoreCase("T1");
		}
		assertTrue("no Speed node at T1, which is reached through Speed(obj, tPrev)", speed);
	}

	/** Every given relation of the Vehicle Identification population holds a ground node, so no value is silently ignored (reviewer finding 2). */
	@Test
	public void everyGivenRelationOfTheVehiclesIsGrounded() throws Exception {
		Population p = population("vehicle-identification");
		GroundWorld world = Grounder.groundWorld(vehicles(), p);
		assertEquals(Arrays.asList(), Grounder.ungrounded(world, p));
		assertEquals(p.getRelations().size(), Grounder.givenStates(world, p).size());
	}

	/**
	 * Fraud in Public Procurement v04 is grounded whole: every resident node that the population does not give has a node for every combination
	 * of its entities, and the only given relations without a node are the two that no context reads.
	 */
	@Test
	public void theFraudMTheoryIsGroundedWhole() throws Exception {
		Population p = population("fraud-in-public-procurement-v04");
		MultiEntityBayesianNetwork mebn = fraud();
		GroundWorld world = Grounder.groundWorld(mebn, p);
		java.util.Set<String> given = new java.util.HashSet<String>();
		for (Population.Relation r : p.getRelations()) {
			given.add(r.getNode());
		}
		Map<String, Integer> nodes = new java.util.HashMap<String, Integer>();
		for (Node n : world.getNetwork().getNodes()) {
			nodes.merge(world.variable(n.getName()).getResident(), 1, Integer::sum);
		}
		for (unbbayes.prs.mebn.ResidentNode r : mebn.getDomainResidentNodes()) {
			if (given.contains(r.getName())) {
				continue;
			}
			int combinations = 1;
			for (unbbayes.prs.mebn.Argument a : r.getArgumentList()) {
				String type = a.getOVariable().getValueType().getName().replace("_label", "");
				combinations *= p.getEntities().get(type).size();
			}
			assertEquals(r.getName(), Integer.valueOf(combinations), nodes.get(r.getName()));
		}
		List<String> ungrounded = Grounder.ungrounded(world, p);
		for (String u : ungrounded) {
			assertTrue(u, u.startsWith("worksFor(") || u.startsWith("hasProcurementOwner("));
		}
	}
	/** A world is grounded whatever its size: nothing there could raise the limit that the window has (#3281). */
	@Test
	public void theNumberOfNodesHasNoLimit() {
		assertEquals(String.valueOf(Long.MAX_VALUE),
				Grounder.newGenerator().getParameters().getParameterValue(LaskeyAlgorithmParameters.NUMBER_NODES_LIMIT));
	}

}
