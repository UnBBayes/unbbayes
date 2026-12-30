package unbbayes.draw;

import unbbayes.prs.Edge;

/**
 * What the arcs of a canvas do with the keyboard, and what a screen reader says of them. A caller hands one to
 * {@link UCanvas#setArcKeys(ArcKeys)}; no canvas has one by itself. Tab then goes from arc to arc and selects it.
 */
public interface ArcKeys {

	/** @return what a screen reader says of this arc, such as <i>From Cancer to Dyspnoea</i> */
	String describe(Edge arc);

	/** The selected arc changed, by a click or by the keyboard. @param arc the selected one, or null if none is */
	void selected(Edge arc);

	/** Enter was pressed on an arc. */
	void open(Edge arc);

	/** Delete was pressed on an arc. The canvas removes nothing by itself: the caller does, so that it can be undone. */
	void remove(Edge arc);
}
