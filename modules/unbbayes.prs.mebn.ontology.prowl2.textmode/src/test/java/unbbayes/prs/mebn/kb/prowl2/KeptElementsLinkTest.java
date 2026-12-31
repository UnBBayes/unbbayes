package unbbayes.prs.mebn.kb.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.KeptElements;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;

/** A node with a link to an OWL property comes back with it after it is deleted and restored (#4820). */
public class KeptElementsLinkTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void theOwlLinkAndTheSavedFilesComeBack() throws Exception {
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance()
				.load(new File(getClass().getResource("/EntityContextExample.ubf").toURI()));
		ResidentNode node = mebn.getDomainMFragList().stream().flatMap(mfrag -> mfrag.getResidentNodeList().stream())
				.filter(one -> IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(mebn, one) != null)
				.findFirst().orElseThrow(() -> new AssertionError("no node of the example is linked to a property"));
		String name = node.getName();
		Object link = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(mebn, node);
		List<String> before = saved(mebn, "before");

		KeptElements kept = KeptElements.keep(mebn, Collections.singletonList(node));
		kept.delete();
		assertFalse(mebn.getDomainResidentNode(name) != null);
		kept.restore();

		assertEquals(link, IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(mebn, node));
		assertEquals(before, saved(mebn, "after"));
	}

	/** @return the lines of the saved .ubf and .owl files, in any order: the writers don't keep one */
	private List<String> saved(MultiEntityBayesianNetwork mebn, String name) throws Exception {
		File ubf = new File(folder.newFolder(name), "Model.ubf");
		UbfIO2Simple.getInstance().saveMebn(ubf, mebn);
		List<String> lines = new ArrayList<>();
		for (File file : ubf.getParentFile().listFiles()) {
			lines.addAll(Files.readAllLines(file.toPath(), StandardCharsets.ISO_8859_1));
		}
		return lines.stream().filter(line -> !line.startsWith("#") && !line.contains("versionIRI")).sorted()
				.collect(Collectors.toList());
	}
}
