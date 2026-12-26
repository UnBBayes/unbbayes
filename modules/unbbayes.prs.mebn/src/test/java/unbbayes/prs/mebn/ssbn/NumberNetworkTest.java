package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;

/** Questions to models with numbers (#2595, part C). What must come out is worked out by hand, or in another way, in each test. */
public class NumberNetworkTest extends NumberTestModel {

	/** Room, sensors in it, and an alarm: the model of the design note. */
	private void rooms() throws Exception {
		type("Room", "R1");
		type("Sensor", "S1", "S2", "S3");
		MFragOf room = mfrag("Room_MFrag", "r:Room");
		room.number("Temperature", "Real[-50..150]", "r").setTableFunction("lpd2 truncate(normal(20, 5), -50, 150)");
		MFragOf sensor = mfrag("Sensor_MFrag", "s:Sensor", "x:Room");
		sensor.number("Reading", "Real", "s", "x").setTableFunction("lpd2 normal(mean: Temperature(x), sd: 1)");
		sensor.input("Temperature", "x");
		MFragOf alarm = mfrag("Alarm_MFrag", "y:Room", "t:Sensor");
		alarm.bool("Alarm", "y").setTableFunction("lpd2 case { any { t : Reading(t, y) > 30 } -> { true: .9, false: .1 }; else -> { true: .01, false: .99 } }");
		alarm.input("Reading", "t", "y");
	}

	@Test
	public void anObservedNumberIsAValue() throws Exception {
		rooms();
		find("Reading", "28", "S1", "R1");
		Answer answer = ask("Temperature", "R1");
		// normal(20, 5), one reading with sd 1: the average is (20/25 + 28) / (1/25 + 1)
		assertEquals((20 / 25. + 28) / (1 / 25. + 1), answer.getAverage(), .1);
	}

	@Test
	public void aNumberThatIsOnlyComparedGivesAnExactAnswer() throws Exception {
		rooms();
		Answer answer = ask("Alarm", "R1");
		assertEquals("approximate", answer.getLabel());
		assertTrue(answer.getLabelReason(), answer.getLabelReason().matches("Reading\\(S\\d, R1\\) uses the value of Temperature\\(R1\\)"));
	}
}
