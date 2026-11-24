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
import java.util.logging.Logger;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.DefaultDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SensorData;
import programmingtheiot.data.SystemPerformanceData;
import programmingtheiot.gda.app.DeviceDataManager;
import programmingtheiot.gda.connection.CloudClientConnector;

/**
 * Integration tests for CloudClientConnector against the cloud service
 * set in [Cloud.GatewayService] (Ubidots for this lab). They need the
 * credential and certificate files, which are not in the repository,
 * and they use the cloud service's message quota, so CI does not run them.
 * <p>
 * Test 1 and Test 2 follow PIOT-GDA-11-004. Test 2 also needs the cloud
 * event: tempsensor above 20 sets ledactuator to 1, and back to normal
 * sets it to 0.
 */
public class CloudClientConnectorTest
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(CloudClientConnectorTest.class.getName());
	
	// the publish queue sends one message per second
	private static final long QUEUE_DRAIN_WAIT_MILLIS = 20000L;
	
	// the cloud event, the cloud's MQTT push and the GDA together
	private static final long LED_EVENT_WAIT_SECONDS = 120L;
	
	
	// member var's
	
	private CloudClientConnector cloudClient = null;
	
	
	// test setup methods
	
	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception
	{
		this.cloudClient = new CloudClientConnector();
	}
	
	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception
	{
		if (this.cloudClient.isConnected()) {
			this.cloudClient.disconnectClient();
		}
	}
	
	// test methods
	
	/**
	 * Connect and disconnect. connectClient() waits for the broker, so
	 * the session is up when it returns.
	 */
	@Test
	public void testCloudClientConnectAndDisconnect()
	{
		this.cloudClient.setDataMessageListener(new DefaultDataMessageListener());
		
		assertTrue(this.cloudClient.connectClient());
		assertTrue(this.cloudClient.isConnected());
		
		sleep(5000L);
		
		assertTrue(this.cloudClient.disconnectClient());
		
		_Logger.info("Test complete.");
	}
	
	/**
	 * Test 1: publish a SensorData reading and system performance data.
	 * The publish queue must empty, which means each message was handed
	 * to the MQTT client. Check the cloud service for the values
	 * (constraineddevice/sensormsg-tempsensor, systemperfmsg-cpuutil,
	 * systemperfmsg-memutil).
	 */
	@Test
	public void testPublishAndSubscribe()
	{
		this.cloudClient.setDataMessageListener(new DefaultDataMessageListener());
		
		assertTrue(this.cloudClient.connectClient());
		
		SensorData sensorData = new SensorData();
		sensorData.setName(ConfigConst.TEMP_SENSOR_NAME);
		sensorData.setValue(18.5f);
		
		SystemPerformanceData sysPerfData = new SystemPerformanceData();
		sysPerfData.setCpuUtilization(34.7f);
		sysPerfData.setMemoryUtilization(39.8f);
		
		assertTrue(this.cloudClient.subscribeToCloudEvents(ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE));
		
		assertTrue(this.cloudClient.sendEdgeDataToCloud(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, sensorData));
		assertTrue(this.cloudClient.sendEdgeDataToCloud(ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, sysPerfData));
		
		assertTrue(waitForEmptyQueue());
		
		assertTrue(this.cloudClient.unsubscribeFromCloudEvents(ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE));
		assertTrue(this.cloudClient.disconnectClient());
	}
	
	/**
	 * Test 2: publish a temperature above the event threshold, wait for
	 * the cloud's LED ON command, then publish a normal temperature and
	 * wait for OFF. Both must arrive as ActuatorData commands for the CDA.
	 */
	@Test
	public void testLedEnablementFromCloud()
	{
		final CountDownLatch onLatch  = new CountDownLatch(1);
		final CountDownLatch offLatch = new CountDownLatch(1);
		
		this.cloudClient.setDataMessageListener(new DefaultDataMessageListener()
		{
			@Override
			public boolean handleIncomingMessage(ResourceNameEnum resourceName, String msg)
			{
				ActuatorData data = DataUtil.getInstance().jsonToActuatorData(msg);
				
				_Logger.info("LED command from the cloud: " + data.getCommand());
				
				if (data.getCommand() == ConfigConst.ON_COMMAND) {
					onLatch.countDown();
				} else if (data.getCommand() == ConfigConst.OFF_COMMAND) {
					offLatch.countDown();
				}
				
				return true;
			}
		});
		
		assertTrue(this.cloudClient.connectClient());
		
		// let onConnect() create the LED variable and subscribe
		assertTrue(waitForEmptyQueue());
		
		SensorData sensorData = new SensorData();
		sensorData.setName(ConfigConst.TEMP_SENSOR_NAME);
		
		sensorData.setValue(25.0f);
		assertTrue(this.cloudClient.sendEdgeDataToCloud(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, sensorData));
		
		assertTrue("No LED ON command from the cloud", await(onLatch));
		
		sensorData.setValue(15.0f);
		assertTrue(this.cloudClient.sendEdgeDataToCloud(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, sensorData));
		
		assertTrue("No LED OFF command from the cloud", await(offLatch));
		
		assertTrue(this.cloudClient.disconnectClient());
	}
	
	/**
	 * Runs DeviceDataManager with the committed config for a minute. With
	 * enableCloudClient = True this covers the DDM to cloud wiring.
	 */
	@Test
	public void testIntegratedCloudClientConnectAndDisconnect()
	{
		DeviceDataManager ddm = new DeviceDataManager();
		ddm.startManager();
		
		sleep(60000L);
		
		ddm.stopManager();
		
		_Logger.info("Test complete.");
	}
	
	
	// private methods
	
	private boolean waitForEmptyQueue()
	{
		long deadline = System.currentTimeMillis() + QUEUE_DRAIN_WAIT_MILLIS;
		
		while (this.cloudClient.getQueuedMessageCount() > 0 && System.currentTimeMillis() < deadline) {
			sleep(250L);
		}
		
		return (this.cloudClient.getQueuedMessageCount() == 0);
	}
	
	private static boolean await(CountDownLatch latch)
	{
		try {
			return latch.await(LED_EVENT_WAIT_SECONDS, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}
	
	private static void sleep(long millis)
	{
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
	
}
