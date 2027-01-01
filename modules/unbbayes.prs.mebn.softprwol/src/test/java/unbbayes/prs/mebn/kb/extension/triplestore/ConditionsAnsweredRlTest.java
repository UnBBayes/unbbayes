package unbbayes.prs.mebn.kb.extension.triplestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreShortNamesTest.NS;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO2;
import unbbayes.io.mebn.UbfIO2RL;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVAnd;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVIff;
import unbbayes.prs.mebn.builtInRV.BuiltInRVImplies;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.builtInRV.BuiltInRVOr;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.SearchResult;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException.Reason;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.triplestore.MemoryTriplestore;
import unbbayes.triplestore.exception.TriplestoreQueryEvaluationException;
import unbbayes.util.Debug;

/**
 * The Triplestore Reasoner answers a context node's condition right, or the question stops and says which condition it can't check
 * (#3583). Before, every comparison of a node with a state or an entity was false. The store is a real one, in memory.
 */
public class ConditionsAnsweredRlTest {

	private static final String VEHICLES = "http://www.pr-owl.org/examples/pr-owl2/VehicleIdentification/VehicleIdentification2.owl#";

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private Locale locale;
	private String namespace;
	private MultiEntityBayesianNetwork mebn;
	private MFrag mFrag;
	private ContextNode context;
	private TriplestoreKnowledgeBase knowledge;

	/** The variables are none of the nodes' own. */
	private OrdinaryVariable p;
	private OrdinaryVariable q;
	private OrdinaryVariable e;

