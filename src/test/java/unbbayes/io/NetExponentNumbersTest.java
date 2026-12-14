package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Probabilities written in exponent form, as other tools do (bnlearn's Pathfinder writes
 * {@code 0.000e+00}): NetIO reads them as one number (issue #1684). The tokenizer used to cut
 * {@code 0.000e+00} at the sign and reject the potential table.
 */
public class NetExponentNumbersTest {

	/** A two-state root node whose table is the given text, in a minimal NET file. */
	private static File net(String table) throws Exception {
		String text = "net\n{\n}\nnode A\n{\n states = (\"a0\" \"a1\");\n}\n"
				+ "potential (A)\n{\n data = (" + table + ");\n}\n";
		File f = NodeHierarchyRoundTripTest.tempFile(".net");
		Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return f;
	}

	private static PotentialTable table(String data) throws Exception {
		ProbabilisticNetwork loaded = (ProbabilisticNetwork) new NetIO().load(net(data));
		return ((ProbabilisticNode) loaded.getNode("A")).getProbabilityFunction();
	}

	/** The exponent with a plus sign, the case of the issue: 0.000e+00 is zero and 1.000e+00 is one. */
	@Test
	public void plusExponentIsOneNumber() throws Exception {
		PotentialTable t = table("0.000e+00 1.000e+00");
		assertEquals(0f, t.getValue(0), 0f);
		assertEquals(1f, t.getValue(1), 0f);
	}

	/** The other forms from the issue: 1e-5, 1E+3, -2.5e-07 and .5e1, next to plain numbers. */
	@Test
	public void otherExponentForms() throws Exception {
		assertEquals(1e-5f, table("1e-5 0.5").getValue(0), 1e-12f);
		assertEquals(1000f, table("1E+3 0.5").getValue(0), 0f);
		assertEquals(-2.5e-07f, table("-2.5e-07 0.5").getValue(0), 1e-12f);
		assertEquals(5f, table(".5e1 0.5").getValue(0), 0f);
		assertEquals(0.25f, table("0.25 0.75").getValue(0), 0f);
	}

	/** A malformed number is still an error with the line, not a silent value. */
	@Test
	public void malformedNumberIsReportedWithItsLine() throws Exception {
		try {
			table("0.5e+x 0.5");
			fail("0.5e+x is not a number");
		} catch (Exception e) {
			assertTrue(e.getMessage(), e.getMessage().contains("l."));
		}
	}
}
