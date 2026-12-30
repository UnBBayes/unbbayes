package unbbayes.prs.prm.compiler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import unbbayes.io.prm.DefaultSQLPRMIO;
import unbbayes.prs.prm.IAttributeDescriptor;
import unbbayes.prs.prm.IAttributeValue;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMClass;
import unbbayes.prs.prm.IPRMObject;

/** The examples that ship with the plug-in hold only values that are states of their attributes (#4667). */
public class ShippedExamplesTest {

	private static final String[] EXAMPLES = { "examples/BloodType.sql", "examples/BloodType_AUX.sql",
			"examples/Lahore/LahoreBombing.sql" };

	@Test
	public void everyValueIsAState() throws Exception {
		List<String> wrong = new ArrayList<String>();
		for (String example : EXAMPLES) {
			for (IAttributeValue cell : cells(load(example))) {
				IAttributeDescriptor attribute = cell.getAttributeDescriptor();
				String value = cell.getValue();
				if (attribute.getStatesSize() > 0 && value != null && value.length() > 0 && !isState(attribute, value)) {
					wrong.add(example + ": " + cell + " = " + value);
				}
			}
		}
		assertEquals(Collections.emptyList(), wrong);
	}

	/** One empty cell of each attribute: compiling every cell is slow, and the test above checks every value. */
	@Test
	public void theLahoreExampleCompiles() throws Exception {
		IPRM prm = load(EXAMPLES[2]);
		Set<IAttributeDescriptor> compiled = new HashSet<IAttributeDescriptor>();
		for (IAttributeValue cell : cells(prm)) {
			if (cell.getAttributeDescriptor().getStatesSize() > 0 && cell.getValue() == null
					&& compiled.add(cell.getAttributeDescriptor())) {
				// throws UnknownStateException if a value the network uses is not a state
				PRMToBNCompiler.newInstance().compile(null, prm, Collections.singletonList(cell));
			}
		}
		assertTrue("no empty cell to compile", !compiled.isEmpty());
	}

	private static boolean isState(IAttributeDescriptor attribute, String value) {
		for (int i = 0; i < attribute.getStatesSize(); i++) {
			if (attribute.getStateAt(i).equals(value)) {
				return true;
			}
		}
		return false;
	}

	private static List<IAttributeValue> cells(IPRM prm) {
		List<IAttributeValue> ret = new ArrayList<IAttributeValue>();
		for (IPRMClass prmClass : prm.getIPRMClasses()) {
			for (IPRMObject object : prmClass.getPRMObjects()) {
				ret.addAll(object.getAttributeValueMap().values());
			}
		}
		return ret;
	}

	private static IPRM load(String example) throws Exception {
		return (IPRM) new DefaultSQLPRMIO().load(new File(example));
	}
}
