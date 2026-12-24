package unbbayes.gui.mebn.editor;

import java.util.List;

import unbbayes.prs.Node;

/** What the inspector shows while several nodes are selected: their colour (#2878). */
class SeveralPanel extends PartPanel {

	private static final long serialVersionUID = 1L;

	private final Appearance appearance;

	SeveralPanel(List<Node> nodes, Words words, Appearance.Commands commands) {
		super(nodes, words);
		setName("severalPanel");
		add(0, note("severalHint", words.get("severalHint")));
		appearance = new Appearance(nodes, words, commands);
		add(18, appearance);
	}

	Appearance getAppearance() {
		return appearance;
	}

	@Override
	void refresh() {
		appearance.refresh();
	}
}
