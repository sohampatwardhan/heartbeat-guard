/**
 * This class is part of the Programming the Internet of Things
 * project, and is available via the MIT License, which can be
 * found in the LICENSE file at the top level of this repository.
 */

package programmingtheiot.unit.connection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.junit.Test;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SensorData;
import programmingtheiot.data.SystemPerformanceData;
import programmingtheiot.gda.connection.CloudClientConnector;

/**
 * Checks that a cloud LED message sets {@code command} before it is
 * forwarded. The listener is private, so the test constructs it directly.
 * No broker is involved.
 */
public class LedEnablementMessageListenerTest
{
	/**
	 * A payload whose value is ON and whose command is still the default
	 * OFF must be forwarded with command set to ON. A value of -1 is the
	 * topic-provisioning publish and must not be forwarded.
	 */
	@Test
	public void testLedMessageSetsCommandFromValue() throws Exception
	{
		final String[] forwarded = new String[1];
		
		IDataMessageListener listener = new IDataMessageListener()
		{
			@Override
			public boolean handleActuatorCommandResponse(ResourceNameEnum resourceName, ActuatorData data)
			{
				return false;
			}
			
			@Override
			public boolean handleActuatorCommandRequest(ResourceNameEnum resourceName, ActuatorData data)
			{
				return false;
			}
			
			@Override
			public boolean handleIncomingMessage(ResourceNameEnum resourceName, String msg)
			{
				forwarded[0] = msg;
				return true;
			}
			
			@Override
			public boolean handleSensorMessage(ResourceNameEnum resourceName, SensorData data)
			{
				return false;
			}
			
			@Override
			public boolean handleSystemPerformanceMessage(
				ResourceNameEnum resourceName, SystemPerformanceData data)
			{
				return false;
			}
			
			@Override
			public void setActuatorDataListener(String name, programmingtheiot.common.IActuatorDataListener listener)
			{
			}
		};
		
		CloudClientConnector connector = new CloudClientConnector();
		
		Class<?> handlerClass =
			Class.forName(
				"programmingtheiot.gda.connection.CloudClientConnector$LedEnablementMessageListener");
		Constructor<?> ctor =
			handlerClass.getDeclaredConstructor(CloudClientConnector.class, IDataMessageListener.class);
		ctor.setAccessible(true);
		Object handler = ctor.newInstance(connector, listener);
		
		ActuatorData incoming = new ActuatorData();
		incoming.setValue(ConfigConst.ON_COMMAND);
		
		String json = DataUtil.getInstance().actuatorDataToJson(incoming);
		ActuatorData parsed = DataUtil.getInstance().jsonToActuatorData(json);
		assertEquals(ConfigConst.OFF_COMMAND, parsed.getCommand());
		
		Method arrived =
			handlerClass.getDeclaredMethod("messageArrived", String.class, MqttMessage.class);
		arrived.setAccessible(true);
		
		MqttMessage message = new MqttMessage(json.getBytes(StandardCharsets.UTF_8));
		arrived.invoke(handler, "led", message);
		
		ActuatorData forwardedData = DataUtil.getInstance().jsonToActuatorData(forwarded[0]);
		assertEquals(ConfigConst.ON_COMMAND, forwardedData.getCommand());
		assertEquals(ConfigConst.LED_ACTUATOR_NAME, forwardedData.getName());
		
		String expectedLocation =
			ConfigUtil.getInstance().getProperty(
				ConfigConst.CONSTRAINED_DEVICE,
				ConfigConst.DEVICE_LOCATION_ID_KEY,
				ConfigConst.DEFAULT_CONSTRAINED_DEVICE_LOCATION_ID);
		assertEquals(expectedLocation, forwardedData.getLocationID());
		assertEquals(ConfigConst.DEFAULT_CONSTRAINED_DEVICE_LOCATION_ID, forwardedData.getLocationID());
		
		forwarded[0] = null;
		ActuatorData ignored = new ActuatorData();
		ignored.setValue(-1.0f);
		MqttMessage provisioning =
			new MqttMessage(
				DataUtil.getInstance().actuatorDataToJson(ignored).getBytes(StandardCharsets.UTF_8));
		arrived.invoke(handler, "led", provisioning);
		
		assertNull(forwarded[0]);
	}
	
}
