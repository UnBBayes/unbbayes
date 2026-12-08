package unbbayes.util.dseparation.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import junit.framework.TestCase;
import unbbayes.prs.INode;

/**
 * Regression test for #192: getAllDSeparatedNodes must agree with calling
 * isDSeparated once per candidate node, even if the candidates are every node.
 */
public class MSeparationUtilityAllNodesTest extends TestCase {

	private Map<String, INode> nodes;

	protected void setUp() throws Exception {
		super.setUp();
		nodes = new HashMap<String, INode>();
		for (String n : new String[] { "A", "S", "T", "L", "B", "E", "X", "D" }) {
			INode pn = new unbbayes.prs.bn.ProbabilisticNode();
			pn.setName(n);
			nodes.put(n, pn);
		}
		// the "asia" network
		String[][] edges = { { "A", "T" }, { "S", "L" }, { "S", "B" }, { "T", "E" }, { "L", "E" },
				{ "E", "X" }, { "E", "D" }, { "B", "D" } };
		for (String[] e : edges) {
			nodes.get(e[0]).addChildNode(nodes.get(e[1]));
			nodes.get(e[1]).addParentNode(nodes.get(e[0]));
		}
	}

	private Set<INode> set(String... names) {
		Set<INode> ret = new HashSet<INode>();
		for (String n : names) {
			ret.add(nodes.get(n));
		}
		return ret;
	}

	private void check(Set<INode> from, Set<INode> separators) {
		MSeparationUtility util = MSeparationUtility.newInstance();
		Set<INode> all = new HashSet<INode>(nodes.values());
		Set<INode> expected = new HashSet<INode>();
		for (INode n : all) {
			if (from.contains(n) || separators.contains(n)) {
				continue;
			}
			if (util.isDSeparated(all, from, new HashSet<INode>(java.util.Collections.singleton(n)), separators)) {
				expected.add(n);
			}
		}
		assertEquals(expected, util.getAllDSeparatedNodes(all, from, separators));
	}

	public void testAsiaFromAWithNoEvidence() {
		assertEquals(set("S", "L", "B"),
				MSeparationUtility.newInstance().getAllDSeparatedNodes(new HashSet<INode>(nodes.values()), set("A"), set()));
	}

	public void testAsiaFromTWithNoEvidence() {
		assertEquals(set("S", "L", "B"),
				MSeparationUtility.newInstance().getAllDSeparatedNodes(new HashSet<INode>(nodes.values()), set("T"), set()));
	}

	public void testAgreesWithPerNodeLoop() {
		String[] names = { "A", "S", "T", "L", "B", "E", "X", "D" };
		for (String f : names) {
			check(set(f), set());
			for (String z : names) {
				if (!z.equals(f)) {
					check(set(f), set(z));
				}
			}
		}
	}
}
