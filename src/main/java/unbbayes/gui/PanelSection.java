package unbbayes.gui;

import java.awt.Component;

import javax.swing.Action;

import unbbayes.prs.Node;

/**
 * A titled section that a plug-in adds to the right panel of a network, below what the window says about the selected node,
 * or about the network when no node is selected (#3133). The new window has that panel in <i>Model</i> and in <i>Beliefs</i>.
 * A window has one section at most: see {@link NetworkWindow#setPanelSection}.
 * <p>
 * The window asks on the interface thread, when the selection changes. Nothing is asked and nothing is added while several
 * nodes are selected.
 * <p>
 * <b>Not yet public API:</b> it may change until Learning 2.0 ships.
 */
public interface PanelSection {

	/** @return the section's heading, in the language of the window */
	String getTitle();

	/**
	 * What the section shows. It is asked again when another node is selected, and after {@link NetworkWindow#setPanelSection}.
	 * It is also asked when <i>Model</i> or <i>Beliefs</i> is opened and its component is in the other one.
	 * The same component may be returned each time. It should take its colours from the look and feel or from
	 * {@code CanvasPalette}, and follow a change of theme.
	 *
	 * @param node the selected node; null for the network
	 * @return the component, or null if there is nothing to say: then the heading isn't shown either
	 */
	Component getContent(Node node);

	/**
	 * A link at the right end of the heading's line, as <i>Edit\u2026</i> stands beside <i>States</i>. Tab reaches it before
	 * the content. It is asked with {@link #getContent}, and only shown with a content.
	 *
	 * @param node the selected node; null for the network
	 * @return what the link does; its {@link Action#NAME} is the link's text. Null, the default, for no link
	 */
	default Action getHeadingAction(Node node) {
		return null;
	}
}
