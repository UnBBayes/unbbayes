package unbbayes.prs.oobn.compiler;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.gui.oobn.node.OOBNNodeGraphicalWrapper;
import unbbayes.prs.oobn.impl.DefaultOOBNContinuousNode;
import unbbayes.prs.oobn.impl.DefaultOOBNNode;

/** The OOBN nodes with an {@code equals} of their own: two that are equal have one hash (issue #37). */
public class OOBNEqualNodesHashTest {

	@Test
	public void twoEqualWrappersHaveOneHash() {
		OOBNNodeGraphicalWrapper one = wrapper("x");
		OOBNNodeGraphicalWrapper other = wrapper("x");
		assertEquals(one, other);
		assertEquals(one.hashCode(), other.hashCode());
	}

	@Test
	public void twoEqualContinuousNodesHaveOneHash() {
		DefaultOOBNContinuousNode one = DefaultOOBNContinuousNode.newInstance();
		DefaultOOBNContinuousNode other = DefaultOOBNContinuousNode.newInstance();
		one.setName("y");
		other.setName("y");
		assertEquals(one, other);
		assertEquals(one.hashCode(), other.hashCode());
	}

	private OOBNNodeGraphicalWrapper wrapper(String name) {
		DefaultOOBNNode wrapped = DefaultOOBNNode.newInstance();
		wrapped.setName(name);
		OOBNNodeGraphicalWrapper ret = OOBNNodeGraphicalWrapper.newInstance(wrapped);
		ret.setName(name);
		return ret;
	}
}
