package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Hunt 2026-12-09, core file I/O: example files across formats, tiny/extreme values, corrupted bytes. */
public class IoCrossFormatHuntTest {

	static class SkipException extends RuntimeException { private static final long serialVersionUID = 1L; }

	static ProbabilisticNetwork loadAny(File f) throws Exception {
		if (f.getName().endsWith(".net")) return (ProbabilisticNetwork) new NetIO().load(f);
		return new XMLBIFIO().load(f);
	}

	/** Every example .net and .xml (non-ID) saved to the other format must keep names, states, arcs and CPTs. */
	@Test public void examplesSurviveNetToXmlbifAndBack() throws Exception {
		List<String> bad = new ArrayList<String>();
		for (String dir : new String[] { "examples/bn/net", "examples/bn/xml-bif" }) {
			File[] fs = new File(dir).listFiles();
			if (fs == null) continue;
			for (File f : fs) {
				if (!(f.getName().endsWith(".net") || f.getName().endsWith(".xml"))) continue;
				try {
					ProbabilisticNetwork a = loadAny(f);
					for (Node nd : a.getNodes()) if (!nd.getClass().equals(ProbabilisticNode.class)) throw new SkipException();
					File t1 = File.createTempFile("xfmt", ".xml"); t1.deleteOnExit();
					new XMLBIFIO().save(t1, a);
					ProbabilisticNetwork b = new XMLBIFIO().load(t1);
					File t2 = File.createTempFile("xfmt", ".net"); t2.deleteOnExit();
					new NetIO().save(t2, b);
					ProbabilisticNetwork c = (ProbabilisticNetwork) new NetIO().load(t2);
					IoFuzzHuntTest.compare(a, b, false);
					IoFuzzHuntTest.compare(a, c, false);
				} catch (SkipException skip) { /* decision/utility/continuous nodes: not representable in both formats */ }
				catch (Throwable t) {
					bad.add(f.getName() + ": " + t);
				}
			}
		}
		if (!bad.isEmpty()) fail(bad.toString());
	}

	/** Expected: a probability of 1e-30 or exactly 0/1 survives a .net round trip. */
	@Test public void netExtremeProbabilities() throws Exception {
		for (double p : new double[] { 1e-30, 1e-12, 0.0, 1.0, 0.99999994 }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("e");
			ProbabilisticNode n = new ProbabilisticNode();
			n.setName("A"); n.appendState("a"); n.appendState("b");
			n.getProbabilityFunction().addVariable(n);
			n.getProbabilityFunction().setValue(0, (float) p);
			n.getProbabilityFunction().setValue(1, (float) (1 - p));
			net.addNode(n);
			for (String fmt : new String[] { "net", "xmlbif" }) {
				File f = File.createTempFile("ext", "." + fmt); f.deleteOnExit();
				ProbabilisticNetwork back;
				if (fmt.equals("net")) { new NetIO().save(f, net); back = (ProbabilisticNetwork) new NetIO().load(f); }
				else { new XMLBIFIO().save(f, net); back = new XMLBIFIO().load(f); }
				PotentialTable t = ((ProbabilisticNode) back.getNode("A")).getProbabilityFunction();
				assertEquals(fmt + " p=" + p, (float) p, t.getValue(0), 0f);
				assertEquals(fmt + " 1-p=" + p, (float) (1 - p), t.getValue(1), 0f);
			}
		}
	}

	/** Expected: a node with 300 states and a chain of 300 nodes round trip in both formats. */
	@Test public void bigShapes() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("big");
		ProbabilisticNode prev = null;
		for (int i = 0; i < 300; i++) {
			ProbabilisticNode n = new ProbabilisticNode();
			n.setName("C" + i); n.appendState("0"); n.appendState("1");
			n.getProbabilityFunction().addVariable(n);
			net.addNode(n);
			if (prev != null) net.addEdge(new Edge(prev, n));
			PotentialTable t = n.getProbabilityFunction();
			for (int k = 0; k < t.tableSize(); k++) t.setValue(k, 0.5f);
			prev = n;
		}
		ProbabilisticNode w = new ProbabilisticNode();
		w.setName("Wide");
		for (int s = 0; s < 300; s++) w.appendState("s" + s);
		w.getProbabilityFunction().addVariable(w);
		for (int s = 0; s < 300; s++) w.getProbabilityFunction().setValue(s, 1f / 300);
		net.addNode(w);
		for (String fmt : new String[] { "net", "xmlbif" }) {
			File f = File.createTempFile("big", "." + fmt); f.deleteOnExit();
			ProbabilisticNetwork back;
			if (fmt.equals("net")) { new NetIO().save(f, net); back = (ProbabilisticNetwork) new NetIO().load(f); }
			else { new XMLBIFIO().save(f, net); back = new XMLBIFIO().load(f); }
			IoFuzzHuntTest.compare(net, back, false);
		}
	}

	/**
	 * Expected: a file with a few random bytes flipped either loads or throws a checked exception
	 * within seconds. Actual is whatever the assertion message lists (unchecked exception or timeout).
	 */
	@org.junit.Ignore("#1198")
	@Test(timeout = 120000) public void corruptedBytesFailCleanly() throws Exception {
		List<String> bad = new ArrayList<String>();
		for (String path : new String[] { "examples/bn/net/ChestClinic.net", "examples/bn/xml-bif/AsiaDescricao.xml" }) {
			byte[] orig = java.nio.file.Files.readAllBytes(new File(path).toPath());
			Random r = new Random(7);
			int unchecked = 0;
			String first = null;
			java.util.Map<String,Integer> hist = new java.util.TreeMap<String,Integer>();
			for (int it = 0; it < 300; it++) {
				byte[] b = orig.clone();
				int flips = 1 + r.nextInt(3);
				for (int k = 0; k < flips; k++) b[r.nextInt(b.length)] = (byte) r.nextInt(256);
				File f = File.createTempFile("cor", path.endsWith(".net") ? ".net" : ".xml");
				f.deleteOnExit();
				java.nio.file.Files.write(f.toPath(), b);
				try { loadAny(f); }
				catch (java.io.IOException e) { /* ok */ }
				catch (Throwable t) { unchecked++; hist.merge(t.getClass().getSimpleName(), 1, Integer::sum); if (first == null) first = it + ":" + t; }
			}
			if (unchecked > 0) bad.add(path + " unchecked=" + unchecked + "/300 types=" + hist + " first=" + first);
		}
		if (!bad.isEmpty()) fail(bad.toString());
	}

	/**
	 * Shrunk from corruptedBytesFailCleanly. Expected: a .net file whose probability value is
	 * garbage ("x") fails with a checked IOException (LoadException). Actual: unchecked
	 * NumberFormatException from NetIO.
	 */
	@org.junit.Ignore("#1198")
	@Test public void netGarbageProbabilityFailsWithCheckedException() throws Exception {
		String text = new String(java.nio.file.Files.readAllBytes(new File("examples/bn/net/ChestClinic.net").toPath()), "ISO-8859-1");
		int at = text.indexOf("data = (");
		org.junit.Assert.assertTrue(at > 0);
		int num = at + "data = (".length();
		String broken = text.substring(0, num) + " x " + text.substring(num + 1);
		File f = File.createTempFile("garb", ".net");
		f.deleteOnExit();
		java.nio.file.Files.write(f.toPath(), broken.getBytes("ISO-8859-1"));
		try { new NetIO().load(f); }
		catch (java.io.IOException expected) { /* ok */ }
	}
}
