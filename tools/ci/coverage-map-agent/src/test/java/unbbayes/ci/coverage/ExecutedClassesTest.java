package unbbayes.ci.coverage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.TreeSet;

import org.junit.Test;

/** The reader of JaCoCo's execution data, on data written by hand in JaCoCo's format. */
public class ExecutedClassesTest {

	private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
	private final DataOutputStream out = new DataOutputStream(bytes);

	private void header(int version) throws IOException {
		out.writeByte(0x01);
		out.writeChar(0xC0C0);
		out.writeChar(version);
		out.writeByte(0x10);
		out.writeUTF("a session");
		out.writeLong(1);
		out.writeLong(2);
	}

	/** A class block with the given number of probes, stored as a 7-bit integer and one bit per probe. */
	private void classBlock(String name, int probes) throws IOException {
		out.writeByte(0x11);
		out.writeLong(42);
		out.writeUTF(name);
		if (probes > 127) {
			out.writeByte(0x80 | (probes & 0x7F));
			out.writeByte(probes >> 7);
		} else {
			out.writeByte(probes);
		}
		for (int i = 0; i < probes; i += 8) {
			out.writeByte(0x11); // looks like a block start, so a wrong length would be noticed
		}
	}

	@Test
	public void readsEveryClassWhateverItsNumberOfProbes() throws IOException {
		header(0x1007);
		classBlock("unbbayes/prs/Node", 3);
		classBlock("unbbayes/prs/Node$1", 8);
		classBlock("unbbayes/prs/bn/ProbabilisticNetwork", 300);
		classBlock("a/Last", 9);
		assertEquals(new TreeSet<String>(Arrays.asList("a.Last", "unbbayes.prs.Node", "unbbayes.prs.Node$1",
				"unbbayes.prs.bn.ProbabilisticNetwork")), ExecutedClasses.read(new ByteArrayInputStream(bytes.toByteArray())));
	}

	@Test
	public void refusesAnotherFormatVersion() throws IOException {
		header(0x1008);
		try {
			ExecutedClasses.read(new ByteArrayInputStream(bytes.toByteArray()));
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("0x1007"));
			return;
		}
		fail("a new JaCoCo format must be noticed, not read as something else");
	}
}
