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
 * window that the classic editor still opens (#4794).
 */
public class ReadingNotes implements ModelNotes {

	@Override
	public List<ModelNote> notes(EditorContext context) {
		List<ModelNote> notes = new ArrayList<ModelNote>();
		MultiEntityBayesianNetwork model = context.getModel();
		ReadingWarnings.Reading reading = ReadingWarnings.take(model);
		if (reading == null) {
			return notes;
		}
		for (LoadWarning warning : reading.warnings) {
			Object[] names = warning instanceof ReadingWarnings.Found ? ((ReadingWarnings.Found) warning).names() : null;
			boolean order = names != null && ReadingWarnings.ORDER_INCOMPLETE.equals(warning.getCode());
			ModelNote note = new ModelNote(ReadingWarnings.text("noteHeading"),
					names == null ? warning.getMessage() : ReadingWarnings.text("note." + warning.getCode(), names));
			if (order) {
				note = note.with(ReadingWarnings.text("noteOrder"), context::showEntities);
			} else {
				note = note.with(ReadingWarnings.text("noteDetails"), () -> ReadingWarnings.showDialog(reading.file, reading.warnings));
			}
			Node node = names == null ? null : ((ReadingWarnings.Found) warning).node();
			if (isIn(model, node)) {
				note = note.about(node);
			}
			notes.add(note);
		}
		return notes;
	}

	/** @return whether the node is still in the model, so that a note can link to it */
	private static boolean isIn(MultiEntityBayesianNetwork model, Node node) {
		return node instanceof ResidentNode && model.getDomainMFragList().contains(((ResidentNode) node).getMFrag())
				&& ((ResidentNode) node).getMFrag().getResidentNodeList().contains(node);
	}
}
