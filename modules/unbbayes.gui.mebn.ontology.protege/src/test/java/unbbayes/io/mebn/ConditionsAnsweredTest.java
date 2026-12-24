package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.mebn.ConditionModel.and;
import static unbbayes.io.mebn.ConditionModel.entity;
import static unbbayes.io.mebn.ConditionModel.equal;
import static unbbayes.io.mebn.ConditionModel.exists;
import static unbbayes.io.mebn.ConditionModel.forAll;
import static unbbayes.io.mebn.ConditionModel.iff;
import static unbbayes.io.mebn.ConditionModel.implies;
import static unbbayes.io.mebn.ConditionModel.not;
import static unbbayes.io.mebn.ConditionModel.or;
import static unbbayes.io.mebn.ConditionModel.variable;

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
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.protege.Protege41CompatiblePROWL2IO;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.SearchResult;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException.Reason;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * The PR-OWL 2 knowledge base answers a context node's condition right, or the question stops and says which condition it can't check
 * (#3583). Before, &#8743;, &#8744;, &#8594;, &#8596;, &#8704; and &#8707; were always false, and <code>node(x) = state</code> was true
 * for everyone as soon as it was true for one.
 */
public class ConditionsAnsweredTest {

	private static final String DIFFERENT = "<DifferentIndividuals>%s</DifferentIndividuals>";

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private Locale locale;
	private MultiEntityBayesianNetwork mebn;
	private MFrag mFrag;
	private ContextNode context;
	private KnowledgeBase knowledge;

	@Before
	public void english() {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void restore() {
		Locale.setDefault(locale);
	}

	private static File resource(String name) throws Exception {
		return new File(ConditionsAnsweredTest.class.getResource(name).toURI());
	}

	/** The shipped example. All facts are known for a and c, and none for b. */
	private void example(boolean statesDiffer) throws Exception {
		String facts = "<DataPropertyAssertion><DataProperty IRI=\"#booleanNode\"/>" + individuals("c")
				+ "<Literal datatypeIRI=\"http://www.w3.org/2001/XMLSchema#boolean\">false</Literal></DataPropertyAssertion>"
				+ "<DataPropertyAssertion><DataProperty IRI=\"#booleanNode\"/>" + individuals("a")
				+ "<Literal datatypeIRI=\"http://www.w3.org/2001/XMLSchema#boolean\">true</Literal></DataPropertyAssertion>"
				+ link("categoricalEntityNode", "a", "Maybe") + link("categoricalEntityNode", "c", "No")
				+ link("objectEntityNode", "a", "a") + link("objectEntityNode", "c", "b")
				+ String.format(DIFFERENT, individuals("a", "b", "c"))
				+ (statesDiffer ? String.format(DIFFERENT, individuals("Maybe", "No", "Yes")) : "");
		exampleWith(facts);
	}

	private void exampleWith(String facts) throws Exception {
		String text = new String(Files.readAllBytes(resource("/EntityContextExample.owl").toPath()), StandardCharsets.UTF_8);
		File file = new File(temporary.newFolder(), "Facts.owl");
		Files.write(file.toPath(), text.replace("</Ontology>", facts + "</Ontology>").getBytes(StandardCharsets.UTF_8));
		open(file, "OrdinaryVariableMFrag");
	}

	private static String link(String property, String subject, String object) {
		return "<ObjectPropertyAssertion><ObjectProperty IRI=\"#" + property + "\"/>" + individuals(subject, object)
				+ "</ObjectPropertyAssertion>";
	}

	private static String individuals(String... names) {
		StringBuilder text = new StringBuilder();
		for (String name : names) {
			text.append("<NamedIndividual IRI=\"#").append(name).append("\"/>");
		}
		return text.toString();
	}

	private void open(File file, String name) throws Exception {
		mebn = Protege41CompatiblePROWL2IO.newInstance().loadMebn(file);
		mFrag = mebn.getMFragByName(name);
		context = mFrag.getContextNodeList().get(0);
		knowledge = PROWL2KnowledgeBase.getInstance(mebn, null);
		knowledge.createGenerativeKnowledgeBase(mebn);
	}

	private NodeFormulaTree node(String name, OrdinaryVariable... arguments) throws Exception {
		ResidentNodePointer pointer = new ResidentNodePointer(mebn.getDomainResidentNode(name), null);
		for (int i = 0; i < arguments.length; i++) {
			pointer.addOrdinaryVariable(arguments[i], i);
		}
		return new NodeFormulaTree(name, EnumType.OPERAND, EnumSubType.NODE, pointer);
	}

	private Entity state(String node, String state) {
		ResidentNode resident = mebn.getDomainResidentNode(node);
		for (StateLink link : resident.getPossibleValueLinkList()) {
			if (link.getState().getName().equals(state)) {
				return link.getState();
			}
		}
		throw new IllegalArgumentException(state);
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

	private Boolean ask(NodeFormulaTree condition, String... values) {
		context.setFormulaTree(condition);
		return knowledge.evaluateContextNodeFormula(context, known(values));
	}

	/** Each result has the values in the order of the names, as in "a b". */
	private String search(NodeFormulaTree condition, String... values) {
		((PROWL2KnowledgeBase) knowledge).getSearchContextCache().clear(); // it is kept for a context node, which has another condition now
		context.setFormulaTree(condition);
		SearchResult result = knowledge.evaluateSearchContextNodeFormula(context, known(values));
		if (result == null) {
			return "nothing";
		}
		List<String> names = new ArrayList<String>();
		for (OrdinaryVariable variable : result.getOrdinaryVariableSequence()) {
			names.add(variable.getName());
		}
		List<String> sorted = new ArrayList<String>(new TreeSet<String>(names));
		TreeSet<String> rows = new TreeSet<String>();
		for (String[] row : result.getValuesResultList()) {
			StringBuilder text = new StringBuilder();
			for (String name : sorted) {
				text.append(text.length() == 0 ? "" : " ").append(row[names.indexOf(name)]);
			}
			rows.add(text.toString());
		}
		return rows.toString();
	}

	/** z is each of a, b and c in turn, and then it is searched. b has no facts. */
	private void check(String holdsFor, NodeFormulaTree condition) {
		for (String z : Arrays.asList("a", "b", "c")) {
			assertEquals(condition.getFormulaViewText() + " for " + z, holdsFor.contains(z), ask(condition, "z=" + z));
		}
		List<String> all = holdsFor.isEmpty() ? Collections.<String>emptyList() : Arrays.asList(holdsFor.split(" "));
		assertEquals(condition.getFormulaViewText(), all.isEmpty() ? "nothing" : all.toString(), search(condition));
	}

	@Test
	public void theseConditionsAreAnsweredRight() throws Exception {
		example(true);
		OrdinaryVariable z = mFrag.getOrdinaryVariableList().get(0);
		String yesNo = "booleanNode";
		String states = "categoricalEntityNode";
		String entities = "objectEntityNode";
		Entity a = mebn.getObjectEntityContainer().getEntityInstanceByName("a");
		Entity maybe = state(states, "Maybe");
		check("a", node(yesNo, z));
		check("c", not(node(yesNo, z)));
		check("a", equal(variable(z), entity(a)));
		check("a", equal(entity(a), variable(z)));
		check("b c", not(equal(variable(z), entity(a))));
		check("a", equal(node(states, z), entity(maybe)));
		check("a", equal(entity(maybe), node(states, z)));
		check("c", equal(node(states, z), entity(state(states, "No"))));
		check("", equal(node(states, z), entity(state(states, "Yes"))));
		check("c", not(equal(node(states, z), entity(maybe))));
		check("a", not(not(equal(node(states, z), entity(maybe)))));
		NodeFormulaTree chosen = new NodeFormulaTree("Maybe", EnumType.OPERAND, EnumSubType.ENTITY,
				new StateLink(maybe)); // as the formula editor makes it
		check("a", equal(node(states, z), chosen));
		check("a", equal(node(entities, z), entity(a)));
		check("c", not(equal(node(entities, z), entity(a))));
		check("a", equal(node(entities, z), variable(z)));
		check("c", not(equal(node(entities, z), variable(z))));
		check("a b c", equal(variable(z), variable(z)));
	}

	/** A value that leads back to the variable over another individual isn't the variable itself. */
	@Test
	public void aNodeWhoseValueIsItsOwnArgument() throws Exception {
		String[][] rows = {{"a a", "a"}, {"a b, b a", ""}, {"a b, b c, c a", ""}, {"a b, b b", "b"}, {"a b, b c", ""}};
		for (String[] row : rows) {
			StringBuilder facts = new StringBuilder(String.format(DIFFERENT, individuals("a", "b", "c")));
			for (String fact : row[0].split(", ")) {
				facts.append(link("objectEntityNode", fact.split(" ")[0], fact.split(" ")[1]));
			}
			exampleWith(facts.toString());
			OrdinaryVariable z = mFrag.getOrdinaryVariableList().get(0);
			check(row[1], equal(variable(z), node("objectEntityNode", z)));
			check(row[1], equal(node("objectEntityNode", z), variable(z)));
		}
	}

	@Test
	public void twoVariables() throws Exception {
		example(true);
		OrdinaryVariable z = mFrag.getOrdinaryVariableList().get(0);
		OrdinaryVariable y = new OrdinaryVariable("y", z.getValueType(), mFrag);
		mFrag.addOrdinaryVariable(y);
		NodeFormulaTree same = equal(variable(z), variable(y));
		assertTrue(ask(same, "z=a", "y=a"));
		assertFalse(ask(same, "z=a", "y=b"));
		assertEquals("[b]", search(same, "z=b"));
		assertEquals("[a a, b b, c c]", search(same));
		assertFalse(ask(not(same), "z=a", "y=a"));
		assertTrue(ask(not(same), "z=a", "y=b"));
		assertEquals("[a, c]", search(not(same), "y=b"));
		NodeFormulaTree value = equal(variable(y), node("objectEntityNode", z)); // O(a) = a, O(c) = b
		assertTrue(ask(value, "z=a", "y=a"));
		assertFalse(ask(value, "z=a", "y=b"));
		assertFalse(ask(value, "z=b", "y=b")); // no finding
		assertEquals("[b]", search(value, "z=c"));
		assertEquals("[c]", search(value, "y=b"));
		assertEquals("[a a, b c]", search(value));
		assertFalse(ask(not(value), "z=a", "y=a"));
		assertTrue(ask(not(value), "z=a", "y=b"));
		assertFalse(ask(not(value), "z=b", "y=b")); // no finding, so it isn't known to differ
		assertEquals("[a, c]", search(not(value), "z=c"));
	}

	/** Two arguments: the state was left out of the question, or the question was put together wrong. */
	@Test
	public void aNodeWithTwoArguments() throws Exception {
		open(resource("/VehicleIdentification/VehicleIdentification.owl"), "Speed_MFrag");
		NodeFormulaTree slow = equal(node("MTI", mFrag.getOrdinaryVariableByName("rpt"), mFrag.getOrdinaryVariableByName("t")),
				entity(state("MTI", "Slow")));
		assertTrue(ask(slow, "rpt=Rpt1", "t=T0"));
		assertFalse("it is Medium", ask(slow, "rpt=Rpt2", "t=T0"));
		assertFalse("it isn't known", ask(slow, "rpt=Rpt4", "t=T0"));
		assertEquals("[T0, T1]", search(slow, "rpt=Rpt1"));
		assertEquals("[Rpt1]", search(slow, "t=T0"));
		assertEquals("[Rpt1 T0, Rpt1 T1]", search(slow));
	}

	/** Not "false" and not "nothing found", for a yes-or-no question, a search, and inside another condition. */
	@Test
	public void otherConditionsStop() throws Exception {
		example(true);
		OrdinaryVariable z = mFrag.getOrdinaryVariableList().get(0);
		OrdinaryVariable y = new OrdinaryVariable("y", z.getValueType(), mFrag);
		mFrag.addOrdinaryVariable(y);
		String b = "booleanNode";
		NodeFormulaTree isTrue = entity(state(b, "true"));
		for (NodeFormulaTree condition : Arrays.asList(and(node(b, z), node(b, z)), or(node(b, z), not(node(b, z))),
				implies(node(b, z), node(b, z)), iff(node(b, z), node(b, z)), exists(node(b, y), y), forAll(node(b, y), y),
				equal(node(b, z), isTrue), not(equal(node(b, z), isTrue)), not(and(node(b, z), node(b, z))),
				not(not(or(node(b, z), node(b, z)))), equal(node("objectEntityNode", z), node("objectEntityNode", z)))) {
			String text = condition.getFormulaViewText();
			for (boolean isSearch : new boolean[] {false, true}) {
				try {
					fail(text + ": " + (isSearch ? search(condition) : ask(condition, "z=a")));
				} catch (ConditionNotAnsweredException e) {
					assertEquals(Reason.NOT_SUPPORTED, e.getReason());
					for (String part : Arrays.asList(text, context.getName(), "OrdinaryVariableMFrag")) {
						assertTrue(e.getMessage(), e.getMessage().contains(part));
					}
				}
			}
		}
	}

	/** Without the ontology's word, Maybe and No could be the same. */
	@Test
	public void valuesThatMayBeTheSameStop() throws Exception {
		example(false);
		OrdinaryVariable z = mFrag.getOrdinaryVariableList().get(0);
		NodeFormulaTree isMaybe = equal(node("categoricalEntityNode", z), entity(state("categoricalEntityNode", "Maybe")));
		check("a", isMaybe);
		assertFalse(ask(not(isMaybe), "z=a"));
		assertFalse(ask(not(isMaybe), "z=b"));
		try {
			fail("" + ask(not(isMaybe), "z=c"));
		} catch (ConditionNotAnsweredException e) {
			assertEquals(Reason.NOT_KNOWN_DIFFERENT, e.getReason());
			assertTrue(e.getMessage(), e.getMessage().contains("No, Maybe"));
		}
	}

	@Test
	public void aSearchForATypeWithoutAnEntityStops() throws Exception {
		example(true);
		OrdinaryVariable odd = new OrdinaryVariable("odd", mebn.getTypeContainer().createType("Odd_label"), mFrag);
		mFrag.addOrdinaryVariable(odd);
		try {
			fail(search(equal(variable(odd), variable(odd))));
		} catch (ConditionNotAnsweredException e) {
			assertEquals(Reason.NO_ENTITY, e.getReason());
			assertTrue(e.getMessage(), e.getMessage().contains("odd"));
		}
	}

	/** The whole way of a question from the window, in both languages. */
	@Test
	public void theQuestionStopsWithTheMessage() throws Exception {
		mebn = (MultiEntityBayesianNetwork) UbfIO2.getInstance().load(resource("/VehicleIdentification/VehicleIdentification.ubf"));
		knowledge = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
		context = mebn.getMFragByName("Object_MFrag").getContextNodeList().get(0);
		assertNull(question());
		context.setFormulaTree(and(context.getFormulaTree(), context.getFormulaTree()));
		String english = question();
		assertNotNull("it was answered", english);
		assertTrue(english, english.contains("cannot check the condition"));
		Locale.setDefault(new Locale("pt", "BR"));
		String portuguese = question();
		assertTrue(portuguese, portuguese.contains("n\u00E3o consegue verificar a condi\u00E7\u00E3o"));
		for (String message : Arrays.asList(english, portuguese)) {
			assertTrue(message, message.contains(context.getFormulaTree().getFormulaViewText()));
			assertTrue(message, message.contains("Object_MFrag"));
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
		service.setPolymorphismEnabled(true);
		try {
			service.executeQuery(mebn, knowledge, new LaskeySSBNGenerator(parameters),
					Collections.singletonList(service.createQuery(mebn, "ObjectType", "Obj1")));
			return null;
		} catch (ConditionNotAnsweredException e) {
			return e.getMessage();
		}
	}
}
