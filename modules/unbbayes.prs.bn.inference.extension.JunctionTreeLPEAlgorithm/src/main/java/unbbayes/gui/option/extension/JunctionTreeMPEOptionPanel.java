package unbbayes.gui.option.extension;

/**
 * Legacy option panel (kept for backward compatibility) for Most Probable
 * Explanation (MPE) algorithm.
 * 
 * @author Shou Matsumoto
 * 
 * @deprecated just substitute it with {@link JunctionTreeMAPOptionPanel}.
 */
@Deprecated()
public class JunctionTreeMPEOptionPanel extends JunctionTreeMAPOptionPanel {

	private static final long serialVersionUID = 7309121020731882224L;

	public JunctionTreeMPEOptionPanel() {
		super();
		this.setName("JunctionTreeMPE");
	}

}
