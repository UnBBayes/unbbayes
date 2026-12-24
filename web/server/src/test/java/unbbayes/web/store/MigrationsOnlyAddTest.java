package unbbayes.web.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * A migration only adds (#3303): a preview runs it on the live database while the version before still serves people from it, and
 * a rollback goes back to that version. See "A migration only adds" in docs/developer/web-hosting.md. This test knows the few forms
 * that are safe for an older server and refuses every other one, so a statement it can't judge needs a reason in {@link #JUDGED}.
 * It reads the SQL and needs no Docker; tools/web/migration_trial.py runs both versions for real.
 */
class MigrationsOnlyAddTest {

	/**
	 * Statements that a person judged, by file and beginning, with the reason why an older server can live with them. Removing or
	 * renaming takes two releases: name the issue, and the release that stopped using the old thing.
	 */
	private static final Map<String, String> JUDGED = Map.of(
			"V5__network_owner_and_state.sql: ALTER TABLE network ADD COLUMN owner_user_id",
			"it points to users without ON DELETE, and an older server never deletes from there",
			"V5__network_owner_and_state.sql: ALTER TABLE network ADD COLUMN state",
			"an older server doesn't name the column, so its rows get the default, legacy, which the check allows",
			"V5__network_owner_and_state.sql: ALTER TABLE network ADD CONSTRAINT network_owner_fits_state",
			"rows of an older server are legacy and have no owner, which fits");

	private static final Pattern NEW_TABLE = Pattern.compile("^CREATE TABLE (\\w+) \\(.*\\)$");
	private static final Pattern INDEX = Pattern.compile("^CREATE (UNIQUE )?INDEX \\w+ ON (\\w+) .*$");
	private static final Pattern ALTER = Pattern.compile("^ALTER TABLE \\w+ (.*)$");
	private static final Pattern NEW_COLUMN = Pattern.compile("^ADD (?:COLUMN )?(?!CONSTRAINT\\b|CHECK\\b|UNIQUE\\b|PRIMARY\\b|FOREIGN\\b|EXCLUDE\\b)\\w+ (.*)$");
	/** A text or a comment, whichever starts first: a text may have -- in it, and a comment an apostrophe. */
	private static final Pattern TEXT_OR_COMMENT = Pattern.compile("('[^']*')|--[^\n]*|(?s:/\\*.*?\\*/)");
	/** A new table or column that points to an older table's row would stop an older server from deleting that one. */
	private static final Pattern HOLDS_A_ROW = Pattern.compile("\\bREFERENCES \\w++ ?+(\\([^)]*\\))?+(?! ?ON DELETE (CASCADE|SET NULL)\\b)");

	@Test
	void everyMigrationOnlyAdds() throws IOException {
		Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/V*.sql");
		assertFalse(files.length < 9, "found only " + files.length + " migrations");
		List<String> found = new ArrayList<>();
		Set<String> used = new HashSet<>();
		for (Resource file : files) {
			if (file.getFilename().startsWith("V1__")) {
				continue; // no server is older than the first one
			}
			for (String statement : notKnownToAdd(file.getContentAsString(StandardCharsets.UTF_8))) {
				String full = file.getFilename() + ": " + statement;
				JUDGED.keySet().stream().filter(full::startsWith).findFirst().ifPresentOrElse(used::add, () -> found.add(full));
			}
		}
		assertEquals(List.of(), found, "the version that is live must work on the new schema: is this safe for it?");
		assertEquals(JUDGED.keySet(), used, "an exception that nothing needs");
	}

	@Test
	void whatMayBreakAnOlderServerIsRefused() {
		for (String refused : List.of("DROP TABLE op;", "ALTER TABLE network DROP COLUMN owner_hash;", "alter table network rename to net;",
				"ALTER TABLE op ALTER COLUMN version TYPE INT;", "ALTER TABLE op ALTER COLUMN args SET NOT NULL;",
				"ALTER TABLE network ADD COLUMN state TEXT\n\tNOT NULL;", "UPDATE network SET owner_hash = NULL;",
				"CREATE TABLE a (b INT); -- adds\nDELETE FROM op;", "/* x */ DROP TABLE op;", "INSERT INTO op SELECT * FROM op;",
				"WITH x AS (SELECT 1) DELETE FROM op;", "DO $$ BEGIN DROP TABLE op END $$;",
				"CREATE TRIGGER t BEFORE INSERT ON op EXECUTE FUNCTION f();",
				// one column's default doesn't help the other
				"ALTER TABLE op ADD a INT NOT NULL, ADD b INT DEFAULT 0;", "ALTER TABLE op ADD a INT, DROP COLUMN args;",
				// older rows, or the older server's next one, may not fit
				"CREATE UNIQUE INDEX u ON network (owner_hash);", "ALTER TABLE network ADD CONSTRAINT u UNIQUE (owner_hash);",
				"ALTER TABLE network ADD UNIQUE (owner_hash);", "ALTER TABLE network ADD COLUMN a INT UNIQUE;",
				"ALTER TABLE network ADD CONSTRAINT c CHECK (owner_hash IS NOT NULL);", "ALTER TABLE network ADD COLUMN a INT CHECK (a > 0);",
				"ALTER TABLE network ADD COLUMN a INT PRIMARY KEY;",
				// an older server could no longer remove the network
				"CREATE TABLE a (network_id TEXT REFERENCES network (id));", "CREATE TABLE a (network_id TEXT REFERENCES network);",
				"CREATE TABLE a (b TEXT REFERENCES network (id) ON DELETE CASCADE, c TEXT REFERENCES op (id));",
				"ALTER TABLE network ADD COLUMN copied_from TEXT REFERENCES network (id);", "CREATE TABLE a (b INT) INHERITS (network);",
				// what looks like a comment inside a text, and like a text inside a comment
				"ALTER TABLE network ADD COLUMN a TEXT DEFAULT '--'; DROP TABLE op;",
				"ALTER TABLE network ADD COLUMN a TEXT DEFAULT '/*';\nDROP TABLE op; -- */", "-- it's new\nDROP TABLE op; -- isn't it")) {
			assertEquals(1, notKnownToAdd(refused).size(), refused);
		}
	}

	@Test
	void whatOnlyAddsIsAccepted() {
		for (String fine : List.of("CREATE TABLE a (b INT NOT NULL UNIQUE CHECK (b > 0));", "ALTER TABLE network ADD COLUMN type TEXT;",
				"ALTER TABLE network ADD COLUMN a TEXT NOT NULL DEFAULT 'x, y; z';", "ALTER TABLE op ADD a INT, ADD COLUMN b NUMERIC(3, 1);",
				"-- DROP TABLE op;\nCREATE INDEX a ON op (author);", "/* DROP TABLE op;\n */ CREATE INDEX a ON op (author) WHERE author IS NOT NULL;",
				"CREATE TABLE a (b TEXT REFERENCES network (id) ON DELETE CASCADE);", "CREATE TABLE a (b TEXT REFERENCES network ON DELETE SET NULL);",
				"ALTER TABLE network ADD COLUMN copied_from TEXT REFERENCES network (id) ON DELETE SET NULL;",
				"CREATE TABLE a (b INT);\nCREATE UNIQUE INDEX i ON a (b);")) {
			assertEquals(List.of(), notKnownToAdd(fine), fine);
		}
	}

	/** The statements of a migration that are not one of the safe forms, without comments and on one line each. */
	private static List<String> notKnownToAdd(String sql) {
		List<String> found = new ArrayList<>();
		Set<String> newTables = new HashSet<>();
		// what a text says doesn't matter
		String plain = TEXT_OR_COMMENT.matcher(sql).replaceAll(match -> match.group(1) == null ? " " : "''");
		for (String part : plain.split(";")) {
			String statement = part.strip().replaceAll("\\s+", " ");
			if (!statement.isEmpty() && !onlyAdds(statement.toUpperCase(Locale.ROOT), newTables)) {
				found.add(statement);
			}
		}
		return found;
	}

	private static boolean onlyAdds(String statement, Set<String> newTables) {
		Matcher table = NEW_TABLE.matcher(statement);
		if (table.matches()) {
			newTables.add(table.group(1));
			return !HOLDS_A_ROW.matcher(statement).find() && !statement.contains(" INHERITS ");
		}
		Matcher index = INDEX.matcher(statement);
		if (index.matches()) {
			return index.group(1) == null || newTables.contains(index.group(2));
		}
		Matcher alter = ALTER.matcher(statement);
		return alter.matches() && actions(alter.group(1)).stream().allMatch(MigrationsOnlyAddTest::addsAColumnThatMayBeLeftOut);
	}

	/** An older server inserts rows without the new column, and more than one of them. */
	private static boolean addsAColumnThatMayBeLeftOut(String action) {
		Matcher column = NEW_COLUMN.matcher(action);
		return column.matches() && !HOLDS_A_ROW.matcher(action).find() && !column.group(1).matches(".*\\b(CHECK|UNIQUE|PRIMARY KEY|GENERATED)\\b.*")
				&& (!column.group(1).contains("NOT NULL") || column.group(1).matches(".*\\bDEFAULT\\b.*"));
	}

	/** The actions of an ALTER TABLE: the parts between commas that are not inside brackets. */
	private static List<String> actions(String text) {
		List<String> parts = new ArrayList<>();
		int depth = 0;
		int start = 0;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			depth += c == '(' ? 1 : c == ')' ? -1 : 0;
			if (c == ',' && depth == 0) {
				parts.add(text.substring(start, i).strip());
				start = i + 1;
			}
		}
		parts.add(text.substring(start).strip());
		return parts;
	}
}
