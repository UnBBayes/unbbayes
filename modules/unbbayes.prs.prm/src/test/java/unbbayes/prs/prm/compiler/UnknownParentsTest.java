package unbbayes.prs.prm.compiler;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.io.prm.DefaultSQLPRMIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.prm.IAttributeValue;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMClass;
import unbbayes.prs.prm.IPRMObject;

/**
 * A parent that the data doesn't have is equally likely in every value (#535). The expected numbers are worked out here
 * from the table in the example's text, by going through every blood type of every person: each of the four unknown
 * parents (of Augustine and of Mary) is one more person with equal shares.
 */
public class UnknownParentsTest {

	private static final File EXAMPLE = new File("examples/BloodType_AUX.sql");
	private static final String[] TYPES = { "A", "B", "AB", "O" };

	/** P(child | father, mother), as the dependency's comment lists it: the father changes fastest */
	private static double[] table() throws Exception {
		String sql = new String(Files.readAllBytes(EXAMPLE.toPath()), StandardCharsets.UTF_8);
		Matcher m = Pattern.compile("COLUMN Person\\.BloodType IS [^{]*\\{([^}]*)\\}").matcher(sql);
		assertEquals(true, m.find());
		String[] numbers = m.group(1).trim().split("\\s+");
		double[] table = new double[numbers.length];
		for (int i = 0; i < table.length; i++) {
			table[i] = Double.parseDouble(numbers[i]);
		}
		assertEquals(64, table.length);
		return table;
	}

	private static double child(double[] table, int child, int father, int mother) {
		return table[child + 4 * (father + 4 * mother)];
	}

	/**
	 * @param seen George Washington, Augustine and Mary's type, or -1 where not known
	 * @return the marginals of the same three
	 */
	private static double[][] byEnumeration(int... seen) throws Exception {
		double[] table = table();
		double[][] marginal = new double[3][4];
		double total = 0;
		// Augustine's parents, Mary's parents, then Augustine, Mary and George Washington
		for (int world = 0; world < 1 << 14; world++) {
			int[] type = new int[7];
			for (int i = 0; i < 7; i++) {
				type[i] = world >> (2 * i) & 3;
			}
			int augustine = type[4], mary = type[5], george = type[6];
			int[] three = { george, augustine, mary };
			if (seen[0] >= 0 && seen[0] != george || seen[1] >= 0 && seen[1] != augustine
					|| seen[2] >= 0 && seen[2] != mary) {
				continue;
			}
			double p = 1.0 / 256 * child(table, augustine, type[0], type[1]) * child(table, mary, type[2], type[3])
					* child(table, george, augustine, mary);
			total += p;
			for (int i = 0; i < 3; i++) {
				marginal[i][three[i]] += p;
			}
		}
		for (double[] m : marginal) {
			for (int s = 0; s < 4; s++) {
				m[s] /= total;
			}
		}
		return marginal;
	}

	@Test
	public void noFindings() throws Exception {
		check(-1, -1, -1);
	}

	@Test
	public void aFindingOnAPersonWithUnknownParents() throws Exception {
		check(-1, 1, -1); // Augustine is a B: impossible before
	}

	@Test
	public void findingsOnTheChildAndAParent() throws Exception {
		check(2, -1, 1); // George Washington AB, Mary B
	}

	private void check(int george, int augustine, int mary) throws Exception {
		IPRM prm = (IPRM) new DefaultSQLPRMIO().load(EXAMPLE);
		IPRMClass person = prm.findPRMClassByName("Person");
		String[] names = { "George Washington", "Augustine", "Mary" };
		int[] seen = { george, augustine, mary };
		for (int i = 0; i < names.length; i++) {
			if (seen[i] >= 0) {
				value(person, names[i]).setValue(TYPES[seen[i]]);
			}
		}
		PRMToBNCompiler compiler = PRMToBNCompiler.newInstance();
		ProbabilisticNetwork net = (ProbabilisticNetwork) compiler.compile(null, prm,
				Collections.singletonList(value(person, names[0])));
		double[][] expected = byEnumeration(seen);
		for (int i = 0; i < names.length; i++) {
			TreeVariable node = (TreeVariable) net.getNode("Person_" + names[i] + "_BloodType");
			assertNotNull(names[i], node);
			List<String> states = new ArrayList<String>();
			double[] found = new double[4];
			for (int s = 0; s < 4; s++) {
				states.add(node.getStateAt(s));
				found[s] = node.getMarginalAt(s);
			}
			assertEquals(java.util.Arrays.asList(TYPES), states);
			assertArrayEquals(names[i], expected[i], found, 1e-4);
		}
		// Augustine's and Mary's parents are unknown; George Washington's are in the data
		assertEquals(2, compiler.getObjectsWithUnknownParents());
	}

