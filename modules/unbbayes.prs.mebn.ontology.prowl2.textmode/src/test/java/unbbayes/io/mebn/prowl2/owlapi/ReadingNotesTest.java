package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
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
		assertEquals(1, notes.size());
		assertEquals("Details", notes.get(0).getButton());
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

	@Test
	public void theOrderOfEntitiesAndALostStateHaveTheirOwnLinks() throws Exception {
		MFrag mfrag = new MFrag("Speed_MFrag", model);
		model.addDomainMFrag(mfrag);
		ResidentNode node = new ResidentNode("Speed", mfrag);
		mfrag.addResidentNode(node);
		warnings.add(ReadingWarnings.ORDER_INCOMPLETE, "TimeStep", "T3, T4");
		warnings.addLostState(node, "urn:test#Fast");
		warnings.add(ReadingWarnings.INCOMPLETE_CONDITION, "CX1", "Speed_MFrag", "x");
		read();
		List<ModelNote> notes = new ReadingNotes().notes(editor());
		assertEquals("MEBN tells about an incomplete condition", 2, notes.size());
		assertEquals("T3, T4 have no place in the order.", notes.get(0).getSentence());
		notes.get(0).getAction().run();
		assertEquals("[showEntities]", called.toString());
		assertEquals("The state Fast of Speed couldn't be read, so its table may not fit.", notes.get(1).getSentence());
		assertSame(node, notes.get(1).getNode());
		model.removeDomainMFrag(mfrag);
		assertEquals("no link to a node that is gone", null, new ReadingNotes().notes(editor()).get(1).getNode());
	}
}
