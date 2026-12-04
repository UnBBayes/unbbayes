package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.umpst.FileSave;
import unbbayes.io.umpst.UmpIO;
import unbbayes.model.umpst.entity.EntityModel;
import unbbayes.model.umpst.goal.GoalModel;
import unbbayes.model.umpst.goal.HypothesisModel;
import unbbayes.model.umpst.project.UMPSTProject;

/**
 * Tutorial test for the experimental "Write the requirements of a model with UMP-ST" page
 * ({@code docs/tutorials/umpst.md}) and its Portuguese version ({@code docs/pt/umpst.md}), issues #506 and #443.
 * <p>
 * The page builds a project in the UMP-ST window, saves it with File &gt; Save as and opens it again with
 * File &gt; Open. This test reads the page's table of what the project holds (kind, ID, description), builds the
 * same project the way the forms do, saves it with {@link FileSave} (Save as) and reads it back with
 * {@link UmpIO} (the main File &gt; Open). The saved project must hold exactly the rows of the table: same
 * goals, hypotheses of each goal and entities, with the IDs the forms give them (1, 2, ... in order).
 * <p>
 * It also checks that each description of the table is one the steps tell the reader to type.
 * <p>
 * <b>If this test fails, the page and UMP-ST disagree.</b> Either saving or opening changed what a project keeps
 * (fix the code, or update the page and its screenshots), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class UmpstPageTest {

	/**
	 * @return each page with the headers of its table and its names for a goal, a hypothesis and an entity
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/umpst.md", "Kind", "ID", "Description", "Goal", "Hypothesis of goal 1", "Entity" },
			{ "docs/pt/umpst.md", "Tipo", "ID", "Descrição", "Objetivo", "Hipótese do objetivo 1", "Entidade" },
		});
	}

	/** Where the project is saved and read back. */
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final String pagePath;
	private final String kind, id, description, goal, hypothesis, entity;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param kind header of the table's first column
	 * @param id header of the ID column
	 * @param description header of the description column
	 * @param goal the page's word for a goal
	 * @param hypothesis the page's words for a hypothesis of goal 1
	 * @param entity the page's word for an entity
	 */
	public UmpstPageTest(String pagePath, String kind, String id, String description, String goal,
			String hypothesis, String entity) {
		this.pagePath = pagePath;
		this.kind = kind;
		this.id = id;
		this.description = description;
		this.goal = goal;
		this.hypothesis = hypothesis;
		this.entity = entity;
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() throws Exception {
		TutorialPage page = TutorialPage.read(pagePath);
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** The table of the page lists what the saved and reopened project holds, and nothing else. */
	@Test
	public void theReopenedProjectHoldsTheTable() throws Exception {
		TutorialPage.Table table = TutorialPage.read(pagePath).tableWithColumn(description);
		int kindColumn = table.column(kind), idColumn = table.column(id), textColumn = table.column(description);

		// the project of the page, built from its rows in order, as the forms number them
		UMPSTProject project = new UMPSTProject();
		project.setAuthorModel("");
		project.setDate("");
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			String rowKind = row.get(kindColumn), text = row.get(textColumn);
			onPage.add(rowKind + " " + row.get(idColumn) + ": " + text);
			if (rowKind.equals(goal)) {
				String goalId = String.valueOf(project.getMapGoal().size() + 1);
				project.getMapGoal().put(goalId, new GoalModel(goalId, text, "", "", "", null));
			} else if (rowKind.equals(hypothesis)) {
				GoalModel first = project.getMapGoal().get("1");
				assertNotNull(table.where() + ": a hypothesis before goal 1", first);
				String hypothesisId = String.valueOf(project.getMapHypothesis().size() + 1);
				Set<GoalModel> goals = new HashSet<GoalModel>();
				goals.add(first);
				HypothesisModel h = new HypothesisModel(hypothesisId, text, "", "", "", goals, null, null);
				first.getMapHypothesis().put(hypothesisId, h);
				project.getMapHypothesis().put(hypothesisId, h);
			} else if (rowKind.equals(entity)) {
				String entityId = String.valueOf(project.getMapEntity().size() + 1);
				project.getMapEntity().put(entityId, new EntityModel(entityId, text, "", "", ""));
			} else {
				throw new AssertionError(table.where() + ": unknown kind " + rowKind);
			}
		}

		// File > Save as, then File > Open
		File file = new File(folder.getRoot(), "procurement.ump");
		new FileSave().saveAsNewFormat(file, project);
		UMPSTProject read = (UMPSTProject) new UmpIO().load(file);

		Set<String> saved = new TreeSet<String>();
		for (GoalModel g : read.getMapGoal().values()) {
			saved.add(goal + " " + g.getId() + ": " + g.getName());
			for (HypothesisModel h : g.getMapHypothesis().values()) {
				saved.add(hypothesis + " " + h.getId() + ": " + h.getName());
			}
		}
		for (EntityModel e : read.getMapEntity().values()) {
			saved.add(entity + " " + e.getId() + ": " + e.getName());
		}
		assertEquals(table.where() + ": the reopened project", onPage, saved);
		assertEquals("procurement", read.getModelName());
	}

	/**
	 * Each description in the table is text the steps tell the reader to type, written as {@code `text`} above
	 * the table, so the table cannot drift from the steps.
	 */
	@Test
	public void theStepsTypeEachDescription() throws Exception {
		TutorialPage page = TutorialPage.read(pagePath);
		TutorialPage.Table table = page.tableWithColumn(description);
		int textColumn = table.column(description);
		StringBuilder steps = new StringBuilder();
		for (String line : page.lines()) {
			if (line.startsWith("| " + kind + " |")) {
				break;
			}
			steps.append(line).append('\n');
		}
		for (List<String> row : table.rows()) {
			String text = row.get(textColumn);
			assertTrue(table.where() + ": no step types `" + text + "`", steps.indexOf("`" + text + "`") >= 0);
		}
	}
}
