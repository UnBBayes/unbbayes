package unbbayes.prs.oobn.compiler;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;
import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.gui.oobn.node.OOBNNodeGraphicalWrapper;
import unbbayes.prs.Node;
import unbbayes.prs.msbn.AbstractMSBN;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IOOBNNode;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.impl.OOBNToSingleAgentMSBNCompiler;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;

/** Compiling an OOBN gives its sections in the same order every time (issue #522). */
public class OOBNCompileOrderTest extends TestCase {

	private IObjectOrientedBayesianNetwork load() throws Exception {
		File f = new File(getClass().getResource("/StarTrek/HarmPotentialST4T3.oobn").toURI());
		return (IObjectOrientedBayesianNetwork) DefaultOOBNIO.newInstance(
				ObjectOrientedBayesianNetwork.newInstance("")).load(f);
	}

	private IOOBNClass mainClass(IObjectOrientedBayesianNetwork oobn) {
		for (IOOBNClass c : oobn.getOOBNClassList()) {
			if (c.getClassName().equalsIgnoreCase("HarmPotentialST4T3")) {
				return c;
			}
		}
		fail("class not found");
		return null;
	}

	public void testAllNodesKeepTheOrderOfTheClassNetwork() throws Exception {
		for (IOOBNClass c : load().getOOBNClassList()) {
			List<String> expected = new ArrayList<String>();
			for (Node n : c.getNetwork().getNodes()) {
				if (n instanceof OOBNNodeGraphicalWrapper) {
					expected.add(((OOBNNodeGraphicalWrapper) n).getWrappedNode().getName());
				}
			}
			List<String> actual = new ArrayList<String>();
			for (IOOBNNode n : c.getAllNodes()) {
				actual.add(n.getName());
			}
			assertEquals(c.getClassName(), expected, actual);
		}
	}

	public void testCompiledSectionsAreInTheSameOrderEveryTime() throws Exception {
		List<String> first = null;
		for (int run = 0; run < 5; run++) {
			IObjectOrientedBayesianNetwork oobn = load();
			AbstractMSBN msbn = (AbstractMSBN) OOBNToSingleAgentMSBNCompiler.newInstance()
					.compile(oobn, mainClass(oobn));
			List<String> names = new ArrayList<String>();
			for (int i = 0; i < msbn.getNetCount(); i++) {
				names.add(msbn.getNetAt(i).getName());
			}
			if (first == null) {
				first = names;
			} else {
				assertEquals("run " + run, first, names);
			}
		}
	}
}