	private static IAttributeValue value(IPRMClass person, String id) {
		for (IPRMObject object : person.getPRMObjects()) {
			IAttributeValue name = object.getAttributeValueMap().get(person.findAttributeDescriptorByName("id"));
			if (name != null && id.equals(name.getValue())) {
				IAttributeValue found = object.getAttributeValueMap().get(person.findAttributeDescriptorByName("BloodType"));
				assertNotNull(found);
				return found;
			}
		}
		throw new AssertionError(id);
	}

	@Test
	public void oneUnknownParent() throws Exception {
		File example = changed("'George Washington', NULL, 'Mary'", "'George Washington', NULL, NULL");
		IPRM prm = (IPRM) new DefaultSQLPRMIO().load(example);
		IPRMClass person = prm.findPRMClassByName("Person");
		value(person, "George Washington").setValue("B");
		PRMToBNCompiler compiler = PRMToBNCompiler.newInstance();
		ProbabilisticNetwork net = (ProbabilisticNetwork) compiler.compile(null, prm,
				Collections.singletonList(value(person, "George Washington")));

		// Augustine's two parents and George Washington's mother are each one more person with equal shares
		double[] table = table();
		double[] augustine = new double[4];
		double total = 0;
		for (int world = 0; world < 1 << 8; world++) {
			int father = world & 3, mother = world >> 2 & 3, type = world >> 4 & 3, herType = world >> 6 & 3;
			double p = child(table, type, father, mother) * child(table, 1, type, herType) / 64;
			augustine[type] += p;
			total += p;
		}
		TreeVariable node = (TreeVariable) net.getNode("Person_Augustine_BloodType");
		for (int s = 0; s < 4; s++) {
			assertEquals(TYPES[s], augustine[s] / total, node.getMarginalAt(s), 1e-4);
		}
		assertEquals(2, compiler.getObjectsWithUnknownParents()); // Augustine and George Washington
	}

	@Test
	public void aTableWithoutDependenciesStaysAsWritten() throws Exception {
		String sql = new String(Files.readAllBytes(EXAMPLE.toPath()), StandardCharsets.UTF_8);
		Matcher m = Pattern.compile("COLUMN Person\\.BloodType IS '[^']*'").matcher(sql);
		assertEquals(true, m.find());
		IPRM prm = (IPRM) new DefaultSQLPRMIO().load(changed(m.group(), "COLUMN Person.BloodType IS ';  { 0.1 0.2 0.3 0.4 }'"));
		IPRMClass person = prm.findPRMClassByName("Person");
		PRMToBNCompiler compiler = PRMToBNCompiler.newInstance();
		ProbabilisticNetwork net = (ProbabilisticNetwork) compiler.compile(null, prm,
				Collections.singletonList(value(person, "Augustine")));
		TreeVariable node = (TreeVariable) net.getNode("Person_Augustine_BloodType");
		for (int s = 0; s < 4; s++) {
			assertEquals(TYPES[s], 0.1 * (s + 1), node.getMarginalAt(s), 1e-4);
		}
		assertEquals(0, compiler.getObjectsWithUnknownParents());
	}

	@Test
	public void anEmptyColumnIsLeftOutOfTheAverage() throws Exception {
		String sql = new String(Files.readAllBytes(EXAMPLE.toPath()), StandardCharsets.UTF_8);
		Matcher m = Pattern.compile("COLUMN Person\\.BloodType IS [^{]*\\{([^}]*)\\}").matcher(sql);
		assertEquals(true, m.find());
		double[] table = table();
		StringBuilder numbers = new StringBuilder();
		for (int i = 0; i < table.length; i++) {
			numbers.append(' ').append(i < 60 ? table[i] : 0); // the last column, not filled in
		}
		IPRM prm = (IPRM) new DefaultSQLPRMIO().load(changed(m.group(1), numbers.append(' ').toString()));
		IPRMClass person = prm.findPRMClassByName("Person");
		PRMToBNCompiler compiler = PRMToBNCompiler.newInstance();
		ProbabilisticNetwork net = (ProbabilisticNetwork) compiler.compile(null, prm,
				Collections.singletonList(value(person, "Augustine")));
		TreeVariable node = (TreeVariable) net.getNode("Person_Augustine_BloodType");
		for (int s = 0; s < 4; s++) {
			double average = 0;
			for (int column = 0; column < 15; column++) {
				average += table[s + 4 * column] / 15;
			}
			assertEquals(TYPES[s], average, node.getMarginalAt(s), 1e-4);
		}
	}

	private static File changed(String from, String to) throws Exception {
		String sql = new String(Files.readAllBytes(EXAMPLE.toPath()), StandardCharsets.UTF_8);
		assertEquals(from, true, sql.contains(from));
		File file = File.createTempFile("BloodType", ".sql");
		file.deleteOnExit();
		Files.write(file.toPath(), sql.replace(from, to).getBytes(StandardCharsets.UTF_8));
		return file;
	}
}
