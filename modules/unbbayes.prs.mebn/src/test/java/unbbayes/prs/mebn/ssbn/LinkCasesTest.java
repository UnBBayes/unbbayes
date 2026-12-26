package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;

/** Which links of an MFrag are unknown, and what its conditions say in each case (#4173). */
public class LinkCasesTest extends NumberTestModel {

	/** what the test's knowledge base knows, such as {@code Goal(F1)=A1} */
	private final List<String> known = new ArrayList<String>();

	private MFragOf flights() throws Exception {
		clear();
		known.clear();
		type("Airport", "A1", "A2");
		type("City", "C1", "C2");
		type("Flight", "F1", "F2");
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
		mfrag("City_MFrag", "p:Airport").entity("City", "City", "p");
		return mfrag("Flight_MFrag", "f:Flight", "a:Airport", "c:City");
	}

	/** what the knowledge base concludes for a condition by itself */
	private unbbayes.prs.mebn.kb.SearchResult concluded;

	/** @return each case as {@code [links] variables [conditions]}, or {@code never} for a case whose conditions can't hold */
	private List<String> cases(MFragOf fragment, int most, String... arguments) {
		List<OVInstance> values = new ArrayList<OVInstance>();
		for (String each : arguments) {
			String[] parts = each.split("=");
			values.add(OVInstance.getInstance(fragment.variable(parts[0]),
					LiteralEntityInstance.getInstance(parts[1], fragment.variable(parts[0]).getValueType())));
		}
		KnowledgeBase kb = (KnowledgeBase) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { KnowledgeBase.class }, (proxy, method, args) -> {
			if (method.getName().equals("evaluateSearchContextNodeFormula")) {
				return concluded;
			}
			if (!method.getName().equals("searchFinding")) {
				throw new UnsupportedOperationException(method.getName());
			}
			String node = args[0].toString().replaceAll("\\(.*", "") + "(" + ((List<?>) args[1]).stream().map(o -> ((OVInstance) o).getEntity().getInstanceName())
					.reduce((x, y) -> x + "," + y).get() + ")=";
			for (String each : known) {
				if (each.startsWith(node)) {
					return new StateLink((ObjectEntityInstance) mebn.getObjectEntityContainer().getEntityInstanceByName(each.substring(node.length())));
				}
			}
			return null;
		});
		List<String> out = new ArrayList<String>();
		for (LinkCases.Case each : LinkCases.of(fragment.mfrag, values, java.util.Collections.<LinkCases.Link, unbbayes.prs.mebn.entity.Entity>emptyMap(), kb, most)) {
			List<String> links = new ArrayList<String>();
			each.links.forEach((link, entity) -> links.add(link + "=" + entity.getName()));
			Map<String, String> variables = new java.util.TreeMap<String, String>();
			each.variables.forEach((variable, entity) -> variables.put(variable.getName(), entity));
			out.add(links + " " + (each.contradiction ? "never" : variables) + " " + each.conditions);
		}
		return out;
	}

	@Test
	public void oneCaseForEachEntity() throws Exception {
		MFragOf fragment = flights();
		fragment.link("a", "Goal", "f");
		List<String> cases = cases(fragment, 10, "f=F1");
		assertEquals("the knowledge base isn't asked what a is", "[[Goal(F1)=A1] {a=A1} [], [Goal(F1)=A2] {a=A2} []]", cases.toString());
		assertEquals("[[Goal(F1)=A1] never [], [Goal(F1)=A2] {a=A2} []]", cases(fragment, 10, "f=F1", "a=A2").toString());
		known.add("Goal(F1)=A2");
		assertEquals(1, cases(fragment, 10, "f=F1").size());
		assertEquals("only F1's goal is known", 2, cases(fragment, 10, "f=F2").size());
		assertEquals("no flight is given", 1, cases(fragment, 10, "a=A1").size());
	}

	@Test
	public void aLinkBehindALink() throws Exception {
		MFragOf fragment = flights();
		fragment.linkReversed("c", "City", "a");
		fragment.link("a", "Goal", "f");
		List<String> links = new ArrayList<String>();
		for (String each : cases(fragment, 10, "f=F1")) {
			links.add(each.substring(0, each.indexOf(']') + 1));
		}
		assertEquals("[[Goal(F1)=A1, City(A1)=C1], [Goal(F1)=A1, City(A1)=C2], [Goal(F1)=A2, City(A2)=C1], [Goal(F1)=A2, City(A2)=C2]]", links.toString());
		known.add("City(A1)=C1");
		assertEquals(3, cases(fragment, 10, "f=F1").size());
		try {
			fail(cases(fragment, 2, "f=F1").toString());
		} catch (LinkCases.TooManyException e) {
			assertEquals("Goal(F1)", e.links.get(0).toString());
		}
	}

	/** An ontology's reasoner can do that (#4173, PR-OWL 2's rdf:type). */
	@Test
	public void aLinkThatTheKnowledgeBaseConcludesIsKnown() throws Exception {
		MFragOf fragment = flights();
		fragment.link("a", "Goal", "f");
		concluded = new unbbayes.prs.mebn.kb.SearchResult(new unbbayes.prs.mebn.OrdinaryVariable[] { fragment.variable("a") });
		assertEquals("it concludes nothing", 2, cases(fragment, 10, "f=F1").size());
		concluded.addResult(new String[] { "A2" });
		assertEquals(1, cases(fragment, 10, "f=F1").size());
		concluded.addResult(new String[] { "A1" });
		assertEquals("one of two isn't known", 2, cases(fragment, 10, "f=F1").size());
	}

	@Test
	public void aLinkWithoutAnyEntityHasNoCases() throws Exception {
		type("Airport");
		type("Flight", "F1");
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
		MFragOf fragment = mfrag("Flight_MFrag", "f:Flight", "a:Airport");
		fragment.link("a", "Goal", "f");
		List<String> cases = cases(fragment, 10, "f=F1");
		assertEquals(cases.toString(), 1, cases.size());
		assertTrue(cases.toString(), cases.get(0).startsWith("[] {} ["));
	}

	@Test
	public void theModelKeepsItsConditions() throws Exception {
		MFragOf fragment = flights();
		fragment.link("a", "Goal", "f");
		String before = fragment.mfrag.getContextNodeList().toString();
		cases(fragment, 10, "f=F1");
		assertEquals(before, fragment.mfrag.getContextNodeList().toString());
		assertEquals(Collections.emptyList(), findings());
	}
}
