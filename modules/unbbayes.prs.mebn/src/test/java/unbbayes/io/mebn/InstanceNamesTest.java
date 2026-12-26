package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;

/**
 * An entity's instance keeps the name that the user typed when the model is saved and opened (#3264). XML allows no digit at the
 * start of a name: 9 came back as _9, and 9 and _9 came back as one instance.
 */
public class InstanceNamesTest {

	/** Each row is one model. Its names were one instance after opening, or had another name, except for the ordinary ones. */
	private static final String[][] NAMES = {{"9", "1abc", "ST5"}, {"9", "_9", "_9_2"}, {"_1abc", "1abc"}, {"9", "09", "9.0", "-9"},
			{"T0", "10", "9"}, {"a b", "a_b", "a(b", "a|b", "a\"b", "a\\b", "a!b", "a#b"}, {"S\u00e3o Paulo", "\u0141\u00f3d\u017a", "!7"}};

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private static MultiEntityBayesianNetwork model(boolean ordered, String... names) throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Places");
		ObjectEntity place = mebn.getObjectEntityContainer().createObjectEntity("Place");
		place.setOrdereable(ordered);
		ObjectEntityInstanceOrdereable last = null;
		for (String name : names) {
			ObjectEntityInstance instance = place.addInstance(name);
			instance.setDescription("typed as " + name);
			mebn.getObjectEntityContainer().addEntityInstance(instance);
			if (ordered) {
				ObjectEntityInstanceOrdereable next = (ObjectEntityInstanceOrdereable) instance;
				next.setPrev(last);
				if (last != null) {
					last.setProc(next);
				}
				last = next;
			}
		}
		return mebn;
	}

	private static ObjectEntity place(MultiEntityBayesianNetwork mebn) {
		return mebn.getObjectEntityContainer().getObjectEntityByName("Place");
	}

	private static List<String> names(MultiEntityBayesianNetwork mebn) {
		List<String> names = new ArrayList<String>();
		for (ObjectEntityInstance instance : place(mebn).getInstanceList()) {
			names.add(instance.getName());
		}
		names.sort(null);
		return names;
	}

	private static List<String> sorted(String... names) {
		String[] sorted = names.clone();
		Arrays.sort(sorted);
		return Arrays.asList(sorted);
	}

	private File file(String extension) throws Exception {
		return new File(folder.newFolder(), "places" + extension);
	}

	@Test
	public void everyInstanceKeepsItsNameAndDescription() throws Exception {
		for (String[] names : NAMES) {
			for (MebnIO io : new MebnIO[] {new PrOwlIO(), UbfIO.getInstance()}) {
				File file = file(io instanceof UbfIO ? ".ubf" : ".owl");
				io.saveMebn(file, model(false, names));
				MultiEntityBayesianNetwork opened = io.loadMebn(file);
				assertEquals(file.getName(), sorted(names), names(opened));
				for (ObjectEntityInstance instance : place(opened).getInstanceList()) {
					assertEquals("typed as " + instance.getName(), instance.getDescription());
				}
				// and once more: the second file has the same names
				io.saveMebn(file, opened);
				assertEquals(file.getName() + " again", sorted(names), names(io.loadMebn(file)));
			}
		}
	}

	/** The .ubf file has the order, by name. */
	@Test
	public void orderedInstancesKeepTheirOrder() throws Exception {
		for (String[] names : NAMES) {
			File file = file(".ubf");
			UbfIO.getInstance().saveMebn(file, model(true, names));
			MultiEntityBayesianNetwork opened = UbfIO.getInstance().loadMebn(file);
			List<ObjectEntityInstanceOrdereable> steps = new ArrayList<ObjectEntityInstanceOrdereable>();
			for (ObjectEntityInstance instance : place(opened).getInstanceList()) {
				steps.add((ObjectEntityInstanceOrdereable) instance);
			}
			List<String> order = new ArrayList<String>();
			for (ObjectEntityInstanceOrdereable step : ObjectEntityInstanceOrdereable.ordererList(steps)) {
				order.add(step.getName());
			}
			assertEquals(Arrays.asList(names), order);
		}
	}

	/** Saves a model and changes the .owl file to what another program or version would have written. */
	private MultiEntityBayesianNetwork openChanged(String name, String... change) throws Exception {
		File file = file(".owl");
		new PrOwlIO().saveMebn(file, model(false, name));
		String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		for (int i = 0; i < change.length; i += 2) {
			assertTrue(change[i] + " in " + text, text.contains(change[i]));
			text = text.replace(change[i], change[i + 1]);
		}
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return new PrOwlIO().loadMebn(file);
	}

	/** Versions before 1.26.0 wrote rdf:ID="9", which XML doesn't allow. */
	@Test
	public void aFileOfAnOlderVersionGivesTheTypedNameBack() throws Exception {
		MultiEntityBayesianNetwork opened = openChanged("9", "\"_9\"", "\"9\"");
		assertEquals(sorted("9"), names(opened));
		assertEquals("nothing to say", Collections.emptyList(), opened.getOpeningNotices());
	}

	/** They wrote 9 and _9 so that both are read as one individual, with the names of both. */
	@Test
	public void twoInstancesThatAnOlderVersionMadeOneAreTwoAgain() throws Exception {
		MultiEntityBayesianNetwork opened = openChanged("9", ">!9</hasUID>", ">!9</hasUID><hasUID rdf:datatype=\"http://www.w3.org/2001/XMLSchema#string\">!_9</hasUID>");
		assertEquals(sorted("9", "_9"), names(opened));
		assertEquals("the user is told", 1, opened.getOpeningNotices().size());
		assertTrue(opened.getOpeningNotices().get(0), opened.getOpeningNotices().get(0).contains("9, _9"));
	}

	/** Another program can rename the individual and leave hasUID as it was. */
	@Test
	public void aNameLeftInTheFileFromBeforeDoesNotCount() throws Exception {
		assertEquals(sorted("Rome"), names(openChanged("Paris", "\"Paris\"", "\"Rome\"")));
		assertEquals(sorted("Paris_2"), names(openChanged("Paris", "\"Paris\"", "\"Paris_2\"")));
	}
}
