package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;

/** What a search finds when nobody knows some of the links (#4183), with a real knowledge base. */
public class SearchedLinksTest extends NumberTestModel {

	private MFragOf flights() throws Exception {
		clear();
		type("Airport", "A1", "A2", "A3");
		type("City", "C1", "C2");
		type("Flight", "F1", "F2", "F3");
		MFragOf goal = mfrag("Goal_MFrag", "g:Flight");
		goal.entity("Goal", "Airport", "g");
		mfrag("Alt_MFrag", "h:Flight").entity("Alt", "Airport", "h");
		mfrag("City_MFrag", "p:Airport").entity("City", "City", "p");
		mfrag("Cancelled_MFrag", "q:Flight").bool("Cancelled", "q");
		return mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:City");
	}

	private String search(MFragOf fragment, long most, String variable, String entity) throws Exception {
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		List<RandomVariableFinding> added = new ArrayList<RandomVariableFinding>();
		try {
			new MEBNQueryService().fillKnowledgeBase(mebn, kb);
			for (Finding each : findings()) {
				RandomVariableFinding finding = HeadlessMebn.toFinding(mebn, each);
				finding.getNode().addRandomVariableFinding(finding);
				added.add(finding);
				kb.insertRandomVariableFinding(finding);
			}
			List<OVInstance> known = new ArrayList<OVInstance>();
			known.add(OVInstance.getInstance(fragment.variable(variable), LiteralEntityInstance.getInstance(entity, fragment.variable(variable).getValueType())));
			List<String> out = new ArrayList<String>();
			for (SearchedLinks.Found each : SearchedLinks.of(fragment.mfrag, known, kb, kb::getEntityByType, most, null, null)) {
				out.add(each.toString().replaceAll(" \\((Airport|City)\\)", ""));
			}
			java.util.Collections.sort(out); // the knowledge base has an order of its own
			return out.toString();
		} finally {
			added.forEach(finding -> finding.getNode().removeRandomVariableFinding(finding));
			kb.destroy();
		}
	}

	@Test
	public void aFlightCountsWhereItCouldBe() throws Exception {
		MFragOf busy = flights();
		busy.link("a", "Goal", "f");
		find("Goal", "A1", "F1");
		find("Goal", "A2", "F2");
		assertEquals("F1 is there for sure, F2 is elsewhere, and nobody knows about F3", "[[F1] sure, [F3] [{Goal(F3)=A1}]]", search(busy, 100, "a", "A1"));
		assertEquals("[[F3] [{Goal(F3)=A3}]]", search(busy, 100, "a", "A3"));
	}

	/** The variable c follows from f, so only the flights are tried: a city has the flights to its airports. */
	@Test
	public void aLinkBehindALink() throws Exception {
		MFragOf busy = flights();
		busy.link("a", "Goal", "f");
		busy.link("c", "City", "a");
		find("Goal", "A1", "F1");
		find("Goal", "A2", "F2");
		find("City", "C1", "A1");
		find("City", "C2", "A2");
		assertEquals("[[F1] sure, [F3] [{Goal(F3)=A1}, {Goal(F3)=A3, City(A3)=C1}]]", search(busy, 100, "c", "C1"));
	}

	@Test
	public void twoLinksInOneCondition() throws Exception {
		MFragOf busy = flights();
		busy.condition(busy.or(busy.isLink("a", "Goal", "f"), busy.isLink("a", "Alt", "f")));
		find("Goal", "A1", "F1");
		find("Goal", "A2", "F2");
		find("Alt", "A3", "F2");
		find("Alt", "A2", "F3");
		assertEquals("Alt(F1) makes no difference", "[[F1] sure, [F3] [{Goal(F3)=A1}]]", search(busy, 100, "a", "A1"));
	}

	/** Another condition leaves a flight out. What nobody observed counts as false, as without a search. */
	@Test
	public void otherConditions() throws Exception {
		MFragOf busy = flights();
		busy.link("a", "Goal", "f");
		busy.condition(busy.isTrue("Cancelled", "f"));
		find("Cancelled", "true", "F1");
		find("Cancelled", "false", "F2");
		assertEquals("[[F1] [{Goal(F1)=A1}]]", search(busy, 100, "a", "A1"));
	}

	@Test
	public void tooManyAreRefused() throws Exception {
		MFragOf busy = flights();
		busy.link("a", "Goal", "f");
		search(busy, 9, "a", "A1");
		for (int most : new int[] { 2, 8 }) {
			try {
				search(busy, most, "a", "A1");
				fail("three flights with three airports each are nine questions");
			} catch (SearchedLinks.TooManyException e) {
				// as it should be
			}
		}
	}
}
