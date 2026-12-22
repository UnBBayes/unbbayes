package unbbayes.gui.umpst;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.Locale;

import javax.swing.table.DefaultTableModel;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.umpst.resources.UmpstTexts;
import unbbayes.util.ResourceController;

/**
 * The type column of the UMP-ST traceability tables shows the type in the interface's language, and the
 * code that acts on a row compares the type, not its text (#2327). Before, the column held English words
 * and the double click compared them with {@code equals("Entity")}, so Portuguese showed "Entity" and
 * "Hypothesis".
 */
public class TraceTypeTest {

	private static final Locale PORTUGUESE = new Locale("pt", "BR");

	private Locale previous;

	@Before
	public void rememberLocale() {
		previous = ResourceController.newInstance().getDefaultLocale();
	}

	@After
	public void restoreLocale() {
		ResourceController.newInstance().setDefaultLocale(previous);
	}

	private static void use(Locale locale) {
		ResourceController.newInstance().setDefaultLocale(locale);
	}

	/** In Portuguese, a type cell reads in Portuguese: the words the PT screenshots of #2323 showed in English. */
	@Test
	public void typesArePortugueseUnderThePortugueseLocale() {
		use(PORTUGUESE);
		assertEquals("Entidade", TraceType.ENTITY.toString());
		assertEquals("Hipótese", TraceType.HYPOTHESIS.toString());
		assertEquals("Atributo", TraceType.ATTRIBUTE.toString());
		assertEquals("Relacionamento", TraceType.RELATIONSHIP.toString());
		assertEquals("Regra", TraceType.RULE.toString());
		assertEquals("Grupo", TraceType.GROUP.toString());
		assertEquals("Subobjetivo", TraceType.SUBGOAL.toString());
	}

	/** In English the same cells read in English, with "Atribute" spelt right. */
	@Test
	public void typesAreEnglishUnderTheEnglishLocale() {
		use(Locale.ENGLISH);
		assertEquals("Entity", TraceType.ENTITY.toString());
		assertEquals("Hypothesis", TraceType.HYPOTHESIS.toString());
		assertEquals("Attribute", TraceType.ATTRIBUTE.toString());
	}

	/**
	 * A row's type is the same constant in both languages, so the double click (GroupsEditionPanel,
	 * RulesEditionPanel: {@code dataBacktracking[row][1] == TraceType.ENTITY}) picks the same action
	 * whatever the cell shows.
	 */
	@Test
	public void theActionDependsOnTheTypeNotOnItsText() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, PORTUGUESE }) {
			use(locale);
			DefaultTableModel table = new DefaultTableModel(
					new Object[][] { { "Starship", TraceType.ENTITY, "" }, { "IsHostile", TraceType.RULE, "" } },
					new Object[] { UmpstTexts.get("ttColName"), UmpstTexts.get("ttColType"), "" });
			assertSame(TraceType.ENTITY, table.getValueAt(0, 1));
			assertSame(TraceType.RULE, table.getValueAt(1, 1));
		}
		use(PORTUGUESE);
		assertNotEquals("the type cell no longer equals the English word", "Entity", TraceType.ENTITY.toString());
	}

	/** Column titles that were English literals come from the bundles. */
	@Test
	public void columnTitlesFollowTheLanguage() {
		use(PORTUGUESE);
		assertEquals("Nome", UmpstTexts.get("ttColName"));
		assertEquals("Tipo", UmpstTexts.get("ttColType"));
		assertEquals("Buscar uma entidade", UmpstTexts.get("hpSearchEntity"));
		use(Locale.ENGLISH);
		assertEquals("Name", UmpstTexts.get("ttColName"));
		assertEquals("Search for an entity", UmpstTexts.get("hpSearchEntity"));
	}

	/** The entity and rule forms list linked models by their own type string; it maps to a translated name. */
	@Test
	public void modelTypesMapToTheirDisplayName() {
		assertSame(TraceType.ENTITY, TraceType.fromModelType("Entity"));
		assertSame(TraceType.ATTRIBUTE, TraceType.fromModelType("Attribute"));
		assertSame(TraceType.GOAL, TraceType.fromModelType("Goal"));
		assertNull("a subgoal is a GoalModel: no model type of its own", TraceType.fromModelType(null));
		use(PORTUGUESE);
		assertEquals("Grupo", TraceType.displayNameOfModelType("Group"));
		assertEquals("an unknown type is shown as it is", "Other", TraceType.displayNameOfModelType("Other"));
	}
}
