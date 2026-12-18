/**
 * 
 * This class is part of the Programming the Internet of Things
 * project, and is available via the MIT License, which can be
 * found in the LICENSE file at the top level of this repository.
 * 
 * Copyright (c) 2020 - 2025 by Andrew D. King
 */ 

package programmingtheiot.integration.connection;

import static org.junit.Assert.*;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.DefaultDataMessageListener;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SensorData;
import programmingtheiot.data.SystemPerformanceData;
import programmingtheiot.gda.connection.*;

/**
 * This test case class contains very basic integration tests for
 * MqttClientConnector. It should not be considered complete,
 * but serve as a starting point for the student implementing
 * additional functionality within their Programming the IoT
 * environment.
 * 
 * IMPORTANT NOTE: This test expects MqttClientConnector to be
 * configured using the synchronous MqttClient.
 * 
 */
public class MqttClientConnectorTest
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(MqttClientConnectorTest.class.getName());
	
	
	// member var's
	
	// TODO: make sure MqttClientConnector is configured to
	// use the synchronous MqttClient
	private MqttClientConnector mqttClient = null;
	
	
	// test setup methods
	
	/**
	 * Creates the MqttClientConnector with its own client ID, so the test
	 * can run alongside the GDA.
	 *
	 * @throws java.lang.Exception If the setup fails.
	 */
	@Before
	public void setUp() throws Exception
	{
		// false keeps the synchronous client this test waits on.
		// The no-arg constructor follows useAsyncClient in the config file.
		this.mqttClient = new MqttClientConnector((String) null, false);

		// use a client ID distinct from a running GDA's, or the broker
		// will keep disconnecting one of the two clients
		this.mqttClient.setClientID("GDAMqttClientConnectorTest001");
	}
	
	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception
	{
	}
	
	// test methods
	
	/**
	 * Test method for {@link programmingtheiot.gda.connection.MqttClientConnector#connectClient()}.
	 */
	@Test
	public void testConnectAndDisconnect()
	{
		int delay = ConfigUtil.getInstance().getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE);
		
		assertTrue(this.mqttClient.connectClient());
		assertFalse(this.mqttClient.connectClient());
		
		try {
			Thread.sleep(delay * 1000 + 5000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.disconnectClient());
		assertFalse(this.mqttClient.disconnectClient());
	}
	
	/**
	 * Test method for {@link programmingtheiot.gda.connection.MqttClientConnector#publishMessage(programmingtheiot.common.ResourceNameEnum, java.lang.String, int)}.
	 */
	@Test
	public void testPublishAndSubscribe()
	{
		int qos = 0;
		int delay = ConfigUtil.getInstance().getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE);
		
		assertTrue(this.mqttClient.connectClient());
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, qos));
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE, qos));
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, qos));
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, qos));
		
		try {
			Thread.sleep(5000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, "TEST: This is the GDA message payload 1.", qos));
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, "TEST: This is the GDA message payload 2.", qos));
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, "TEST: This is the GDA message payload 3.", qos));
		
		try {
			Thread.sleep(25000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE));
		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE));
		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE));
		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE));

		try {
			Thread.sleep(5000);
		} catch (Exception e) {
			// ignore
		}

		try {
			Thread.sleep(delay * 1000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.disconnectClient());
	}
	
	/**
	 * Test method for {@link programmingtheiot.gda.connection.MqttClientConnector#publishMessage(programmingtheiot.common.ResourceNameEnum, java.lang.String, int)}.
	 */
	@Test
	public void testPublishAndSubscribeTwoClients()
	{
		int qos = 0;
		
		IDataMessageListener listener = new MqttPublishDataMessageListener(ResourceNameEnum.GDA_MGMT_STATUS_CMD_RESOURCE, true);
		
		this.mqttClient.setDataMessageListener(listener);
		
		assertTrue(this.mqttClient.connectClient());
		
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, qos));
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.GDA_MGMT_STATUS_CMD_RESOURCE, 0));
		
		try {
			Thread.sleep(5000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, "TEST: This is the GDA message payload 1.", qos));
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, "TEST: This is the GDA message payload 2.", qos));
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, "TEST: This is the GDA message payload 3.", qos));
		
		try {
			Thread.sleep(5000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE));
		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.GDA_MGMT_STATUS_CMD_RESOURCE));

		try {
			Thread.sleep(5000);
		} catch (Exception e) {
			// ignore
		}

		assertTrue(this.mqttClient.disconnectClient());
	}
	
	/**
	 * Test method for {@link programmingtheiot.gda.connection.MqttClientConnector#publishMessage(programmingtheiot.common.ResourceNameEnum, java.lang.String, int)}.
	 */
	@Test
	public void testIntegrateWithCdaPublishCdaCmdTopic()
	{
		int qos = 1;
		
		assertTrue(this.mqttClient.connectClient());
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.CDA_MGMT_STATUS_CMD_RESOURCE, "TEST: This is the CDA command payload.", qos));
		
		try {
			Thread.sleep(60000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.disconnectClient());
	}
	
	/**
	 * Test method for {@link programmingtheiot.gda.connection.MqttClientConnector#publishMessage(programmingtheiot.common.ResourceNameEnum, java.lang.String, int)}.
	 */
	@Test
	public void testIntegrateWithCdaSubscribeCdaMgmtTopic()
	{
		int qos = 1;
		int delay = ConfigUtil.getInstance().getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE);
		
		assertTrue(this.mqttClient.connectClient());
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.CDA_MGMT_STATUS_MSG_RESOURCE, qos));
		
		try {
			Thread.sleep(delay * 1000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.CDA_MGMT_STATUS_MSG_RESOURCE));
		
		try {
			Thread.sleep(5000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.disconnectClient());
	}
	
	/**
	 * Publishes an actuator response on the CDA response topic and relies on
	 * the subscription made when the client connects. The listener logs the
	 * value. Needs a broker on the configured MQTT port, without TLS.
	 */
	@Test
	public void testActuatorCommandResponseSubscription()
	{
		int qos = 0;
		
		assertTrue(this.mqttClient.connectClient());
		
		try {
			Thread.sleep(2000);
		} catch (Exception e) {
			// ignore
		}
		
		ActuatorData ad = new ActuatorData();
		ad.setValue((float) 12.3);
		ad.setAsResponse();
		
		String adJson = DataUtil.getInstance().actuatorDataToJson(ad);
		
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE, adJson, qos));
		
		try {
			Thread.sleep(2000);
		} catch (Exception e) {
			// ignore
		}
		
		assertTrue(this.mqttClient.disconnectClient());
		
		try {
			Thread.sleep(2000);
		} catch (Exception e) {
			// ignore
		}
	}
	
	/**
	 * Lab Module 12 (PIOT-GDA-12-001): a CDA publishes its actuator response on
	 * its own topic, PIOT/constraineddevice001/ActuatorResponse. The GDA's
	 * wildcard subscription (PIOT/+/ActuatorResponse) must receive it, and
	 * publishing with '+' as the device ID must be refused. Needs a broker on
	 * the configured MQTT port, without TLS.
	 *
	 * @throws Exception If the wait is interrupted.
	 */
	@Test
	public void testDeviceSpecificActuatorResponse() throws Exception
	{
		final String deviceID = "constraineddevice001";
		final CountDownLatch received = new CountDownLatch(1);
		
		// count the response when it reaches the listener from the wildcard subscription
		this.mqttClient.setDataMessageListener(new DefaultDataMessageListener()
		{
			@Override
			public boolean handleActuatorCommandResponse(ResourceNameEnum resourceName, ActuatorData data)
			{
				if (deviceID.equals(data.getLocationID())) {
					received.countDown();
				}
				
				return true;
			}
		});
		
		assertTrue(this.mqttClient.connectClient());
		
		// a second client stands in for the CDA
		MqttClientConnector cda = new MqttClientConnector((String) null, false);
		cda.setClientID("GDAMqttDeviceResponsePub001");
		assertTrue(cda.connectClient());
		
		ActuatorData response = new ActuatorData();
		response.setLocationID(deviceID);
		response.setAsResponse();
		
		String json = DataUtil.getInstance().actuatorDataToJson(response);
		
		assertTrue(cda.publishMessage(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE, deviceID, json, 1));
		
		assertTrue(
			"The wildcard subscription did not receive the device-specific response.",
			received.await(10, TimeUnit.SECONDS));
		
		// MQTT doesn't allow wildcards in a publish topic
		assertFalse(cda.publishMessage(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE, "+", json, 1));

		assertTrue(cda.disconnectClient());
		assertTrue(this.mqttClient.disconnectClient());
	}

	/**
	 * Lab Module 12 (PIOT-GDA-12-001): a response whose payload names a
	 * different device than its topic must be ignored, so one device can't
	 * answer for another. Both responses go to the same topic from the same
	 * client, so they arrive in order: once the matching one reaches the
	 * listener, the mismatched one has already been checked. Needs a broker on
	 * the configured MQTT port, without TLS.
	 *
	 * @throws Exception If the wait is interrupted.
	 */
	@Test
	public void testMismatchedResponseLocationIsIgnored() throws Exception
	{
		final String topicDeviceID = "mismatchdevice001";
		final String payloadDeviceID = "mismatchdevice002";
		final CountDownLatch matched = new CountDownLatch(1);
		final AtomicBoolean mismatchDelivered = new AtomicBoolean(false);

		this.mqttClient.setDataMessageListener(new DefaultDataMessageListener()
		{
			@Override
			public boolean handleActuatorCommandResponse(ResourceNameEnum resourceName, ActuatorData data)
			{
				if (payloadDeviceID.equals(data.getLocationID())) {
					mismatchDelivered.set(true);
				} else if (topicDeviceID.equals(data.getLocationID())) {
					matched.countDown();
				}

				return true;
			}
		});

		assertTrue(this.mqttClient.connectClient());

		// a second client stands in for the CDA
		MqttClientConnector cda = new MqttClientConnector((String) null, false);
		cda.setClientID("GDAMqttMismatchPub001");
		assertTrue(cda.connectClient());

		// 1. the topic names mismatchdevice001, but the payload says mismatchdevice002
		ActuatorData mismatched = new ActuatorData();
		mismatched.setLocationID(payloadDeviceID);
		mismatched.setAsResponse();

		assertTrue(cda.publishMessage(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE,
			topicDeviceID, DataUtil.getInstance().actuatorDataToJson(mismatched), 1));

		// 2. topic and payload agree
		ActuatorData matching = new ActuatorData();
		matching.setLocationID(topicDeviceID);
		matching.setAsResponse();

		assertTrue(cda.publishMessage(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE,
			topicDeviceID, DataUtil.getInstance().actuatorDataToJson(matching), 1));

		assertTrue(
			"The matching response did not reach the listener.",
			matched.await(10, TimeUnit.SECONDS));
		assertFalse(
			"A response whose payload names another device reached the listener.",
			mismatchDelivered.get());

		assertTrue(cda.disconnectClient());
		assertTrue(this.mqttClient.disconnectClient());
	}

	/**
	 * A sensor message that causes the listener to publish must finish.
	 * With the synchronous client, doing that publish on Paho's callback
	 * thread never returns. Needs a broker on the configured MQTT port.
	 */
	@Test
	public void testIncomingMessageCanPublishWithoutDeadlock() throws Exception
	{
		final CountDownLatch published = new CountDownLatch(1);
		
		this.mqttClient.setDataMessageListener(new IDataMessageListener()
		{
			@Override
			public boolean handleActuatorCommandResponse(ResourceNameEnum resourceName, ActuatorData data)
			{
				return true;
			}
			
			@Override
			public boolean handleActuatorCommandRequest(ResourceNameEnum resourceName, ActuatorData data)
			{
				return true;
			}
			
			@Override
			public boolean handleIncomingMessage(ResourceNameEnum resourceName, String msg)
			{
				return true;
			}
			
			@Override
			public boolean handleSensorMessage(ResourceNameEnum resourceName, SensorData data)
			{
				ActuatorData command = new ActuatorData();
				command.setName(ConfigConst.HUMIDIFIER_ACTUATOR_NAME);
				command.setCommand(ConfigConst.ON_COMMAND);
				command.setLocationID(data.getLocationID());
				
				String json = DataUtil.getInstance().actuatorDataToJson(command);
				
				// QoS 1 waits for PUBACK. On the callback thread that wait never ends.
				// Lab 12: send the command to the device that sent the reading.
				boolean sent =
					mqttClient.publishMessage(
						ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, data.getLocationID(), json, 1);
				
				if (sent) {
					published.countDown();
				}
				
				return sent;
			}
			
			@Override
			public boolean handleSystemPerformanceMessage(
				ResourceNameEnum resourceName, SystemPerformanceData data)
			{
				return true;
			}
			
			@Override
			public void setActuatorDataListener(
				String name, programmingtheiot.common.IActuatorDataListener listener)
			{
			}
		});
		
		assertTrue(this.mqttClient.connectClient());
		
		MqttClientConnector publisher = new MqttClientConnector((String) null, false);
		publisher.setClientID("GDAMqttDeadlockPub001");
		assertTrue(publisher.connectClient());
		
		// Lab 12: the GDA drops a reading whose locationID doesn't match the
		// device ID in its topic, so send it on that device's own topic.
		SensorData reading = new SensorData();
		reading.setName("Humidity");
		reading.setValue(20.0f);
		reading.setLocationID("constraineddevice001");
		
		assertTrue(
			publisher.publishMessage(
				ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE,
				reading.getLocationID(),
				DataUtil.getInstance().sensorDataToJson(reading),
				0));
		
		assertTrue(
			"Publish started from an incoming message did not finish.",
			published.await(10, TimeUnit.SECONDS));
		
		assertTrue(publisher.disconnectClient());
		assertTrue(this.mqttClient.disconnectClient());
	}
	
}
