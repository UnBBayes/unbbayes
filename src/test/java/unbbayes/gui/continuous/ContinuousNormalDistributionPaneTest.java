package unbbayes.gui.continuous;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.SwingUtilities;

import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.CanvasPalette;

/** Tests for the restyled continuous node distribution pane (issue #79). */
@SuppressWarnings("deprecation")
public class ContinuousNormalDistributionPaneTest {

	@Before
	public void setUp() {
		FlatLightLaf.setup();
	}

	@AfterClass
	public static void restoreLightLaf() {
		FlatLightLaf.setup();
	}

	private static ContinuousNormalDistributionPane pane() {
		ContinuousNormalDistributionPane p = new ContinuousNormalDistributionPane(
				new ArrayList<String>(Arrays.asList("C7")), new ArrayList<String>(Arrays.asList("X")));
		p.fillDiscreteParentStateSelection("C7", Arrays.asList("peach", "lemon"));
		return p;
	}

	@Test
	public void formulaFollowsThePaletteNotHardCodedBlueArial() {
		ContinuousNormalDistributionPane p = pane();
		CanvasPalette palette = CanvasPalette.current();
		assertNotEquals(Color.BLUE, p.getFollowsLabel().getForeground());
		assertEquals(palette.tableHeaderText(), p.getFollowsLabel().getForeground());
		assertNotEquals("Arial", p.getFollowsLabel().getFont().getFamily());
		assertTrue(p.getFollowsLabel().getFont().isBold());
		assertNotNull("the formula has an SVG icon", p.getFollowsLabel().getIcon());
		assertTrue(p.getFollowsLabel().getText().contains("X"));
		assertEquals(palette.canvas(), p.getBackground());
	}

	@Test
	public void buttonsHaveSvgIcons() {
		ContinuousNormalDistributionPane p = pane();
		assertNotNull(p.getConfirmButton().getIcon());
		assertNotNull(p.getCancelButton().getIcon());
	}

	@Test
	public void valuesAndListenersBehaveAsBefore() {
		ContinuousNormalDistributionPane p = pane();
		p.setMeanText("1.5");
		p.setVarianceText("2.0");
		p.setConstantTextList(Arrays.asList("0.3"));
		assertEquals("1.5", p.getMeanText());
		assertEquals("2.0", p.getVarianceText());
		assertEquals(Arrays.asList("0.3"), p.getConstantTextList());
		assertArrayEquals(new int[] {0}, p.getDiscreteParentNodeStateSelectedList());

		AtomicInteger confirmed = new AtomicInteger(), cancelled = new AtomicInteger();
		p.addConfirmButtonActionListener(e -> confirmed.incrementAndGet());
		p.addCancelButtonActionListener(e -> cancelled.incrementAndGet());
		p.getConfirmButton().doClick();
		p.getCancelButton().doClick();
		assertEquals(1, confirmed.get());
		assertEquals(1, cancelled.get());
	}

	@Test
	public void noParentsStillWorks() {
		ContinuousNormalDistributionPane p = new ContinuousNormalDistributionPane(null, null);
		assertEquals(0, p.getDiscreteParentNodeStateSelectedList().length);
		List<String> none = new ArrayList<String>();
		p.setConstantTextList(none);
		assertEquals(none, p.getConstantTextList());
	}

	@Test
	public void themeSwitchRestylesAnOpenPane() throws Exception {
		ContinuousNormalDistributionPane p = pane();
		assertEquals(CanvasPalette.LIGHT.canvas(), p.getBackground());
		FlatDarkLaf.setup();
		SwingUtilities.invokeAndWait(() -> SwingUtilities.updateComponentTreeUI(p));
		// the pane sets its colours once its children are updated
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(CanvasPalette.DARK.canvas(), p.getBackground());
		assertEquals(CanvasPalette.DARK.tableHeaderText(), p.getFollowsLabel().getForeground());
		Font f = p.getFollowsLabel().getFont();
		assertTrue(f.isBold());
	}
}
