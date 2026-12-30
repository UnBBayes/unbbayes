package unbbayes.gui.mebn.editor;

import java.awt.geom.Point2D;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.undo.AbstractUndoableEdit;

import unbbayes.prs.mebn.MFrag;

/** A move of frames, or an <i>Arrange</i>, of the full MTheory, which <i>Undo</i> takes back (#4745). */
final class FrameStep extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient Map<MFrag, Point2D> before, after;
	private final boolean arranged;
	private final String name;
	/** Runs after <i>Undo</i> or <i>Redo</i> has put the places back. */
	private transient Runnable then = () -> { };
	/** What else <i>Undo</i> and <i>Redo</i> put back, before the places: an <i>Arrange</i> changes the shape too. */
	private transient Runnable back = () -> { }, again = () -> { };

	FrameStep(Map<MFrag, Point2D> before, Map<MFrag, Point2D> after, boolean arranged, String name) {
		this.before = before;
		this.after = after;
		this.arranged = arranged;
		this.name = name;
	}

	/** @return the saved place of every MFrag; null for one that has none */
	static Map<MFrag, Point2D> placesOf(List<MFrag> mfrags) {
		Map<MFrag, Point2D> places = new IdentityHashMap<MFrag, Point2D>();
		for (MFrag mfrag : mfrags) {
			places.put(mfrag, mfrag.getMapPosition());
		}
		return places;
	}

	boolean isArrange() {
		return arranged;
	}

	void setThen(Runnable shown) {
		then = shown;
	}

	/**
	 * The frames without a saved place are placed by the shape in use, so an <i>Arrange</i> takes that with it.
	 *
	 * @param undone runs when the step is taken back
	 * @param redone runs when it is done again
	 */
	FrameStep shaped(Runnable undone, Runnable redone) {
		back = undone;
		again = redone;
		return this;
	}

	/** Puts the places of before the step back into the model. */
	void takeBack() {
		back.run();
		before.forEach(MFrag::setMapPosition);
	}

	@Override
	public void undo() {
		super.undo();
		takeBack();
		then.run();
	}

	@Override
	public void redo() {
		super.redo();
		again.run();
		after.forEach(MFrag::setMapPosition);
		then.run();
	}

	@Override
	public String getPresentationName() {
		return name;
	}
}
