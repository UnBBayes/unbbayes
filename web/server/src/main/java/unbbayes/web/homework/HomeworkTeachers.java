package unbbayes.web.homework;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import unbbayes.web.access.Teachers;

/**
 * The teacher's right to a student's copy (#3892, design docs/design/web-homework.md §10), read from the tie between the
 * copy and its homework: it ends with the tie, so with the list, the teacher's account or a hand-over of the copy.
 */
@Component
@ConditionalOnHomework
class HomeworkTeachers implements Teachers {

	private final JdbcTemplate jdbc;

	HomeworkTeachers(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public boolean teaches(UUID user, String networkId) {
		return jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM homework_copy c JOIN homework h ON h.id = c.homework_id "
				+ "WHERE c.network_id = ? AND h.owner_user_id = ?)", Boolean.class, networkId, user);
	}
}
