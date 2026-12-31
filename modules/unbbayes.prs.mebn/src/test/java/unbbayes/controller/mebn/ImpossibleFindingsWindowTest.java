package unbbayes.controller.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.RuleChain;
import org.junit.rules.Timeout;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;

import unbbayes.controller.mebn.resources.Resources;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.WarningPanel;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * The MEBN window says so when findings can't all be true, instead of showing zeros (#3185). The tests drive the window's controller, and read and
 * close the real message window.
 * <p>
 * Each test runs on the event thread, as the program does. When another thread opens a message, the timer can close it when it is showing but
 * <code>Dialog.show</code> hasn't made the loop that waits for it yet. Nothing ends that loop then (#3366).
 */
public class ImpossibleFindingsWindowTest {

	/** Ends a test that waits for a window (#5119): after two minutes, closes the dialogs that show and names them. */
	@org.junit.Rule
	public final org.junit.rules.ExternalResource windowLimit = new org.junit.rules.ExternalResource() {
		private final java.util.List<String> closed = new java.util.concurrent.CopyOnWriteArrayList<String>();
		private javax.swing.Timer timer;

		@Override
		protected void before() {
			// a Swing timer also runs while a modal window waits
			timer = new javax.swing.Timer(1000, event -> {
				for (java.awt.Window window : java.awt.Window.getWindows()) {
					if (window instanceof java.awt.Dialog && window.isShowing()) {
						closed.add(((java.awt.Dialog) window).getTitle());
						window.dispose();
					}
				}
			});
			timer.setInitialDelay(120000);
			timer.start();
		}

		@Override
		protected void after() {
			timer.stop();
			org.junit.Assert.assertEquals("still open after the time limit", java.util.Collections.emptyList(), closed);
		}
	};

	private static final String IMPOSSIBLE = "These findings can't all be true: together they have probability 0 in this model. Remove or change one of them.\n"
			+ "Until then, the other nodes show their probabilities without any findings.";
	private static final String STATUS = "No answer for these findings. The numbers shown don't include them.";

	/** A test takes a second or two. If one hangs all the same, only that test fails, and soon. */
	@Rule
	public final RuleChain rules = RuleChain.outerRule(Timeout.seconds(60)).around(ImpossibleFindingsWindowTest::onEventThread);

	private MEBNController controller;
	private ResourceBundle texts;
	/** The messages shown since the last look, and the timer that reads and closes them. */
	private final List<String> messages = Collections.synchronizedList(new ArrayList<String>());
	private Timer reader;

	/** Runs a test on the event thread, with {@link #setUp} and {@link #tearDown}, and throws here what it throws there. */
	private static Statement onEventThread(Statement test, Description description) {
		return new Statement() {
			@Override
			public void evaluate() throws Throwable {
				if (GraphicsEnvironment.isHeadless()) {
					test.evaluate(); // setUp skips it
					return;
				}
				AtomicReference<Throwable> thrown = new AtomicReference<Throwable>();
				SwingUtilities.invokeAndWait(() -> {
					try {
						test.evaluate();
					} catch (Throwable e) {
						thrown.set(e);
					}
				});
				if (thrown.get() != null) {
					throw thrown.get();
				}
			}
		};
	}

	@Before
	public void setUp() throws Exception {
		assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		texts = (ResourceBundle) controllerTexts().get(null);
		useTexts(Locale.ENGLISH);
		reader = new Timer(20, e -> {
			for (Window w : Window.getWindows()) {
				if (w instanceof JDialog && w.isShowing() && ((JDialog) w).getContentPane().getComponentCount() > 0
						&& ((JDialog) w).getContentPane().getComponent(0) instanceof JOptionPane) {
					messages.add(String.valueOf(((JOptionPane) ((JDialog) w).getContentPane().getComponent(0)).getMessage()));
					w.dispose();
				}
			}
		});
		reader.start();
	}

	@After
	public void tearDown() throws Exception {
		if (reader != null) {
			reader.stop();
			controllerTexts().set(null, texts);
		}
	}

	private static Field controllerTexts() throws Exception {
		Field field = MEBNController.class.getDeclaredField("resourcePN");
		field.setAccessible(true);
		return field;
	}

