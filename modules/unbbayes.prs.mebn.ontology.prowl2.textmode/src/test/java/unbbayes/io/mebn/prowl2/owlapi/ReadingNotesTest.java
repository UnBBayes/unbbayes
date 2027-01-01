package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.ModelNote;
import unbbayes.io.LoadWarning;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;

/** The warnings of this reader are said once: on the model's page of the MEBN editor, or in the dialog (#4794). */
public class ReadingNotesTest {

	private final MultiEntityBayesianNetwork model = new MultiEntityBayesianNetwork("model");
	private final ReadingWarnings warnings = new ReadingWarnings();
	private final List<String> called = new ArrayList<String>();

	private EditorContext editor() {
		return (EditorContext) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {EditorContext.class}, (proxy, method, args) -> {
			if (method.getName().equals("getModel")) {
				return model;
			}
			called.add(method.getName());
			return null;
		});
	}

	private List<LoadWarning> read() {
		ReadingWarnings.show(model, new File("model.ubf"), warnings.getAll());
		return ReadingWarnings.forTheDialog(model, warnings.getAll());
	}

	@Test
	public void neverBoth() {
		warnings.add(ReadingWarnings.UBF_INCOMPLETE, "model.ubf", "model.owl");
		read();
		List<ModelNote> notes = new ReadingNotes().notes(editor());
		assertEquals("the warning and the link to all of them", 2, notes.size());
		assertTrue(notes.get(0).isWarning());
		assertTrue("saving over the file would lose it", notes.get(0).isMissing());
		assertNull(notes.get(0).getButton());
		assertEquals("Details", notes.get(1).getButton());
		assertEquals("", notes.get(1).getSentence());
		assertTrue(notes.get(0).getSentence(), notes.get(0).getSentence().contains("model.owl"));
		assertTrue(ReadingWarnings.forTheDialog(model, warnings.getAll()).isEmpty());
	}

	/** The classic editor doesn't ask for notes. */
	@Test
	public void neverNeither() {
		warnings.add(ReadingWarnings.UBF_INCOMPLETE, "model.ubf", "model.owl");
		assertEquals(1, read().size());
		assertTrue("another model has no notes", new ReadingNotes().notes(editorOfAnother()).isEmpty());
		assertEquals(1, ReadingWarnings.forTheDialog(model, warnings.getAll()).size());
	}

	private EditorContext editorOfAnother() {
		return (EditorContext) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {EditorContext.class},
				(proxy, method, args) -> new MultiEntityBayesianNetwork("another"));
	}

	/** Nothing is missing in the file for an individual with several names: it comes last, under its own heading (#4267). */
	@Test
	public void severalNamesComeLastAsSomethingToLookAt() {
		warnings.add(ReadingWarnings.SEVERAL_NAMES, "Nord = North");
		warnings.add(ReadingWarnings.UBF_INCOMPLETE, "model.ubf", "model.owl");
		read();
		List<ModelNote> notes = new ReadingNotes().notes(editor());
		assertEquals(3, notes.size());
		assertEquals("Missing in the file", notes.get(0).getHeading());
		assertEquals("To look at", notes.get(1).getHeading());
		assertTrue(notes.get(0).isMissing());
		assertFalse("nothing is lost, so saving asks nothing for it", notes.get(1).isMissing());
		assertEquals("The ontology says Nord = North, but each name was read as an entity of its own. An observation may count for only one of them.",
				notes.get(1).getSentence());
		assertEquals("To look at", notes.get(2).getHeading());
	}

	@Test
	public void theOrderOfEntitiesAndALostStateHaveTheirOwnLinks() throws Exception {
		MFrag mfrag = new MFrag("Speed_MFrag", model);
		model.addDomainMFrag(mfrag);
		ResidentNode node = new ResidentNode("Speed", mfrag);
		mfrag.addResidentNode(node);
		ObjectEntity type = model.getObjectEntityContainer().createObjectEntity("TimeStep");
		type.setOrdereable(true);
		for (String name : new String[] {"T3", "T4"}) {
			model.getObjectEntityContainer().addEntityInstance(type.addInstance(name));
		}
		warnings.add(ReadingWarnings.ORDER_INCOMPLETE, "TimeStep", "T3, T4");
		warnings.addLostState(node, "urn:test#Fast");
		warnings.add(ReadingWarnings.INCOMPLETE_CONDITION, "CX1", "Speed_MFrag", "x");
		read();
		List<ModelNote> notes = new ReadingNotes().notes(editor());
		assertEquals("MEBN tells about an incomplete condition", 3, notes.size());
		assertEquals("T3, T4 have no place in the order.", notes.get(0).getSentence());
		notes.get(0).getAction().run();
		assertEquals("[showEntities]", called.toString());
		assertEquals("The state Fast of Speed couldn't be read, so its table may not fit.", notes.get(1).getSentence());
		assertSame(node, notes.get(1).getNode());
		model.removeDomainMFrag(mfrag);
		assertNull("no link to a node that is gone", new ReadingNotes().notes(editor()).get(1).getNode());
		ObjectEntityInstance first = type.getInstanceByName("T3");
		type.removeInstance(type.getInstanceByName("T4"));
		assertEquals("an only entity has nothing to be before or after", 2, new ReadingNotes().notes(editor()).size());
		ObjectEntityInstance added = type.addInstance("T5");
		assertEquals("T3 has no place in the order.", new ReadingNotes().notes(editor()).get(0).getSentence());
		assertEquals("Put it in order", new ReadingNotes().notes(editor()).get(0).getButton());
		ObjectEntityInstanceOrdereable.upEntityInstance((ObjectEntityInstanceOrdereable) added);
		assertTrue(first.getName(), ((ObjectEntityInstanceOrdereable) first).getPrev() != null);
		assertEquals("the lost state and Details", 2, new ReadingNotes().notes(editor()).size());
	}
}
