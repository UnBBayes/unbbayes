package unbbayes.learning.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * File &gt; Open of a plain {@code .net} with the Learning plug-in installed must not ask which reader to use
 * (issue #1852, a regression of #565), while a {@code .net} with count tables can still be opened with the
 * "NET (Dirichlet dist.)" reader.
 * <p>
 * The tests read the PNIO reader the plug-in ZIP registers from its {@code plugin.xml}, and put it next to the
 * core's {@link NetIO} in a {@link FileExtensionIODelegator}, as the core's plug-in-aware delegator does when
 * both plug-ins are installed. The delegator throws
 * {@link FileExtensionIODelegator.MoreThanOneCompatibleIOException}, which the GUI shows as the
 * "I/O extension conflict" question, when more than one reader claims a file.
 */
public class CountTableNetIOTest {

	/** The descriptor the Learning ZIP ships as plug-in {@code unbbayes.io.CountCompatibleNetIO}. */
	private static final File DESCRIPTOR = new File("plugins/unbbayes.io.CountCompatibleNetIO/plugin.xml");

	/** A plain network from the core's examples, as a user opens it (no count tables). */
	private static final File ASIA = new File("../../examples/bn/net/asia.net");

	/** A network with count tables, as the Learning plug-in's examples ship it. */
	private static final File WITH_COUNTS = new File("examples/Chest_Clinic_Learned_Dirichlet.net");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/**
	 * The fix for #1852: with the core's NET reader and the reader of the plug-in's descriptor installed,
	 * only the core's reader claims asia.net, so opening it asks nothing. Before the fix the descriptor
	 * registered {@code CountCompatibleNetIOPluginWrapper}, which also claimed it.
	 */
	@Test
	public void plainNetHasOneReaderWithThePluginInstalled() throws Exception {
		assertTrue("core example missing: " + ASIA.getAbsolutePath(), ASIA.isFile());
		NetIO core = new NetIO();
		FileExtensionIODelegator delegator = delegatorWith(core, registeredReader());

		List<BaseIO> readers = delegator.getCompatibleIOs(ASIA, true);
		assertEquals("readers offered for " + ASIA + ": " + names(readers), 1, readers.size());
		assertSame(core, readers.get(0));
		// and the delegator loads it without the conflict that the GUI turns into a question
		assertNotNull(delegator.load(ASIA));
	}

	/**
	 * A {@code .net} with count tables is still offered to the "NET (Dirichlet dist.)" reader, which loads
	 * the counts (so second-order and incremental learning keep working).
	 */
	@Test
	public void netWithCountsStillOffersTheDirichletReader() throws Exception {
		BaseIO dirichlet = registeredReader();
		FileExtensionIODelegator delegator = delegatorWith(new NetIO(), dirichlet);

		List<BaseIO> readers = delegator.getCompatibleIOs(WITH_COUNTS, true);
		assertEquals(names(readers).toString(), 2, readers.size());
		assertTrue(readers.contains(dirichlet));

		ProbabilisticNetwork net = (ProbabilisticNetwork) dirichlet.load(WITH_COUNTS);
		assertNotNull("count table of Asia",
				net.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "Asia"));
	}

	/** Saving still offers the reader for any {@code .net}, so a network's count tables can be saved. */
	@Test
	public void saveStillOffersTheDirichletReader() throws Exception {
		BaseIO dirichlet = registeredReader();
		assertTrue(dirichlet.supports(new File(folder.getRoot(), "new.net"), false));
		assertTrue(dirichlet.supports(ASIA, false));
		assertFalse("not other formats", dirichlet.supports(new File(folder.getRoot(), "new.xml"), false));
	}

	/**
	 * The marker the reader looks for is the one the core's {@link CountCompatibleNetIO} writes: a network
	 * saved with count tables is recognised, the same network saved by {@link NetIO} is not.
	 */
	@Test
	public void recognisesFilesTheCoreWritesWithCounts() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		ProbabilisticNode a = new ProbabilisticNode();
		a.setName("A");
		a.appendState("yes");
		a.appendState("no");
		PotentialTable table = a.getProbabilityFunction();
		table.addVariable(a);
		table.setValue(0, 0.3f);
		table.setValue(1, 0.7f);
		net.addNode(a);
		File plain = folder.newFile("plain.net");
		new NetIO().save(plain, net);
		assertFalse(CountTableNetIO.hasCountTables(plain));

		PotentialTable counts = (PotentialTable) table.clone();
		counts.setValue(0, 3f);
		counts.setValue(1, 7f);
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "A", counts);
		File withCounts = folder.newFile("counts.net");
		new CountCompatibleNetIO().save(withCounts, net);
		assertTrue(new String(Files.readAllBytes(withCounts.toPath()), StandardCharsets.ISO_8859_1),
				CountTableNetIO.hasCountTables(withCounts));
		assertTrue(new CountTableNetIO().supports(withCounts, true));
		assertFalse(new CountTableNetIO().supports(plain, true));
	}

	/** Only an assignment of the property counts: a label or comment that mentions it does not. */
	@Test
	public void ignoresTheNameInLabelsAndComments() throws Exception {
		File file = folder.newFile("label.net");
		Files.write(file.toPath(), ("net\n{\n     name = \"n\";\n}\n% UnBBayes_Count_Tables = \"A\";\n"
				+ "node A\n{\n     label = \"UnBBayes_Count_Tables = A\";\n     states = (\"y\" \"n\");\n}\n")
				.getBytes(StandardCharsets.ISO_8859_1));
		assertFalse(CountTableNetIO.hasCountTables(file));
		assertFalse(CountTableNetIO.hasCountTables(new File(folder.getRoot(), "missing.net")));
		assertFalse(CountTableNetIO.hasCountTables(null));
	}

	/**
	 * Instantiates the PNIO reader that the plug-in's descriptor registers, with the name it gives it, as
	 * the core's {@code PluginAwareFileExtensionIODelegator} does.
	 */
	private static BaseIO registeredReader() throws Exception {
		assertTrue("descriptor missing: " + DESCRIPTOR.getAbsolutePath(), DESCRIPTOR.isFile());
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setValidating(false);
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		DocumentBuilder builder = factory.newDocumentBuilder();
		NodeList extensions = builder.parse(DESCRIPTOR).getElementsByTagName("extension");
		for (int i = 0; i < extensions.getLength(); i++) {
			Element extension = (Element) extensions.item(i);
			if (!"PNIO".equals(extension.getAttribute("point-id"))) {
				continue;
			}
			String className = null, name = null;
			NodeList parameters = extension.getElementsByTagName("parameter");
			for (int j = 0; j < parameters.getLength(); j++) {
				Element parameter = (Element) parameters.item(j);
				if ("class".equals(parameter.getAttribute("id"))) {
					className = parameter.getAttribute("value");
				} else if ("name".equals(parameter.getAttribute("id"))) {
					name = parameter.getAttribute("value");
				}
			}
			BaseIO io = (BaseIO) Class.forName(className).getDeclaredConstructor().newInstance();
			io.setName(name);
			return io;
		}
		throw new AssertionError("no PNIO extension in " + DESCRIPTOR);
	}

	private static FileExtensionIODelegator delegatorWith(BaseIO... ios) {
		FileExtensionIODelegator delegator = FileExtensionIODelegator.newInstance();
		List<BaseIO> list = new ArrayList<BaseIO>();
		for (BaseIO io : ios) {
			list.add(io);
		}
		delegator.setDelegators(list);
		return delegator;
	}

	private static List<String> names(List<BaseIO> ios) {
		List<String> names = new ArrayList<String>();
		for (BaseIO io : ios) {
			names.add(io.getName());
		}
		return names;
	}
}
