/**
 * 
 */
package unbbayes.io.mebn.prowl2.owlapi;

import java.util.ArrayList;
import java.util.List;

import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.ModelNote;
import unbbayes.gui.mebn.plugin.ModelNotes;
import unbbayes.io.LoadWarning;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The reader's warnings on the model's page of the MEBN editor, under <i>Missing in the file</i>, in the place of the
 * window that the classic editor still opens (#4794). A warning about something that is all in the file goes after those, under
 * <i>To look at</i> (#4267).
 */
public class ReadingNotes implements ModelNotes {

	@Override
	public List<ModelNote> notes(EditorContext context) {
		List<ModelNote> notes = new ArrayList<ModelNote>();
		MultiEntityBayesianNetwork model = context.getModel();
		ReadingWarnings.Reading reading = ReadingWarnings.reading(model);
		if (reading == null) {
			return notes;
		}
		List<ModelNote> toLookAt = new ArrayList<ModelNote>(); // nothing is missing in the file for these
		for (LoadWarning warning : reading.warnings) {
			Object[] names = warning instanceof ReadingWarnings.Found ? ((ReadingWarnings.Found) warning).names() : null;
			boolean order = names != null && ReadingWarnings.ORDER_INCOMPLETE.equals(warning.getCode());
			String key = "note." + warning.getCode();
			boolean one = false;
			if (order) {
				List<String> left = ((ReadingWarnings.Found) warning).stillUnplaced(model);
				if (left != null && left.isEmpty()) {
					continue; // all of them have a place now
				}
				if (left != null) {
					names = new Object[] {names[0], ReadingWarnings.list(left)};
					one = left.size() == 1;
				}
			} else if (names != null && ReadingWarnings.DECISION_NODES.equals(warning.getCode())) {
				one = !String.valueOf(names[0]).contains(", ");
			}
			boolean look = ReadingWarnings.SEVERAL_NAMES.equals(warning.getCode())
					|| ReadingWarnings.FACTS_NOT_USED.equals(warning.getCode());
			ModelNote note = new ModelNote(ReadingWarnings.text(look ? "noteHeading.look" : "noteHeading"),
					names == null ? warning.getMessage() : ReadingWarnings.text(one ? key + ".one" : key, names));
			note = look ? note.asWarning() : note.asMissing();
			if (order) {
				note = note.with(ReadingWarnings.text(one ? "noteOrder.one" : "noteOrder"), context::showEntities);
			}
			Node node = names == null ? null : ((ReadingWarnings.Found) warning).node();
			if (isIn(model, node)) {
				note = note.about(node);
			}
			(look ? toLookAt : notes).add(note);
		}
		notes.addAll(toLookAt);
		if (!notes.isEmpty()) {
			notes.add(ModelNote.link(notes.get(notes.size() - 1).getHeading(), ReadingWarnings.text("noteDetails"),
					() -> ReadingWarnings.showDialog(reading.file, reading.warnings)));
		}
		ReadingWarnings.saidOnThePage(reading); // only now: notes that fail to build leave the window to say them
		return notes;
	}

	/** @return whether the node is still in the model, so that a note can link to it */
	private static boolean isIn(MultiEntityBayesianNetwork model, Node node) {
		return node instanceof ResidentNode && model.getDomainMFragList().contains(((ResidentNode) node).getMFrag())
				&& ((ResidentNode) node).getMFrag().getResidentNodeList().contains(node);
	}
}