	private static void useTexts(Locale locale) throws Exception {
		controllerTexts().set(null, ResourceBundle.getBundle(Resources.class.getName(), locale, Resources.class.getClassLoader(),
				ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT)));
	}

	private void query(String folder, String model, String situation, String node, String argument) throws Exception {
		File examples = new File("../../examples/mebn/" + folder);
		load(new File(examples, model), new File(examples, situation));
		ask(node, argument);
	}

	private void load(File model, File situation) throws Exception {
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(model);
		controller = new MEBNController(mebn, new MEBNNetworkWindow(mebn));
		controller.loadFindingsFile(situation);
	}

	private void ask(String node, String argument) throws Exception {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		controller.setSSBNGenerator(generator);
		controller.executeQuery(Collections.singletonList(new MEBNQueryService().createQuery(controller.getMultiEntityBayesianNetwork(), node, argument)));
	}

	private void queryVehicles() throws Exception {
		query("VehicleIdentification", "VehicleIdentification.ubf", "VehicleIdentification.plm", "ObjectType", "Obj1");
	}

	private ProbabilisticNode node(String name) {
		return (ProbabilisticNode) controller.getSpecificSituationBayesianNetwork().getNode(name);
	}

	private static double[] numbers(ProbabilisticNode node) {
		double[] p = new double[node.getStatesSize()];
		for (int i = 0; i < p.length; i++) {
			p[i] = node.getMarginalAt(i);
		}
		return p;
	}

	/** The one message since the last look; null if there was none. */
	private String message() {
		assertTrue("more than one message: " + messages, messages.size() < 2);
		return messages.isEmpty() ? null : messages.remove(0);
	}

	private String status() {
		return controller.getScreen().getStatus().getText();
	}

	/** Every row of the evidence tree has numbers: no node shows only zeros. */
	private void assertNoZerosShown() {
		JTree tree = controller.getScreen().getEvidenceTree();
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
		assertTrue("the tree is empty", root.getChildCount() > 0);
		for (int i = 0; i < root.getChildCount(); i++) {
			boolean number = false;
			for (int s = 0; s < root.getChildAt(i).getChildCount(); s++) {
				number |= String.valueOf(root.getChildAt(i).getChildAt(s)).matches(".*: .*[1-9].*");
			}
			assertTrue("only zeros in the tree: " + root.getChildAt(i), number);
		}
		for (Node n : controller.getSpecificSituationBayesianNetwork().getNodes()) {
			assertEquals(n.getName(), 1, Arrays.stream(numbers((ProbabilisticNode) n)).sum(), 1e-4);
		}
	}

	/** The issue's example: its situation says that an operator is Romulan, which its model rules out. The next query starts afresh. */
	@Test
	public void aQueryWithImpossibleFindingsSaysSo() throws Exception {
		query("StarTrek", "StarTrek_Laxmi.ubf", "KB_Laxmi.plm", "OperatorSpecies", "ST0");
		assertEquals(IMPOSSIBLE, message());
		assertEquals(STATUS, status());
		assertNoZerosShown();
		ProbabilisticNode species = node("OperatorSpecies__ST0");
		assertEquals("Romulan", species.getStateAt(species.getEvidence()));

		// Reset enters the same findings again
		controller.initialize();
		assertEquals(IMPOSSIBLE, message());
		assertEquals(STATUS, status());
		assertNoZerosShown();

		// a question about a node that says nothing of the two findings is told too (#4652)
		controller.executeQuery(Collections.singletonList(new MEBNQueryService().createQuery(controller.getMultiEntityBayesianNetwork(),
				"HarmPotential", "ST0", "T0")));
		// its network has neither finding, so nothing is said about numbers without findings
		assertEquals(IMPOSSIBLE.substring(0, IMPOSSIBLE.indexOf('\n')), message());
		assertEquals(STATUS, status());
	}

	/** A finding added in the window that contradicts another: both stay, and removing the last one gives the earlier numbers. */
	@Test
	public void anAddedFindingThatContradictsAnotherSaysSo() throws Exception {
		queryVehicles();
		assertNull(message());
		assertEquals("Ready", status());
		ProbabilisticNode type = node("ObjectType__Obj1"), speed = node("Speed__obj1_T0");
		type.addFinding(type.getStateIndex("Tracked"));
		controller.propagate();
		assertNull(message());
		String answered = status();
		double[] before = numbers(speed);

		// a tracked vehicle is never very fast
		speed.addFinding(speed.getStateIndex("VeryFast"));
		for (int again = 0; again < 2; again++) { // the second time, the findings must still be what was entered
			controller.propagate();
			assertEquals(IMPOSSIBLE, message());
			assertEquals(STATUS, status());
			assertEquals("Tracked", type.getStateAt(type.getEvidence()));
			assertEquals("VeryFast", speed.getStateAt(speed.getEvidence()));
			assertNoZerosShown();
		}

		speed.resetEvidence();
		controller.propagate();
		assertNull(message());
		assertEquals(answered, status());
		assertArrayEquals(before, numbers(speed), 1e-6);
	}

	/** "Not this state" stays "not this state" beside an impossible finding, and Reset brings back the query's answer. */
	@Test
	public void aNegativeFindingStaysNegative() throws Exception {
		queryVehicles();
		ProbabilisticNode type = node("ObjectType__Obj1"), speed = node("Speed__obj1_T0");
		double[] answer = numbers(type);
		int wheeled = type.getStateIndex("Wheeled");
		type.addFinding(wheeled, true);
		speed.addFinding(speed.getStateIndex("VeryFast")); // only a wheeled vehicle can be
		controller.propagate();
		assertEquals(IMPOSSIBLE, message());
		assertEquals(0, type.getMarginalAt(wheeled), 0);

		speed.resetEvidence();
		controller.propagate();
		assertNull(message());
		double rest = 1 - answer[wheeled];
		for (int i = 0; i < answer.length; i++) {
			assertEquals(type.getStateAt(i), i == wheeled ? 0 : answer[i] / rest, type.getMarginalAt(i), 1e-6);
		}

		type.addFinding(type.getStateIndex("Tracked"));
		speed.addFinding(speed.getStateIndex("VeryFast"));
		controller.propagate();
		assertEquals(IMPOSSIBLE, message());
		controller.initialize();
		assertNull(message());
		assertArrayEquals(answer, numbers(type), 1e-6);
		assertTrue(status(), !STATUS.equals(status()));
	}

	@Test
	public void theMessageIsInPortugueseToo() throws Exception {
		useTexts(new Locale("pt"));
		query("StarTrek", "StarTrek_Laxmi.ubf", "KB_Laxmi.plm", "OperatorSpecies", "ST0");
		assertEquals("Estas evid\u00eancias n\u00e3o podem ser todas verdadeiras: juntas, elas t\u00eam probabilidade 0 neste modelo. Remova ou mude uma delas.\n"
				+ "At\u00e9 l\u00e1, os outros n\u00f3s mostram suas probabilidades sem nenhuma evid\u00eancia.", message());
		assertEquals("Sem resposta para estas evid\u00eancias. Os n\u00fameros mostrados n\u00e3o as incluem.", status());
	}

	/** Two reports on one object get new probabilities. They move each other, and the window's list of warnings says where each ended (#3482). */
	@Test
	public void theWarningsSayWhichNodesMissTheirNumbers() throws Exception {
		File examples = new File("../../examples/mebn/VehicleIdentification"), facts = File.createTempFile("reports", ".plm");
		facts.deleteOnExit();
		String text = new String(Files.readAllBytes(new File(examples, "VehicleIdentification.plm").toPath()), StandardCharsets.UTF_8);
		Files.write(facts.toPath(), text.replace("(REPORTEDOBJECT RPT2) OBJ2", "(REPORTEDOBJECT RPT2) OBJ1")
				.replace("(REPORTEDREGION RPT2) RGN2", "(REPORTEDREGION RPT2) RGN1").getBytes(StandardCharsets.UTF_8));
		load(new File(examples, "VehicleIdentification.ubf"), facts);
		MultiEntityBayesianNetwork mebn = controller.getMultiEntityBayesianNetwork();
		ResidentNode report = mebn.getDomainResidentNode("ImageTypeReport");
		for (int reports = 1; reports <= 2; reports++) {
			ObjectEntityInstance argument = mebn.getObjectEntityContainer().getEntityInstanceByName("Rpt" + reports);
			report.addRandomVariableFinding(new RandomVariableFinding(report, new ObjectEntityInstance[] {argument},
					new SoftEvidenceEntity("uncertain", Arrays.asList(0.2f, 0.3f, 0.5f), false), mebn));
			ask("ObjectType", "Obj1");
			List<String> said = new ArrayList<String>();
			for (SSBNWarning warning : controller.getSSBN().getWarningList()) {
				if (warning.getCode() == SSBNWarning.MISSED_NUMBERS) {
					said.add(warning.getExplanation());
				}
			}
			assertEquals("one node is on its numbers: " + said, reports == 1 ? 0 : 2, said.size());
			if (reports == 2) {
				assertTrue("the list is open", Arrays.stream(Window.getWindows()).anyMatch(w -> w instanceof JDialog && w.isShowing()
						&& ((JDialog) w).getContentPane() instanceof WarningPanel));
			}
			if (!controller.getSSBN().getWarningList().isEmpty()) {
				controller.closeWarningDialog();
			}
		}
		assertNull(message());
	}
}
