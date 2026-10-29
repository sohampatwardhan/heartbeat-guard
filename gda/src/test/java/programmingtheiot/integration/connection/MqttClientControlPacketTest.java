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

import java.util.logging.Logger;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.*;
import programmingtheiot.gda.connection.*;

/**
 * This test case class contains very basic integration tests for
 * MqttClientControlPacketTest. It should not be considered complete,
 * but serve as a starting point for the student implementing
 * additional functionality within their Programming the IoT
 * environment.
 *
 */
public class MqttClientControlPacketTest
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(MqttClientControlPacketTest.class.getName());
	
	
	// member var's
	
	private MqttClientConnector mqttClient = null;
	
	
	// test setup methods
	
	/**
	 * Creates the MqttClientConnector with its own client ID.
	 *
	 * @throws Exception If the setup fails.
	 */
	@Before
	public void setUp() throws Exception
	{
		this.mqttClient = new MqttClientConnector();

		// use a client ID distinct from a running GDA's
		this.mqttClient.setClientID("GDAMqttClientControlPacketTest001");
	}

	/**
	 * Disconnects the client if a test left it connected.
	 *
	 * @throws Exception If the teardown fails.
	 */
	@After
	public void tearDown() throws Exception
	{
		// make sure a failed assertion doesn't leave the connection open
		if (this.mqttClient.isConnected()) {
			this.mqttClient.disconnectClient();
		}
	}

	// test methods

	/**
	 * CONNECT, CONNACK and DISCONNECT.
	 */
	@Test
	public void testConnectAndDisconnect()
	{
		assertTrue(this.mqttClient.connectClient());

		sleep(2);

		assertTrue(this.mqttClient.disconnectClient());
	}

	/**
	 * PINGREQ and PINGRESP: the client only pings when the connection has
	 * been idle for the keep-alive interval, so stay connected past it.
	 */
	@Test
	public void testServerPing()
	{
		int keepAlive =
			ConfigUtil.getInstance().getInteger(
				ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE);

		assertTrue(this.mqttClient.connectClient());

		sleep(keepAlive + 5);

		assertTrue(this.mqttClient.disconnectClient());
	}

	/**
	 * SUBSCRIBE / SUBACK, UNSUBSCRIBE / UNSUBACK, and PUBLISH with PUBACK
	 * (QoS 1) and PUBREC, PUBREL and PUBCOMP (QoS 2).
	 */
	@Test
	public void testPubSub()
	{
		assertTrue(this.mqttClient.connectClient());

		// a message is delivered at the lower of the publish and subscribe
		// QoS, so subscribe to one topic at QoS 1 and another at QoS 2
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, 1));
		assertTrue(this.mqttClient.subscribeToTopic(ResourceNameEnum.GDA_MGMT_STATUS_CMD_RESOURCE, 2));

		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, "TEST: QoS 1 payload.", 1));
		assertTrue(this.mqttClient.publishMessage(ResourceNameEnum.GDA_MGMT_STATUS_CMD_RESOURCE, "TEST: QoS 2 payload.", 2));

		sleep(5);

		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE));
		assertTrue(this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.GDA_MGMT_STATUS_CMD_RESOURCE));

		assertTrue(this.mqttClient.disconnectClient());
	}


	// private methods

	/**
	 * Sleeps for the given number of seconds, ignoring interruptions.
	 *
	 * @param seconds The number of seconds to sleep.
	 */
	private void sleep(int seconds)
	{
		try {
			Thread.sleep(seconds * 1000L);
		} catch (InterruptedException e) {
			// ignore
		}
	}
	
}
