package unbbayes.io;

import java.io.File;

import org.junit.Ignore;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Shrunk probes: one odd string in a node name / state name / description, per format. */
public class IoOddStringHuntTest {

	static ProbabilisticNetwork tiny(String name, String state, String desc) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("t");
		ProbabilisticNode a = new ProbabilisticNode();
		a.setName(name);
		a.setDescription(desc);
		a.appendState("yes" + state);
		a.appendState("no");
		a.setPosition(50, 60);
		a.getProbabilityFunction().addVariable(a);
		net.addNode(a);
		ProbabilisticNode b = new ProbabilisticNode();
		b.setName("B");
		b.appendState("t");
		b.appendState("f");
		b.setPosition(150, 60);
		b.getProbabilityFunction().addVariable(b);
		net.addNode(b);
		net.addEdge(new Edge(a, b));
		a.getProbabilityFunction().setValue(0, 0.3f);
		a.getProbabilityFunction().setValue(1, 0.7f);
		for (int i = 0; i < 4; i++) b.getProbabilityFunction().setValue(i, i % 2 == 0 ? 0.25f : 0.75f);
		return net;
	}

	static void check(String fmt, String name, String state, String desc) throws Exception {
		ProbabilisticNetwork net = tiny(name, state, desc);
		File f = File.createTempFile("odd", "." + fmt);
		f.deleteOnExit();
		ProbabilisticNetwork back;
		if (fmt.equals("net")) {
			new NetIO().save(f, net);
			back = (ProbabilisticNetwork) new NetIO().load(f);
		} else {
			new XMLBIFIO().save(f, net);
			back = new XMLBIFIO().load(f);
		}
		IoFuzzHuntTest.compare(net, back, true);
	}

	private void one(String fmt, String name, String state) throws Exception {
		check(fmt, name, state, "d");
	}

	/*
	 * Expected: a node named "N a b" (space; a normal name such as "Lung Cancer") is read back
	 * with the same name. Actual: LoadException "l.9: Missing '{'" - NetIO.save writes the name
	 * unquoted, so the .net file it just wrote cannot be loaded (NetIO name handling; only
	 * parentheses were fixed, see NetNodeNameRoundTripTest).
	 */
	@Ignore("#775") @Test public void netNodeNameWithSpaceRoundTrips() throws Exception { one("net", "N a b", ""); }

	/* Same as above for a comma in the name: expected same name back, actual LoadException. */
	@Ignore("#775") @Test public void netNodeNameWithCommaRoundTrips() throws Exception { one("net", "N a,b", ""); }

	/* Same for a quote in the name: expected same name back, actual LoadException. */
	@Ignore("#775") @Test public void netNodeNameWithQuoteRoundTrips() throws Exception { one("net", "N a\"b", ""); }

	/*
	 * Expected: state "yes a<TAB>b" is read back unchanged. Actual: "yes a b" (tab became a
	 * space), apparently XML attribute/text whitespace normalisation in XMLBIFIO.
	 */
	@Ignore("#777") @Test public void xmlbifStateWithTabRoundTrips() throws Exception { one("xmlbif", "N", "a\tb"); }

	/* Expected: state "yes a<LF>b" unchanged. Actual: the line feed becomes a space. */
	@Ignore("#777") @Test public void xmlbifStateWithNewlineRoundTrips() throws Exception { one("xmlbif", "N", "a\nb"); }

	/* Expected: name "N a<TAB>b" unchanged. Actual: the node is not found by that name after loading. */
	@Ignore("#777") @Test public void xmlbifNodeNameWithTabRoundTrips() throws Exception { one("xmlbif", "N a\tb", ""); }

	/* Control, passes on main: Unicode, ampersand, angle brackets, backslash in states of both formats. */
	@Test public void controlStatesWithSpecialCharacters() throws Exception {
		for (String o : new String[] { "caf\u00e9", "\u65e5\u672c\u8a9e", "a&b<c>", "a\\b", "a\"b", "a,b", "a;b", "{x}", "#h", "//c" }) {
			one("net", "N", o);
			one("xmlbif", "N", o);
		}
	}
}
