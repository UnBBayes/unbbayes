package unbbayes.draw;

import static org.junit.Assert.assertEquals;

import java.awt.Point;

import org.junit.Test;

/** Tests for {@link UShape#textOffset}: where a label goes inside its area. */
public class UShapeTextOffsetTest {

	/** Right-aligned text keeps a gap from the right edge (it used to touch it). */
	@Test
	public void rightTextKeepsGapFromEdge() {
		Point p = UShape.textOffset(UShape.TTYPE_RIGHT, 100, 20, 30, 10);
		assertEquals(100 - 30 - UShape.TEXT_SIDE_GAP, p.x);
	}

	/** Right-aligned text is centred vertically like the others (it used to sit 2 px low). */
	@Test
	public void rightTextIsCentredVerticallyLikeLeftText() {
		Point right = UShape.textOffset(UShape.TTYPE_RIGHT, 100, 20, 30, 10);
		Point left = UShape.textOffset(UShape.TTYPE_LEFT, 100, 20, 30, 10);
		assertEquals(left.y, right.y);
		assertEquals(5, right.y);
	}

	/** Left and centred placement are unchanged from before. */
	@Test
	public void leftAndCentreUnchanged() {
		assertEquals(new Point(2, 5), UShape.textOffset(UShape.TTYPE_LEFT, 100, 20, 30, 10));
		assertEquals(new Point(35, 5), UShape.textOffset(UShape.TTYPE_CENTER, 100, 20, 30, 10));
	}

	/** An unknown type puts the text at the area's origin, as before. */
	@Test
	public void unknownTypeGivesOrigin() {
		assertEquals(new Point(0, 0), UShape.textOffset("other", 100, 20, 30, 10));
	}
}