	@Before
	public void english() {
		Assume.assumeFalse("needs a display: the PR-OWL 2 RL reader opens files through Protégé", GraphicsEnvironment.isHeadless());
		Debug.setDebug(false);
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void restore() {
		if (locale != null) {
			Locale.setDefault(locale);
		}
	}

	/** Three procurements: all facts are known for 1 and 2, and none for 3. */
	private void example() throws Exception {
		open(UbfIO2RL.getInstance(), "examples/FraudInPublicProcurement.ubf", NS,
				":p1 a :Procurement ; :isProcurementFinished true ; :hasValue :Lower10k ; :hasProcurementOwner :agency1 .\n"
				+ ":p2 a :Procurement ; :isProcurementFinished false ; :hasValue :Greater1000k ; :hasProcurementOwner :agency2 .\n"
				+ ":p3 a :Procurement .\n"
				+ ":e1 a :Enterprise ; :isParticipantIn :p1 , :p2 .\n:e2 a :Enterprise ; :isParticipantIn :p2 .\n");
		p = variable("p", "Procurement");
		q = variable("q", "Procurement");
		e = variable("e", "Enterprise");
	}

	private void open(UbfIO2 reader, String model, String namespace, String facts) throws Exception {
		this.namespace = namespace;
		mebn = (MultiEntityBayesianNetwork) reader.load(new File(model));
		mFrag = new MFrag("Test_MFrag", mebn);
		mebn.addDomainMFrag(mFrag);
		context = new ContextNode("CX", mFrag);
		mFrag.addContextNode(context);
		File data = new File(temporary.newFolder(), "data.ttl");
		Files.write(data.toPath(), ("@prefix : <" + namespace + "> .\n" + facts).getBytes(StandardCharsets.UTF_8));
		knowledge = (TriplestoreKnowledgeBase) TriplestoreKnowledgeBase.getInstance(mebn);
		knowledge.getTriplestoreController().setTriplestore(new MemoryTriplestore(data));
	}

	private OrdinaryVariable variable(String name, String type) {
		OrdinaryVariable variable = new OrdinaryVariable(name,
				mebn.getObjectEntityContainer().getObjectEntityByName(type).getType(), mFrag);
		mFrag.addOrdinaryVariable(variable);
		return variable;
	}

	private static NodeFormulaTree tree(EnumType type, EnumSubType subType, Object content, NodeFormulaTree... parts) {
		NodeFormulaTree tree = new NodeFormulaTree(content instanceof BuiltInRV ? ((BuiltInRV) content).getName() : content.toString(),
				type, subType, content);
		for (NodeFormulaTree part : parts) {
			tree.addChild(part);
		}
		return tree;
	}

	private NodeFormulaTree node(String name, OrdinaryVariable... arguments) throws Exception {
		ResidentNodePointer pointer = new ResidentNodePointer(mebn.getDomainResidentNode(name), context);
		for (int i = 0; i < arguments.length; i++) {
			pointer.addOrdinaryVariable(arguments[i], i);
		}
		return tree(EnumType.OPERAND, EnumSubType.NODE, pointer);
	}

	private static NodeFormulaTree is(OrdinaryVariable variable) {
		return tree(EnumType.OPERAND, EnumSubType.OVARIABLE, variable);
	}

	private NodeFormulaTree state(String node, String state) {
		for (StateLink link : mebn.getDomainResidentNode(node).getPossibleValueLinkList()) {
			if (link.getState().getName().equals(state)) {
				return entity(link.getState());
			}
		}
		throw new IllegalArgumentException(state);
	}

	private static NodeFormulaTree entity(Entity entity) {
		return tree(EnumType.OPERAND, EnumSubType.ENTITY, entity);
	}

	private NodeFormulaTree individual(String type, String name) throws Exception {
		return entity(mebn.getObjectEntityContainer().getObjectEntityByName(type).addInstance(name));
	}

	private static NodeFormulaTree not(NodeFormulaTree part) {
		return tree(EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, new BuiltInRVNot(), part);
	}

	private static NodeFormulaTree equal(NodeFormulaTree left, NodeFormulaTree right) {
		return tree(EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, new BuiltInRVEqualTo(), left, right);
	}

	private static NodeFormulaTree and(NodeFormulaTree left, NodeFormulaTree right) {
		return tree(EnumType.SIMPLE_OPERATOR, EnumSubType.AND, new BuiltInRVAnd(), left, right);
	}

	private static NodeFormulaTree or(NodeFormulaTree left, NodeFormulaTree right) {
		return tree(EnumType.SIMPLE_OPERATOR, EnumSubType.OR, new BuiltInRVOr(), left, right);
	}

	private List<OVInstance> known(String... values) {
		List<OVInstance> known = new ArrayList<OVInstance>();
		for (String value : values) {
			String[] parts = value.split("=");
			OrdinaryVariable variable = mFrag.getOrdinaryVariableByName(parts[0]);
			known.add(OVInstance.getInstance(variable, LiteralEntityInstance.getInstance(parts[1], variable.getValueType())));
		}
		return known;
	}

	private boolean ask(NodeFormulaTree condition, String... values) {
		context.setFormulaTree(condition);
		return knowledge.evaluateContextNodeFormula(context, known(values));
	}

	/** Each result has the values in the order of the variables' names, as in "e1 p1". */
	private String search(NodeFormulaTree condition, String... values) {
		context.setFormulaTree(condition);
		SearchResult result = knowledge.evaluateSearchContextNodeFormula(context, known(values));
		if (result == null) {
			return "nothing";
		}
		List<String> names = new ArrayList<String>();
		for (OrdinaryVariable variable : result.getOrdinaryVariableSequence()) {
			names.add(variable.getName());
		}
		TreeSet<String> rows = new TreeSet<String>();
		for (String[] row : result.getValuesResultList()) {
			StringBuilder text = new StringBuilder();
			for (String name : new TreeSet<String>(names)) {
				text.append(text.length() == 0 ? "" : " ").append(row[names.indexOf(name)].replace(namespace, ""));
			}
			assertTrue("twice: " + text, rows.add(text.toString()));
		}
		return rows.toString();
	}

	/** p is each procurement in turn, and then it is searched. */
	private void check(String holdsFor, NodeFormulaTree condition) {
		for (String value : Arrays.asList("p1", "p2", "p3")) {
			assertEquals(condition.getFormulaViewText() + " for " + value, holdsFor.contains(value), ask(condition, "p=" + value));
		}
		assertEquals(condition.getFormulaViewText(),
				holdsFor.isEmpty() ? "nothing" : Arrays.asList(holdsFor.split(" ")).toString(), search(condition));
	}

	/** What the store doesn't say is false, so ¬ holds for p3, which has no facts. */
	@Test
	public void aConditionOnOneVariable() throws Exception {
		example();
		NodeFormulaTree finished = node("isProcurementFinished", p);
		check("p1", finished);
		check("p2 p3", not(finished));
		check("p1", not(not(finished)));
		NodeFormulaTree low = equal(node("hasValue", p), state("hasValue", "Lower10k"));
		check("p1", low);
		check("p2 p3", not(low));
		check("p2", equal(state("hasValue", "Greater1000k"), node("hasValue", p)));
		check("", equal(node("hasValue", p), state("hasValue", "From10kTo100k")));
		check("p2", equal(node("hasProcurementOwner", p), individual("PublicAgency", "agency2")));
		NodeFormulaTree first = individual("Procurement", "p1");
		check("p1", equal(is(p), first));
		check("p2 p3", not(equal(first, is(p))));
		check("p1 p2 p3", equal(is(p), is(p)));
		check("", not(equal(is(p), is(p))));
	}

	@Test
	public void partsJoinedByAndAndOr() throws Exception {
		example();
		NodeFormulaTree finished = node("isProcurementFinished", p);
		NodeFormulaTree low = equal(node("hasValue", p), state("hasValue", "Lower10k"));
		NodeFormulaTree high = equal(node("hasValue", p), state("hasValue", "Greater1000k"));
		check("p1", and(finished, low));
		check("", and(finished, high));
		check("p1 p2", or(finished, high));
		check("p1 p2", or(low, or(finished, high)));
		check("p1 p2 p3", or(finished, not(finished)));
		check("p3", and(not(low), not(high)));
		check("p1", and(or(low, high), finished));
		check("p1", and(equal(is(p), is(p)), equal(is(p), individual("Procurement", "p1"))));
		check("p1", and(finished, equal(is(p), is(p))));
	}

	@Test
	public void severalVariables() throws Exception {
		example();
		NodeFormulaTree participant = node("isParticipantIn", e, p);
		assertTrue(ask(participant, "e=e1", "p=p1"));
		assertEquals(false, ask(participant, "e=e2", "p=p1"));
		assertEquals("[p1, p2]", search(participant, "e=e1"));
		assertEquals("[e1, e2]", search(participant, "p=p2"));
		assertEquals("[e1 p1, e1 p2, e2 p2]", search(participant));
		assertEquals("[e1 p3, e2 p1, e2 p3]", search(not(participant)));
		assertEquals("[e1 p1]", search(and(participant, node("isProcurementFinished", p))));
		NodeFormulaTree same = equal(is(p), is(q));
		assertTrue(ask(same, "p=p1", "q=p1"));
		assertEquals(false, ask(same, "p=p1", "q=p2"));
		assertEquals("[p1 p1, p2 p2, p3 p3]", search(same));
		assertEquals("[p2, p3]", search(not(same), "q=p1"));
		// each branch of the "or" has one of the two variables
		assertEquals("[p1 p1, p1 p2, p1 p3, p2 p1, p3 p1]",
				search(or(node("isProcurementFinished", p), node("isProcurementFinished", q))));
	}

	/** A node with two arguments and a value is an individual with a property for each of them. */
	@Test
	public void aNodeWithTwoArgumentsAndAValue() throws Exception {
		open(UbfIO2.getInstance(), "examples/vehicleIdentification.ubf", VEHICLES,
				":r1 a :Report . :r2 a :Report . :t1 a :TimeStep .\n"
				+ ":f1 :MTI :Slow ; :MTI_hasReport :r1 ; :MTI_hasTimeStep :t1 .\n"
				+ ":f2 :MTI :Fast ; :MTI_hasReport :r2 ; :MTI_hasTimeStep :t1 .\n");
		OrdinaryVariable r = variable("r", "Report");
		OrdinaryVariable t = variable("t", "TimeStep");
		ResidentNode mti = mebn.getDomainResidentNode("MTI");
		boolean reportFirst = mti.getOrdinaryVariableList().get(0).getValueType().equals(r.getValueType());
		NodeFormulaTree slow = equal(reportFirst ? node("MTI", r, t) : node("MTI", t, r), state("MTI", "Slow"));
		assertTrue(ask(slow, "r=r1", "t=t1"));
		assertEquals(false, ask(slow, "r=r2", "t=t1"));
		assertEquals("[r1 t1]", search(slow));
		assertEquals("[r2]", search(not(slow), "t=t1"));
	}

	@Test
	public void otherConditionsStop() throws Exception {
		example();
		NodeFormulaTree finished = node("isProcurementFinished", p);
		NodeFormulaTree implies = tree(EnumType.SIMPLE_OPERATOR, EnumSubType.IMPLIES, new BuiltInRVImplies(), finished, finished);
		NodeFormulaTree iff = tree(EnumType.SIMPLE_OPERATOR, EnumSubType.IFF, new BuiltInRVIff(), finished, finished);
		for (NodeFormulaTree condition : Arrays.asList(implies, iff, not(implies), and(finished, implies), or(iff, finished),
				not(and(finished, finished)), node("hasValue", p), equal(finished, state("isProcurementFinished", "true")),
				equal(node("hasProcurementOwner", p), node("hasProcurementOwner", p)))) {
			stops(Reason.NOT_SUPPORTED, condition);
		}
	}

	/** The Ask panel shows a condition that can't be asked in parts: where it is, what can't be asked and what helps (#5024). */
	@Test
	public void aConditionThatCannotBeAskedIsExplained() throws Exception {
		example();
		NodeFormulaTree finished = node("isProcurementFinished", p);
		NodeFormulaTree implies = tree(EnumType.SIMPLE_OPERATOR, EnumSubType.IMPLIES, new BuiltInRVImplies(), finished, finished);
		try {
			fail(String.valueOf(ask(implies, "p=p1")));
		} catch (ConditionNotAnsweredException ex) {
			unbbayes.prs.mebn.kb.ExplainedProblem said = (unbbayes.prs.mebn.kb.ExplainedProblem) ex;
			assertTrue(said.getHeadline(), said.getHeadline().startsWith("The triplestore can't check a condition of "));
			assertEquals("It has no way to ask for \u2192 (implies).", said.getExplanation());
			assertTrue(said.getHelp(), said.getHelp().startsWith("If both sides must be true"));
			assertSame(implies, said.getCondition().getFormulaTree());
		}
		unbbayes.prs.mebn.kb.ExplainedProblem none = new NotConnectedException();
		assertEquals("DatabaseURL", none.getOptionsField());
		assertTrue(none.getOptionsLink(), none.getOptionsLink().startsWith("Connect"));
	}

	/** An error of the store isn't the answer "no". */
	@Test
	public void anErrorOfTheStoreStops() throws Exception {
		example();
		knowledge.getTriplestoreController().setTriplestore(new MemoryTriplestore() {
			@Override
			public boolean executeAskQuery(String query) throws TriplestoreQueryEvaluationException {
				throw new TriplestoreQueryEvaluationException("no answer");
			}

			@Override
			public List<String[]> executeSelectQuery(String query) throws TriplestoreQueryEvaluationException {
				throw new TriplestoreQueryEvaluationException("no answer");
			}
		});
		stops(Reason.QUERY_FAILED, node("isProcurementFinished", p));
	}

	private void stops(Reason reason, NodeFormulaTree condition) {
		String text = condition.getFormulaViewText();
		try {
			fail(text + ": " + ask(condition, "p=p1"));
		} catch (ConditionNotAnsweredException ex) {
			assertEquals(text, reason, ex.getReason());
		}
		try {
			fail(text + ": " + search(condition));
		} catch (ConditionNotAnsweredException ex) {
			assertEquals(text, reason, ex.getReason());
		}
	}

	/** The whole way of a question from the window, in both languages. */
	@Test
	public void theQuestionStopsWithTheMessage() throws Exception {
		mebn = (MultiEntityBayesianNetwork) UbfIO2RL.getInstance().load(new File("examples/FraudInPublicProcurement.ubf"));
		knowledge = (TriplestoreKnowledgeBase) TriplestoreKnowledgeBase.getInstance(mebn);
		knowledge.getTriplestoreController().setTriplestore(new MemoryTriplestore(new File("pr-owl/pr-owl2rl.owl"),
				new File("examples/FraudInPublicProcurement.owl"), new File("examples/FraudInPublicProcurement-data.ttl")));
		assertNull(question());
		context = mebn.getMFragByName("FrontOfEnterprise_MFrag").getContextNodeList().get(0);
		for (ContextNode node : mebn.getMFragByName("FrontOfEnterprise_MFrag").getContextNodeList()) {
			context = node.getFormulaTree().getNodeVariable() instanceof BuiltInRVAnd ? node : context;
		}
		NodeFormulaTree part = context.getFormulaTree().getChildren().get(0);
		context.setFormulaTree(tree(EnumType.SIMPLE_OPERATOR, EnumSubType.IMPLIES, new BuiltInRVImplies(), part, context.getFormulaTree()));
		String english = question();
		assertTrue(english, english != null && english.contains("cannot check the condition"));
		Locale.setDefault(new Locale("pt", "BR"));
		String portuguese = question();
		assertTrue(portuguese, portuguese.contains("n\u00E3o consegue verificar a condi\u00E7\u00E3o"));
		for (String message : Arrays.asList(english, portuguese)) {
			assertTrue(message, message.contains(context.getFormulaTree().getFormulaViewText()));
			assertTrue(message, message.contains("FrontOfEnterprise_MFrag"));
		}
	}

	/** @return the message of the exception that says it, or null if there is an answer */
	private String question() throws Exception {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] {LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION}) {
			parameters.setParameterValue(step, "true");
		}
		MEBNQueryService service = new MEBNQueryService();
		try {
			service.executeQuery(mebn, knowledge, new LaskeySSBNGenerator(parameters),
					Collections.singletonList(service.createQuery(mebn, "isSuspiciousProcurement", "procurement1")));
			return null;
		} catch (ConditionNotAnsweredException ex) {
			return ex.getMessage();
		}
	}
}
