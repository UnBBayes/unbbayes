package unbbayes.gui.mebn.ontology.protege.resources;

import java.util.ListResourceBundle;

/** The Portuguese texts that this plug-in has; any other comes from {@link Resources}. */
public class Resources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"FileNotWritten", "O modelo não foi salvo: {0} não pôde ser gravado. O sistema informa: {1}. Resolva isso e salve de novo, ou salve em outro lugar. Os arquivos antigos continuam como estavam."},
			{"FileNotWrittenNoReason", "O modelo não foi salvo: {0} não pôde ser gravado. Libere espaço ou verifique o disco e salve de novo, ou salve em outro lugar. Os arquivos antigos continuam como estavam."},
			{"DeletedNodeInFormula", "O modelo não foi salvo, porque uma fórmula cita algo que foi excluído. MFrag: {0}. Nó de contexto: {1}. Excluído: {2}. Mude a fórmula ou exclua o nó de contexto, e salve de novo. Os arquivos salvos antes continuam como estavam."},
		};
	}
}
