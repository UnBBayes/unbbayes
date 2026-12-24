package unbbayes.web.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * A migration only adds (#3303): a preview runs it on the live database while the version before still serves people from it, and
 * a rollback goes back to that version. Removing or renaming takes two releases: see "A migration only adds" in
 * docs/developer/web-hosting.md, which also says what to do when this test is in the way. It reads the SQL and needs no Docker;
 * tools/web/migration_trial.py runs both versions for real.
 */
class MigrationsOnlyAddTest {

	/** What an older server may not survive, or what changes rows that it wrote. */
	private static final List<Pattern> NOT_ADDING = List.of(
			Pattern.compile("^(DROP|TRUNCATE|DELETE|UPDATE)\\b"),
			Pattern.compile("^ALTER\\b.*\\b(DROP|RENAME|TYPE|SET NOT NULL|SET SCHEMA)\\b"),
			// a row that an older server inserts has no value for the new column
			Pattern.compile("^ALTER TABLE\\b.*\\bADD (COLUMN )?(?!CONSTRAINT\\b)(?!.*\\bDEFAULT\\b).*\\bNOT NULL\\b"));

	@Test
	void everyMigrationOnlyAdds() throws IOException {
		Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/V*.sql");
		assertFalse(files.length < 9, "found only " + files.length + " migrations");
		List<String> found = new ArrayList<>();
		for (Resource file : files) {
			for (String statement : notAdding(file.getContentAsString(StandardCharsets.UTF_8))) {
				found.add(file.getFilename() + ": " + statement);
			}
		}
		assertEquals(List.of(), found, "a migration only adds, because the version that is live must work on the new schema");
	}

	@Test
	void whatWouldBreakAnOlderServerIsFound() {
		for (String broken : List.of("DROP TABLE op;", "ALTER TABLE network DROP COLUMN owner_hash;", "alter table network rename to net;",
				"ALTER TABLE op ALTER COLUMN version TYPE INT;", "ALTER TABLE op ALTER COLUMN args SET NOT NULL;",
				"ALTER TABLE network ADD COLUMN state TEXT\n\tNOT NULL;", "UPDATE network SET owner_hash = NULL;",
				"CREATE TABLE a (b INT); -- adds\nDELETE FROM op;")) {
			assertEquals(1, notAdding(broken).size(), broken);
		}
		for (String fine : List.of("CREATE TABLE a (b INT NOT NULL);", "ALTER TABLE network ADD COLUMN state TEXT NOT NULL DEFAULT 'legacy';",
				"ALTER TABLE network ADD COLUMN restored_at TIMESTAMPTZ;", "-- DROP TABLE op;\nCREATE INDEX a ON op (author);",
				"CREATE TABLE a (b TEXT REFERENCES network (id) ON DELETE CASCADE);",
				"ALTER TABLE network ADD CONSTRAINT c CHECK (state <> 'private' OR owner_user_id IS NOT NULL);")) {
			assertEquals(List.of(), notAdding(fine), fine);
		}
	}

	/** The statements of a migration that do more than add, without comments and on one line each. */
	private static List<String> notAdding(String sql) {
		List<String> found = new ArrayList<>();
		for (String part : sql.replaceAll("--[^\n]*", " ").split(";")) {
			String statement = part.strip().replaceAll("\\s+", " ");
			String upper = statement.toUpperCase(Locale.ROOT);
			if (NOT_ADDING.stream().anyMatch(p -> p.matcher(upper).find())) {
				found.add(statement);
			}
		}
		return found;
	}
}
