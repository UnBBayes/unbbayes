package unbbayes.gui.option.extension.edge;

import static org.junit.Assert.assertEquals;

import java.awt.BasicStroke;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNode;

/** What the panel keeps of the arcs while it shows their strengths is found again after a node is renamed (#37). */
public class ArcBackupAfterRenameTest {

	@Test
	public void aRenamedNodeKeepsWhatItsArcsLookedLike() {
		ProbabilisticNode from = new ProbabilisticNode();
		from.setName("A");
		ProbabilisticNode to = new ProbabilisticNode();
		to.setName("B");
		Edge edge = new Edge(from, to);
		MutualInfoEdgeStrengthOptionPanel.GuiEdgeListener listener = new MutualInfoEdgeStrengthOptionPanel().getDefaultGUIEdgeListener();
		listener.getDirectionBackup().put(edge, Boolean.TRUE);
		BasicStroke stroke = new BasicStroke(2f);
		listener.getStrokeBackup().put(edge, stroke);

		from.setName("Renamed");

		assertEquals(Boolean.TRUE, listener.getDirectionBackup().get(edge));
		assertEquals(stroke, listener.getStrokeBackup().get(edge));
	}
}
