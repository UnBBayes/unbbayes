package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import unbbayes.web.auth.Caller;
import unbbayes.web.editing.OpenEditors.Refusal;

/** How open editors are counted (#3592); with real sockets in {@code ClassroomTest}. */
class OpenEditorsTest {

	@Test
	void aPersonIsCountedWhereverTheyAreAndAnAddressForAllItsPeople() {
		OpenEditors editors = new OpenEditors(2, 3, 10);
		OpenEditors.Place first = editors.open("ana", "school").place();
		assertNotNull(editors.open("ana", "home").place());
		assertEquals(Refusal.PERSON, editors.open("ana", "cafe").refusal());
		assertNotNull(editors.open("bia", "school").place());
		assertNotNull(editors.open(null, "school").place());
		assertEquals(Refusal.ADDRESS, editors.open("caio", "school").refusal());
		assertEquals(Refusal.ADDRESS, editors.open(null, "school").refusal());

		first.free();
		first.free(); // the second time changes nothing
		assertNotNull(editors.open("caio", "school").place());
		assertEquals(Refusal.ADDRESS, editors.open("davi", "school").refusal());
	}

	@Test
	void aRefusedEditorTakesNoPlace() {
		OpenEditors editors = new OpenEditors(1, 1, 10);
		OpenEditors.Place place = editors.open("ana", "school").place();
		assertEquals(Refusal.ADDRESS, editors.open("bia", "school").refusal());
		assertNotNull(editors.open("bia", "home").place());
		assertEquals(Refusal.PERSON, editors.open("bia", "cafe").refusal());
		place.free();
		assertEquals(3, editors.size(), "bia, her home and the count of all; nothing is kept of those who left or were refused");
	}

	@Test
	void theWholeServerHasALimitToo() {
		OpenEditors editors = new OpenEditors(2, 2, 3);
		OpenEditors.Place place = editors.open("ana", "school").place();
		assertNotNull(editors.open("bia", "school").place());
		assertNotNull(editors.open("caio", "home").place());
		assertEquals(Refusal.ADDRESS, editors.open("davi", "school").refusal(), "the nearer limit is the one to name");
		assertEquals(Refusal.SERVER, editors.open("davi", "cafe").refusal());
		assertEquals(6, editors.size(), "three people, two addresses, the count of all; nothing of davi");
		place.free();
		assertNotNull(editors.open("davi", "cafe").place());
	}

	@Test
	void whoHasNothingOfTheirOwnIsCountedByAddressOnly() {
		assertNull(OpenEditors.personOf(Caller.anonymous("192.0.2.1")));
	}
}
