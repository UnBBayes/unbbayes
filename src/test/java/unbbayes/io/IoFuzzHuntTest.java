package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Controls (pass on main): randomised round trips of .net and .xmlbif with odd names, states and descriptions. */
public class IoFuzzHuntTest {

	static final String[] ODD = { "plain", "with space", "café", "日本語", "a\"b", "a'b", "a&b<c>",
			"a\\b", "tab\there", "x(1)", "a,b", "1st", "a-b", "a.b", "a;b", "a=b", "{x}", "%pct", "#h", "//c", "/*c*/" };

	static ProbabilisticNetwork build(long seed, boolean odd) throws Exception {
		Random r = new Random(seed);
		ProbabilisticNetwork net = new ProbabilisticNetwork("net" + seed);
		int n = 2 + r.nextInt(5);
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < n; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(odd ? "N" + i + ODD[r.nextInt(ODD.length)].replace('\t', '_') : "N" + i);
			node.setDescription(odd ? ODD[r.nextInt(ODD.length)] : "d" + i);
			int ns = 2 + r.nextInt(odd ? 6 : 3);
			for (int s = 0; s < ns; s++) {
				node.appendState("s" + s + (odd ? ODD[r.nextInt(ODD.length)] : ""));
			}
			node.setPosition(20 + r.nextInt(500), 20 + r.nextInt(500));
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			nodes.add(node);
		}
		for (int i = 1; i < n; i++) {
			for (int j = 0; j < i; j++) {
				if (r.nextInt(3) == 0) {
					net.addEdge(new Edge(nodes.get(j), nodes.get(i)));
				}
			}
		}
		for (ProbabilisticNode node : nodes) {
			PotentialTable t = node.getProbabilityFunction();
			int own = node.getStatesSize();
			for (int base = 0; base < t.tableSize(); base += own) {
				double sum = 0;
				double[] v = new double[own];
				for (int k = 0; k < own; k++) {
					v[k] = r.nextInt(4) == 0 ? 1e-9 * (1 + r.nextInt(9)) : 0.01 + r.nextDouble();
					sum += v[k];
				}
				for (int k = 0; k < own; k++) {
					t.setValue(base + k, (float) (v[k] / sum));
				}
			}
		}
		return net;
	}

	static void compare(ProbabilisticNetwork a, ProbabilisticNetwork b, boolean positions) {
		assertEquals(a.getNodeCount(), b.getNodeCount());
		for (Node x : a.getNodes()) {
			Node y = b.getNode(x.getName());
			assertNotNull("node " + x.getName(), y);
			assertEquals(x.getName(), x.getDescription(), y.getDescription());
			assertEquals(x.getName() + " states", x.getStatesSize(), y.getStatesSize());
			for (int s = 0; s < x.getStatesSize(); s++) {
				assertEquals(x.getName() + " state " + s, x.getStateAt(s), y.getStateAt(s));
			}
			List<String> px = new ArrayList<String>(), py = new ArrayList<String>();
			for (unbbayes.prs.INode p : x.getParentNodes()) px.add(p.getName());
			for (unbbayes.prs.INode p : y.getParentNodes()) py.add(p.getName());
			assertEquals(x.getName() + " parents", new java.util.TreeSet<String>(px), new java.util.TreeSet<String>(py));
			PotentialTable tx = ((ProbabilisticNode) x).getProbabilityFunction();
			PotentialTable ty = ((ProbabilisticNode) y).getProbabilityFunction();
			assertEquals(tx.tableSize(), ty.tableSize());
			for (int i = 0; i < tx.tableSize(); i++) {
				int[] c = tx.getMultidimensionalCoord(i);
				int[] d = new int[c.length];
				for (int v = 0; v < c.length; v++) {
					String vn = ((Node) tx.getVariableAt(v)).getName();
					for (int w = 0; w < d.length; w++) {
						if (((Node) ty.getVariableAt(w)).getName().equals(vn)) d[w] = c[v];
					}
				}
				assertEquals(x.getName() + " cell " + i, tx.getValue(i), ty.getValue(d), 1e-7f);
			}
			if (positions) {
				assertEquals(x.getName() + " x", x.getPosition().getX(), y.getPosition().getX(), 0.5);
				assertEquals(x.getName() + " y", x.getPosition().getY(), y.getPosition().getY(), 0.5);
			}
		}
	}

	private void run(String fmt, boolean odd, Locale loc) throws Exception {
		Locale old = Locale.getDefault();
		Locale.setDefault(loc);
		try {
			for (long seed = 0; seed < 60; seed++) {
				ProbabilisticNetwork net = build(seed, odd);
				File f = File.createTempFile("fuzz", "." + fmt);
				f.deleteOnExit();
				ProbabilisticNetwork back;
				try {
					if (fmt.equals("net")) {
						new NetIO().save(f, net);
						back = (ProbabilisticNetwork) new NetIO().load(f);
					} else {
						new XMLBIFIO().save(f, net);
						back = new XMLBIFIO().load(f);
					}
					compare(net, back, true);
				} catch (Throwable t) {
					throw new AssertionError("fmt=" + fmt + " odd=" + odd + " loc=" + loc + " seed=" + seed + ": " + t, t);
				}
			}
		} finally {
			Locale.setDefault(old);
		}
	}

	@Test public void netPlain() throws Exception { run("net", false, Locale.US); }
	@Test public void netGerman() throws Exception { run("net", false, new Locale("de", "DE")); }
	@Test public void xmlPlain() throws Exception { run("xmlbif", false, Locale.US); }
	@Test public void xmlGerman() throws Exception { run("xmlbif", false, new Locale("de", "DE")); }
}
