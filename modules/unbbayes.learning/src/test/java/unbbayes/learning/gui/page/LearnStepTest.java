package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.api.LearningProblem;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningScore;
import unbbayes.learning.api.LearningSetting;
import unbbayes.actions.DataTable;
import unbbayes.draw.CanvasPalette;

/** Step 3 of Learning 2.0, <i>Learn</i> (#3135): the method, its settings, the score and the order for K2. */
public class LearnStepTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	private static Supplier<LearningRequest.Builder> data(String... rows) {
		List<String[]> table = new ArrayList<String[]>();
		for (String row : rows) {
			String[] cells = row.split(" ");
			for (int i = 0; i < cells.length; i++) {
				cells[i] = cells[i].equals("?") ? null : cells[i];
			}
			table.add(cells);
		}
		LearningData data = LearningData.of(new DataTable("t", Arrays.asList("a", "b", "c"), table), false);
		return () -> LearningRequest.of(data);
	}

	private static LearnStep step() {
		return new LearnStep(WORDS, data("x x x", "y y y", "x y x"));
	}

	private static Component find(Container in, String name) {
		for (Component component : in.getComponents()) {
			if (name.equals(component.getName())) {
				return component;
			}
			if (component instanceof Container) {
				Component inside = find((Container) component, name);
				if (inside != null) {
					return inside;
				}
			}
		}
		return null;
	}

	private static <T extends Component> T part(LearnStep step, Class<T> type, String name) {
		return type.cast(find(step.component(), name));
	}

	private static void click(LearnStep step, String name) {
		part(step, AbstractButton.class, name).doClick();
	}

	private static void type(LearnStep step, LearningSetting setting, String text) {
		part(step, JTextField.class, "field." + setting.name()).setText(text);
	}

	/** Visible up to the step itself: a test has no window. */
	private static boolean shows(LearnStep step, String name) {
		for (Component c = find(step.component(), name); c != step.component(); c = c.getParent()) {
			if (c == null || !c.isVisible()) {
				return false;
			}
		}
		return true;
	}

	/** The step before gives no builder until it has read data, and the page builds this step at once. */
	@Test
	public void itWaitsForTheData() {
		AtomicReference<Supplier<LearningRequest.Builder>> now = new AtomicReference<>(() -> null);
		LearnStep step = new LearnStep(WORDS, () -> now.get().get());

		for (LearningMethod method : LearningMethod.values()) {
			if (method != LearningMethod.AVERAGED_HILL_CLIMBING) {
				click(step, "method." + method.name());
				assertEquals("There are no rows to learn from.", step.problem());
				assertNull(step.request());
			}
		}

		now.set(data("x x x", "y y y"));
		step.reload();
		assertNull(step.problem());
	}

	/** The page writes what it recommends; a number the run doesn't use would mislead. */
	@Test
	public void theNumbersShownAreTheOnesTheRequestUses() {
		for (LearningMethod method : LearningMethod.values()) {
			LearningRequest request = data("x x x", "y y y").get().method(method).build();
			LearnChoices choices = new LearnChoices();
			choices.method = method;
			assertEquals(request.getMostParents(), Integer.parseInt(choices.recommended(LearningSetting.MOST_PARENTS)));
			assertEquals(request.getResamples(), Integer.parseInt(choices.recommended(LearningSetting.RESAMPLES)));
			assertEquals(request.getSeed(), Long.parseLong(choices.recommended(LearningSetting.SEED)));
			assertEquals(request.getTabuLength(), Integer.parseInt(choices.recommended(LearningSetting.TABU_LENGTH)));
			assertEquals(request.getStepsWithoutGain(),
					Integer.parseInt(choices.recommended(LearningSetting.STEPS_WITHOUT_GAIN)));
			assertEquals(request.getRestarts(), Integer.parseInt(choices.recommended(LearningSetting.RESTARTS)));
			assertEquals(request.getChangesAtRestart(),
					Integer.parseInt(choices.recommended(LearningSetting.CHANGES_AT_RESTART)));
			assertEquals(request.getEquivalentRows(),
					Double.parseDouble(choices.recommended(LearningSetting.EQUIVALENT_ROWS)), 0);
			assertEquals(request.getLeastGain(), Double.parseDouble(choices.recommended(LearningSetting.LEAST_GAIN)), 0);
			assertEquals(request.getSignificance(),
					Double.parseDouble(choices.recommended(LearningSetting.SIGNIFICANCE)), 0);
			assertEquals(request.getShareToKeep() * 100 + "%",
					Double.parseDouble(choices.recommended(LearningSetting.SHARE_TO_KEEP).replace("%", "")) + "%");
			assertFalse(request.getMostSteps().isPresent());
			assertFalse(request.getMostConditions().isPresent());
			assertEquals(request.isTurning(), choices.turning);
			assertEquals(request.isLimitSparseTests(), !choices.noLimit);
		}
	}

	@Test
	public void theRecommendedChoicesAreSet() {
		LearnStep step = step();
		LearningRequest request = step.request();

		assertNull(step.problem());
		assertEquals(LearningMethod.GES, request.getMethod());
		assertEquals(LearningScore.BIC, request.getScore());
		assertEquals(200, request.getResamples());
		assertFalse(request.isSet(LearningSetting.MOST_PARENTS));
		assertEquals("Find the arcs from the data", step.line());
	}

	@Test
	public void aWrongNumberStopsAndNamesTheField() {
		LearnStep step = step();
		type(step, LearningSetting.MOST_PARENTS, "-1");
		assertEquals("Most parents for one variable: A whole number, 0 or more.", step.problem());

		type(step, LearningSetting.MOST_PARENTS, "3000000000");
		assertEquals("Most parents for one variable: A whole number up to " + String.format("%,d", Integer.MAX_VALUE) + ".", step.problem());

		type(step, LearningSetting.MOST_PARENTS, "3");
		type(step, LearningSetting.SEED, "-3000000000");
		assertNull(step.problem());
		assertEquals(3, step.request().getMostParents());
		assertEquals(-3000000000L, step.request().getSeed());
	}

	@Test
	public void theCardSaysHowManySettingsChangedAndCanSetThemBack() {
		LearnStep step = step();
		type(step, LearningSetting.MOST_STEPS, "5");
		click(step, "turning");
		assertEquals("More settings (2 changed)", part(step, AbstractButton.class, "moreSettings").getText());

		click(step, "useRecommended");
		assertEquals("More settings", part(step, AbstractButton.class, "moreSettings").getText());
		assertTrue(step.request().isTurning());
		assertFalse(step.request().getMostSteps().isPresent());
	}

	@Test
	public void resamplesAreOffWhileNothingIsChecked() {
		LearnStep step = step();
		type(step, LearningSetting.RESAMPLES, "20");
		click(step, "checkShares");

		assertFalse(part(step, JTextField.class, "field.RESAMPLES").isEnabled());
		assertEquals(0, step.request().getResamples());

		click(step, "checkShares");
		assertEquals(20, step.request().getResamples());
	}

	/** The Uber TL's point: the averaged method has no box, and there the number is how often it learns. */
	@Test
	public void resamplesAreAlwaysOnWithTheAveragedMethod() {
		LearnStep step = step();
		click(step, "checkShares");
		click(step, "method.AVERAGED_TABU");

		assertFalse(shows(step, "checkShares"));
		assertTrue(part(step, JTextField.class, "field.RESAMPLES").isEnabled());
		assertEquals(50, step.request().getResamples());
		assertNull(step.problem());
	}

	@Test
	public void withMissingValuesTheArcsAreNotCheckedAndTheAveragedMethodIsStopped() {
		LearnStep step = new LearnStep(WORDS, data("x x x", "y ? y", "x y x"));

		assertFalse(part(step, AbstractButton.class, "checkShares").isEnabled());
		assertEquals(0, step.request().getResamples());
		assertNull(step.problem());

		click(step, "method.AVERAGED_TABU");
		assertEquals("This method needs complete rows. These variables have missing values: b.", step.problem());
	}

	@Test
	public void aScoreThatDoesNotSuitTheMethodIsNotOffered() {
		assertFalse(LearnChoices.scores(LearningMethod.GES).contains(LearningScore.GH));
		assertFalse(LearnChoices.scores(LearningMethod.K2).contains(LearningScore.GHS));
		assertTrue(LearnChoices.scores(LearningMethod.TABU).contains(LearningScore.GH));
		assertTrue(LearnChoices.scores(LearningMethod.PC_STABLE).isEmpty());

		LearnStep step = step();
		click(step, "method.TABU");
		step.choices.score = LearningScore.GH;
		click(step, "method.GES");
		assertEquals(LearningScore.BIC, step.request().getScore());
		assertNull(step.problem());
	}

	@Test
	public void everyMethodBuildsARequestWithOnlyItsOwnSettings() {
		LearnStep step = step();
		type(step, LearningSetting.MOST_STEPS, "4");
		for (LearningMethod method : LearningMethod.values()) {
			if (method == LearningMethod.AVERAGED_HILL_CLIMBING) {
				continue; // not offered
			}
			click(step, "method." + method.name());
			assertNull(method.name(), step.problem());
			assertEquals(method.name() + " " + step.request().check(), 0, step.request().check().stream()
					.filter(p -> p.getKind().name().equals("SETTING_NOT_USED")).count());
		}
	}

	@Test
	public void everythingThatCanShowHasWordsInBothLanguages() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), locale);
			for (LearningScore score : LearningScore.values()) {
				words.getString("score." + score.name());
				words.getString("scoreText." + score.name());
			}
			for (LearningMethod method : LearningMethod.values()) {
				if (method != LearningMethod.AVERAGED_HILL_CLIMBING) {
					words.getString("method." + method.name());
					words.getString("about." + method.name());
				}
			}
			for (LearningProblem.Kind kind : LearningProblem.Kind.values()) {
				if (kind.stopsRun()) {
					words.getString("problem." + kind.name());
				}
			}
		}
	}

	@Test
	public void theOrderIsSaidToBeUnsetUntilThePersonSetsIt() {
		LearnStep step = step();
		assertFalse(shows(step, "orderCard"));
		click(step, "method.K2");

		assertTrue(shows(step, "orderWarning"));
		assertFalse(step.request().isSet(LearningSetting.ORDER));

		click(step, "chip.a");
		click(step, "later");
		assertEquals(Arrays.asList("b", "a", "c"), step.request().getOrder());
		assertFalse(shows(step, "orderWarning"));
		assertFalse(shows(step, "orderRight"));
	}

	@Test
	public void anOrderSetForOtherDataDoesNotCount() {
		AtomicReference<Supplier<LearningRequest.Builder>> now = new AtomicReference<>(data("x x x", "y y y"));
		LearnStep step = new LearnStep(WORDS, () -> now.get().get());
		click(step, "method.K2");
		click(step, "orderRight");

		now.set(() -> data("x x x", "y y y").get().variables(Arrays.asList("a", "c")));
		step.reload();
		assertFalse("leaving a variable out keeps the order", shows(step, "orderWarning"));

		LearningData other = LearningData.of(new DataTable("u", Arrays.asList("p", "q"),
				Arrays.asList(new String[] { "x", "x" }, new String[] { "y", "y" })), false);
		now.set(() -> LearningRequest.of(other));
		step.reload();
		assertTrue(shows(step, "orderWarning"));
		assertFalse(step.request().isSet(LearningSetting.ORDER));
	}

	/** "1,000" must not be taken as 1. */
	@Test
	public void aNumberThatReadsAsThousandsIsNotTaken() {
		LearnStep step = step();
		step.choices.score = LearningScore.BDEU;
		click(step, "method.TABU");
		type(step, LearningSetting.EQUIVALENT_ROWS, "1,000");

		assertEquals("Rows that the prior is worth: Write thousands without a comma or a point: 1000.", step.problem());
	}

	/** With a column that counts the rows, the rows are the cases, not the lines of the file. */
	@Test
	public void theStatusCountsTheCasesAndSaysOneInTheSingular() throws IOException {
		assertEquals("Ready to learn from 10,000 rows.", stepOnCounts("x y 9999", "y x 1").status());
		assertEquals("Ready to learn from 1 row.", stepOnCounts("x y 1").status());
	}

	/** Another data file asks before it takes a chosen method away (#3137). */
	@Test
	public void aChosenMethodIsAChangeThatWouldBeLost() throws Exception {
		LearnStep step = step();
		step.shown();
		assertFalse(step.hasChanges());
		click(step, "method.AVERAGED_TABU");
		assertTrue(step.hasChanges());
	}

	/**
	 * A wrapping text that asked for the width it had would keep the step from getting narrower, and the layout would
	 * then put every part at its smallest: cut sentences, a field a few pixels wide (#3137).
	 */
	@Test
	public void theStepGetsNarrowerAfterItHasBeenWide() {
		LearnStep step = step(new Locale("pt", "BR"), data("x x x", "y y y", "x y x"));
		step.shown();
		click(step, "method.AVERAGED_TABU");
		JPanel window = new JPanel(new BorderLayout());
		window.add(step.component());

		for (int width : new int[] { 1400, 900 }) {
			window.setSize(UIScale.scale(width), UIScale.scale(760));
			for (int pass = 0; pass < 4; pass++) {
				layout(window);
			}
		}

		int asked = part(step, JTextField.class, "field.SHARE_TO_KEEP").getParent().getParent().getPreferredSize().width;
		assertTrue("the methods ask for " + asked, asked <= UIScale.scale(600));
	}

	private static LearnStep stepOnCounts(String... lines) throws IOException {
		File file = File.createTempFile("counts", ".txt");
		file.deleteOnExit();
		List<String> text = new ArrayList<String>(Arrays.asList(lines));
		text.add(0, "a b count");
		Files.write(file.toPath(), text, StandardCharsets.UTF_8);
		LearningData data = LearningData.from(file).countColumn("count").read();
		LearnStep step = new LearnStep(WORDS, () -> LearningRequest.of(data));
		step.choices.method = LearningMethod.HILL_CLIMBING;
		return step;
	}

	/** A thousand written with its separator is refused saying how to write it. */
	@Test
	public void thousandsAreWrittenWithoutSeparators() {
		LearnStep step = step();
		for (String text : new String[] { "1,000", "1 000" }) {
			type(step, LearningSetting.RESAMPLES, text);
			assertTrue(step.problem(), step.problem().endsWith("Write thousands without a comma or a point: 1000."));
		}
		LearnStep portuguese = new LearnStep(ResourceBundle.getBundle(PageResources.class.getName(), new Locale("pt")),
				data("x x x", "y y y", "x y x"));
		type(portuguese, LearningSetting.RESAMPLES, "1.000");
		assertTrue(portuguese.problem(), portuguese.problem().endsWith("sem ponto nem v\u00edrgula: 1000."));
		// there the comma is the decimal separator: 1,500 may mean 1.5, so 1500 is not proposed
		type(portuguese, LearningSetting.RESAMPLES, "1,500");
		assertTrue(portuguese.problem(), portuguese.problem().endsWith("sem ponto nem v\u00edrgula."));
	}

	/** A sign doesn't let a thousand through, to be read as 1. */
	@Test
	public void aSignedThousandIsRefusedToo() {
		LearnStep step = step();
		LearnStep portuguese = new LearnStep(ResourceBundle.getBundle(PageResources.class.getName(), new Locale("pt")),
				data("x x x", "y y y", "x y x"));
		for (String sign : new String[] { "+", "-" }) {
			type(step, LearningSetting.RESAMPLES, sign + "1,000");
			assertTrue(step.problem(), step.problem().endsWith("without a comma or a point: " + sign + "1000."));
			type(portuguese, LearningSetting.RESAMPLES, sign + "1.000");
			assertTrue(portuguese.problem(), portuguese.problem().endsWith("sem ponto nem v\u00edrgula: " + sign + "1000."));
			type(portuguese, LearningSetting.RESAMPLES, sign + "1,000");
			assertTrue(portuguese.problem(), portuguese.problem().endsWith("sem ponto nem v\u00edrgula."));
		}
	}

	@Test
	public void theRecommendedMethodIsOneClickFromTheOrder() {
		LearnStep step = step();
		click(step, "method.K2");
		click(step, "useRecommendedMethod");

		assertEquals(LearningMethod.GES, step.request().getMethod());
		assertFalse(shows(step, "orderCard"));
	}

	@Test
	public void theOtherSettingsOfTheMethodAreInItsCard() {
		LearnStep step = step();
		click(step, "method.AVERAGED_TABU");
		type(step, LearningSetting.SHARE_TO_KEEP, "70");
		assertEquals(0.7, step.request().getShareToKeep(), 1e-9);

		click(step, "method.PC_STABLE");
		type(step, LearningSetting.SIGNIFICANCE, "0,01");
		click(step, "noLimit");
		assertEquals(0.01, step.request().getSignificance(), 1e-9);
		assertFalse(step.request().isLimitSparseTests());

		type(step, LearningSetting.SIGNIFICANCE, "1");
		assertEquals("Significance level: A number more than 0 and less than 1.", step.problem());
	}

	@Test
	public void everyMethodCanBeLaidOutAndPaintedInBothLanguages() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			LearnStep step = step(locale, data("x x x", "y y y", "x y x"));
			click(step, "moreSettings");
			for (LearningMethod method : LearningMethod.values()) {
				if (method != LearningMethod.AVERAGED_HILL_CLIMBING) {
					click(step, "method." + method.name());
					paint(step, 900);
				}
			}
		}
	}

	private static String lineUnderTheTitle(LearnStep step) {
		return part(step, JTextArea.class, "learnLine").getText();
	}

	@Test
	public void theLineUnderTheTitleIsTrue() {
		LearnStep step = step();
		assertEquals(WORDS.getString("learnReady"), lineUnderTheTitle(step));

		type(step, LearningSetting.SEED, "7");
		assertEquals(WORDS.getString("choicesSet"), lineUnderTheTitle(step));
		type(step, LearningSetting.SEED, "x");
		assertEquals("Seed: A whole number.", lineUnderTheTitle(step));
		type(step, LearningSetting.SEED, "1");

		click(step, "method.K2");
		assertEquals(WORDS.getString("needsOrder"), lineUnderTheTitle(step));
		click(step, "orderRight");
		assertEquals(WORDS.getString("choicesSet"), lineUnderTheTitle(step));

		LearnStep gaps = new LearnStep(WORDS, data("x x x", "y ? y", "x y x"));
		assertEquals(WORDS.getString("learnReady"), lineUnderTheTitle(gaps));
	}

	@Test
	public void theCheckAndTheAveragedMethodKeepTheirOwnResamples() {
		LearnStep step = step();
		type(step, LearningSetting.RESAMPLES, "500");
		click(step, "method.AVERAGED_TABU");
		assertEquals(50, step.request().getResamples());

		type(step, LearningSetting.RESAMPLES, "80");
		assertEquals(80, step.request().getResamples());
		click(step, "method.GES");
		assertEquals(500, step.request().getResamples());
	}

	@Test
	public void theRecommendedSettingsAreOfferedOnlyWhenOneWasChanged() {
		LearnStep step = step();
		click(step, "moreSettings");
		assertFalse(shows(step, "useRecommended"));

		click(step, "method.PC_STABLE");
		type(step, LearningSetting.SIGNIFICANCE, "0.01");
		assertTrue(shows(step, "useRecommended"));

		click(step, "useRecommended");
		assertFalse(shows(step, "useRecommended"));
		assertEquals("moreSettings", step.focused.getName());
	}

	@Test
	public void theFocusStaysOnTheButtonUntilItGoesOff() {
		LearnStep step = step();
		click(step, "method.K2");
		click(step, "chip.a");
		click(step, "later");
		assertEquals("later", step.focused.getName());

		click(step, "later");
		assertEquals("chip.a", step.focused.getName());

		click(step, "method.K2");
		LearnStep other = step();
		click(other, "method.K2");
		click(other, "useRecommendedMethod");
		assertEquals("method.GES", other.focused.getName());
	}

	/** Pictures for the design review, painted off screen; set {@code -Dlearning.pictures=<folder>}. */
	@Test
	public void paintsPictures() throws Exception {
		String folder = System.getProperty("learning.pictures");
		if (folder == null) {
			return;
		}
		LookAndFeel before = UIManager.getLookAndFeel();
		try {
			for (boolean dark : new boolean[] { false, true }) {
				UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
				String prefix = new File(folder, dark ? "dark-" : "light-").getPath();
				LearnStep mmhc = step();
				click(mmhc, "moreMethods");
				click(mmhc, "method.MMHC");
				click(mmhc, "moreSettings");
				ImageIO.write(paint(mmhc, 900), "png", new File(prefix + "mmhc.png"));

				LearnStep wrong = step();
				click(wrong, "moreSettings");
				type(wrong, LearningSetting.MOST_PARENTS, "-1");
				click(wrong, "moreSettings");
				ImageIO.write(paint(wrong, 900), "png", new File(prefix + "wrong-number.png"));

				LearnStep order = step(new Locale("pt"), eight());
				click(order, "method.K2");
				click(order, "chip.tuberculose");
				ImageIO.write(paint(order, 600), "png", new File(prefix + "pt-order.png"));

				LearnStep start = step();
				ImageIO.write(paint(start, 900), "png", new File(prefix + "start.png"));
			}
		} finally {
			UIManager.setLookAndFeel(before);
		}
	}

	private static Supplier<LearningRequest.Builder> eight() {
		String[] names = { "asia", "tuberculose", "fumante", "cancer", "bronquite", "tb_ou_cancer", "raio_x", "dispneia" };
		List<String[]> rows = new ArrayList<String[]>();
		for (String value : new String[] { "sim", "nao" }) {
			String[] row = new String[names.length];
			Arrays.fill(row, value);
			rows.add(row);
		}
		LearningData data = LearningData.of(new DataTable("t", Arrays.asList(names), rows), false);
		return () -> LearningRequest.of(data);
	}

	private static LearnStep step(Locale locale, Supplier<LearningRequest.Builder> data) {
		return new LearnStep(ResourceBundle.getBundle(PageResources.class.getName(), locale), data);
	}

	private static BufferedImage paint(LearnStep step, int width) {
		JPanel window = new JPanel(new BorderLayout());
		window.setBackground(CanvasPalette.current().canvas());
		window.add(step.component());
		window.setSize(width, 1100);
		for (int pass = 0; pass < 4; pass++) {
			layout(window);
		}
		BufferedImage image = new BufferedImage(width, 1100, BufferedImage.TYPE_INT_RGB);
		window.printAll(image.createGraphics());
		return image;
	}

	private static void layout(Component component) {
		if (component instanceof Container) {
			component.invalidate();
			((Container) component).doLayout();
			for (Component child : ((Container) component).getComponents()) {
				layout(child);
			}
		}
	}
}
