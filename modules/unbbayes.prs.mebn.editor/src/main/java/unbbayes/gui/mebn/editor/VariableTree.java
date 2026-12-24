package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;

/**
 * The side bar's <i>Variables</i> tab (#2878): the MFrags as in the <i>Model</i> tab, with their variables under them and the
 * type of each beside it. The filter finds a variable by its name or its type. A button adds one to the MFrag that is drawn, and
 * its name can be typed at once.
 */
class VariableTree extends ModelTree {

	private static final long serialVersionUID = 1L;

	private final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, UIScale.scale(8), 0));
	private final JButton add;
	/** The MFrag that is drawn. Its row opens once, so that the user can close it. */
	private transient MFrag shown;

	VariableTree(Words words, Commands commands) {
		super(words, commands, "variable", words.get("tabVariables"), words.get("filterVariables"));
		add = Look.button("addVariable", words.get("addVariable"), null);
		add.addActionListener(e -> addTo(shownMFrag()));
		buttons.add(add);
		add(buttons, BorderLayout.SOUTH);
		applyTheme();
	}

	/** @return the MFrag of the selection, which is the one that is drawn; null while only the model is selected */
	private MFrag shownMFrag() {
		Object current = getCurrent();
		return current instanceof MFrag ? (MFrag) current : current instanceof Node ? mfragOf((Node) current) : null;
	}

	private MFrag mfragOf(Node node) {
		return getModel().getDomainMFragList().stream()
				.filter(mfrag -> mfrag.getNodes().stream().anyMatch(one -> one == node)).findFirst().orElse(null);
	}

	/** The name of a new variable is one nobody asked for, so its row opens for the right one, after the editor has read the model. */
	private void addTo(MFrag mfrag) {
		getCommands().addNode(Part.VARIABLE, mfrag);
		getFilter().setText(""); // it would hide the new row
		SwingUtilities.invokeLater(() -> {
			if (getCurrent() instanceof OrdinaryVariable) {
				rename(getCurrent());
			}
		});
	}

	@Override
	void addVariable(MFrag mfrag) {
		addTo(mfrag);
	}

	@Override
	List<Node> childrenOf(MFrag mfrag) {
		List<Node> found = new ArrayList<Node>(mfrag.getOrdinaryVariableList());
		found.sort((one, other) -> Entities.BY_NAME.compare(one.getName(), other.getName()));
		return found;
	}

	/** A node of another kind selects its MFrag. */
	@Override
	MFrag homeOf(Node node) {
		return node instanceof OrdinaryVariable ? null : mfragOf(node);
	}

	@Override
	boolean mayRename(Object element) {
		return element instanceof OrdinaryVariable || super.mayRename(element);
	}

	@Override
	String labelOf(Object element) {
		return element instanceof OrdinaryVariable ? ((OrdinaryVariable) element).getName() : super.labelOf(element);
	}

	@Override
	String countOf(Object element) {
		return element instanceof OrdinaryVariable ? String.valueOf(((OrdinaryVariable) element).getValueType()) : super.countOf(element);
	}

	/** A variable is found by its type too. */
	@Override
	String soughtOf(Node node) {
		return labelOf(node) + " " + countOf(node);
	}

	@Override
	void select(Object element) {
		super.select(element);
		MFrag mfrag = shownMFrag();
		if (mfrag != null && mfrag != shown) {
			openRow(mfrag);
		}
		shown = mfrag;
		showButton();
	}

	private void showButton() {
		if (!((RowTree) getTree()).isPaused()) { // else it is off, and says why
			add.setEnabled(shownMFrag() != null);
			add.setToolTipText(add.isEnabled() ? null : getWords().get("addVariableWhere"));
		}
	}

	@Override
	void setPaused(String why) {
		super.setPaused(why);
		Pause.apply(buttons, why);
		showButton();
	}

	@Override
	void applyTheme() {
		super.applyTheme();
		if (buttons != null) { // null while ModelTree's constructor calls this
			CanvasPalette palette = CanvasPalette.current();
			buttons.setBackground(palette.nodeFill());
			buttons.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(4), UIScale.scale(12), 0));
		}
	}
}
