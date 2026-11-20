/**
 * This class is part of the Programming the Internet of Things
 * project, and is available via the MIT License, which can be
 * found in the LICENSE file at the top level of this repository.
 */

package programmingtheiot.unit.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IActuatorDataListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.BaseIotData;
import programmingtheiot.data.SensorData;
import programmingtheiot.gda.app.DeviceDataManager;

/**
 * Checks the Lab 10 humidity rule without a broker. Timestamps are set
 * directly so the 300 second threshold does not require a real wait.
 * The numbers are the ones committed in PiotConfig.props: floor 30,
 * nominal 40, ceiling 50.
 */
public class DeviceDataManagerHumidityTest
{
	/**
	 * Loads the committed PiotConfig.props again. ConfigUtilCustomTest
	 * points the shared ConfigUtil at a test file without the humidity
	 * keys, and Surefire may run that class first in the same JVM.
	 */
	@Before
	public void setUp()
	{
		System.clearProperty(ConfigConst.CONFIG_FILE_KEY);
		ConfigUtil.getInstance().reloadConfig();
	}
	
	/**
	 * ON is sent only after a second low reading past the time threshold.
	 * A later reading above the floor but below nominal must not send OFF.
	 * OFF is sent when the reading reaches nominal.
	 */
	@Test
	public void testHumidifierTurnsOffAtNominalNotAtFloor() throws Exception
	{
		final List<Integer> commands = new ArrayList<>();
		
		DeviceDataManager mgr =
			new DeviceDataManager(false, false, false, false, false);
		
		mgr.setActuatorDataListener("humidity-test", new IActuatorDataListener()
		{
			@Override
			public boolean onActuatorDataUpdate(ActuatorData data)
			{
				commands.add(Integer.valueOf(data.getCommand()));
				return true;
			}
		});
		
		OffsetDateTime start = OffsetDateTime.parse("2026-11-01T12:00:00Z");
		
		send(mgr, start, 40.0f);
		send(mgr, start.plusSeconds(10), 20.0f);
		send(mgr, start.plusSeconds(20), 20.0f);
		
		assertTrue(commands.isEmpty());
		
		send(mgr, start.plusSeconds(400), 20.0f);
		
		assertEquals(1, commands.size());
		assertEquals(ConfigConst.ON_COMMAND, commands.get(0).intValue());
		
		// 31 is above the floor (30) and still below nominal (40)
		send(mgr, start.plusSeconds(410), 31.0f);
		
		assertEquals(1, commands.size());
		
		send(mgr, start.plusSeconds(420), 40.0f);
		
		assertEquals(2, commands.size());
		assertEquals(ConfigConst.OFF_COMMAND, commands.get(1).intValue());
	}
	
	/**
	 * A reading back inside the range resets the timer, so two low
	 * readings 300 seconds apart with a normal one in between send nothing.
	 */
	@Test
	public void testTimerResetsWhenBackInRange() throws Exception
	{
		final List<Integer> commands = new ArrayList<>();
		DeviceDataManager mgr = createManager(commands);

		OffsetDateTime start = OffsetDateTime.parse("2026-11-01T12:00:00Z");

		send(mgr, start, 20.0f);
		send(mgr, start.plusSeconds(10), 35.0f);
		send(mgr, start.plusSeconds(300), 20.0f);

		assertTrue(commands.isEmpty());

		// the timer restarted at 300 s, so ON comes 300 s after that
		send(mgr, start.plusSeconds(600), 20.0f);

		assertEquals(1, commands.size());
		assertEquals(ConfigConst.ON_COMMAND, commands.get(0).intValue());
	}

	/**
	 * Crossing from below the floor to above the ceiling restarts the
	 * timer instead of counting the low time toward an OFF command.
	 */
	@Test
	public void testCrossingToOtherSideRestartsTimer() throws Exception
	{
		final List<Integer> commands = new ArrayList<>();
		DeviceDataManager mgr = createManager(commands);

		OffsetDateTime start = OffsetDateTime.parse("2026-11-01T12:00:00Z");

		send(mgr, start, 20.0f);
		send(mgr, start.plusSeconds(300), 55.0f);

		assertTrue(commands.isEmpty());

		send(mgr, start.plusSeconds(600), 55.0f);

		assertEquals(1, commands.size());
		assertEquals(ConfigConst.OFF_COMMAND, commands.get(0).intValue());
	}

	/**
	 * While the humidifier is ON, a reading above the ceiling sends OFF
	 * straight away instead of starting another 300 second timer.
	 */
	@Test
	public void testOffRightAwayAboveCeilingWhileOn() throws Exception
	{
		final List<Integer> commands = new ArrayList<>();
		DeviceDataManager mgr = createManager(commands);

		OffsetDateTime start = OffsetDateTime.parse("2026-11-01T12:00:00Z");

		send(mgr, start, 20.0f);
		send(mgr, start.plusSeconds(300), 20.0f);

		assertEquals(1, commands.size());

		send(mgr, start.plusSeconds(310), 55.0f);

		assertEquals(2, commands.size());
		assertEquals(ConfigConst.OFF_COMMAND, commands.get(1).intValue());
	}

	private static DeviceDataManager createManager(final List<Integer> commands)
	{
		DeviceDataManager mgr =
			new DeviceDataManager(false, false, false, false, false);

		mgr.setActuatorDataListener("humidity-test", new IActuatorDataListener()
		{
			@Override
			public boolean onActuatorDataUpdate(ActuatorData data)
			{
				commands.add(Integer.valueOf(data.getCommand()));
				return true;
			}
		});

		return mgr;
	}

	private static void send(DeviceDataManager mgr, OffsetDateTime when, float value) throws Exception
	{
		SensorData data = new SensorData();
		data.setName("Humidity");
		data.setTypeID(ConfigConst.HUMIDITY_SENSOR_TYPE);
		data.setValue(value);
		
		Field timeStamp = BaseIotData.class.getDeclaredField("timeStamp");
		timeStamp.setAccessible(true);
		timeStamp.set(data, when.toString());
		
		mgr.handleSensorMessage(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, data);
	}
	
}
