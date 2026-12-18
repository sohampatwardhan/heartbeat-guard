#####
# 
# This class is part of the Programming the Internet of Things
# project, and is available via the MIT License, which can be
# found in the LICENSE file at the top level of this repository.
# 
# Copyright (c) 2020 - 2025 by Andrew D. King
# 

import logging
import threading
import unittest

from time import sleep

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.cda.connection.MqttClientConnector import MqttClientConnector
from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum
from programmingtheiot.common.DefaultDataMessageListener import DefaultDataMessageListener
from programmingtheiot.data.ActuatorData import ActuatorData
from programmingtheiot.data.SensorData import SensorData
from programmingtheiot.data.DataUtil import DataUtil

class RecordingDataMessageListener(DefaultDataMessageListener):
	"""
	Records the actuator command callback, so a test can assert that a
	published command was received by the connector's subscriber.

	"""

	def __init__(self):
		super().__init__()

		self.actuatorCmdEvent = threading.Event()

	def handleActuatorCommandMessage(self, data: ActuatorData):
		"""
		Records that an actuator command arrived, then logs it the same
		way DefaultDataMessageListener does.

		@param data The ActuatorData command.
		@return bool True, from the default listener.
		"""
		self.actuatorCmdEvent.set()

		return super().handleActuatorCommandMessage(data)

class MqttClientConnectorTest(unittest.TestCase):
	"""
	This test case class contains very basic unit tests for
	MqttClientConnector. It should not be considered complete,
	but serve as a starting point for the student implementing
	additional functionality within their Programming the IoT
	environment.
	"""
	
	@classmethod
	def setUpClass(self):
		logging.basicConfig(format = '%(asctime)s:%(module)s:%(levelname)s:%(message)s', level = logging.DEBUG)
		logging.info("Testing MqttClientConnector class...")
		
		self.cfg = ConfigUtil()
		# use a clientID distinct from the CDA's (its deviceLocationID), so this
		# test can run while the CDA is connected to the same broker
		self.mcc = MqttClientConnector(clientID = 'CDAMqttClientConnectorTest001')
		
	def setUp(self):
		pass

	def tearDown(self):
		pass

	#@unittest.skip("Ignore for now.")
	def testConnectAndDisconnect(self):
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)
		
		self.mcc.connectClient()
		
		sleep(delay + 5)
		
		self.mcc.disconnectClient()

	#@unittest.skip("Ignore for now.")
	def testConnectAndCDAManagementStatusPubSub(self):
		qos = 1
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)
		
		self.mcc.connectClient()
		self.mcc.subscribeToTopic(resource = ResourceNameEnum.CDA_MGMT_STATUS_MSG_RESOURCE, qos = qos)
		sleep(5)
		
		self.mcc.publishMessage(resource = ResourceNameEnum.CDA_MGMT_STATUS_MSG_RESOURCE, msg = "TEST: This is the CDA message payload.", qos = qos)
		sleep(5)
		
		self.mcc.unsubscribeFromTopic(resource = ResourceNameEnum.CDA_MGMT_STATUS_MSG_RESOURCE)
		sleep(5)
		
		sleep(delay)
		
		self.mcc.disconnectClient()

	def testNewActuatorCmdPubSub(self):
		"""
		Publishes an actuator command and checks that the connector's own
		subscription delivers it to the listener. Needs a broker on
		localhost:1883 with TLS left off.
		"""
		qos = 1

		# long enough for the broker to deliver the command; the keep-alive
		# value is what the exercise card uses as this timeout
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)

		actuatorData = ActuatorData()
		payload = DataUtil().actuatorDataToJson(actuatorData)

		listener = RecordingDataMessageListener()

		self.mcc.setDataMessageListener(listener)
		self.assertTrue(self.mcc.connectClient())

		sleep(5)

		self.assertTrue(self.mcc.publishMessage(resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, msg = payload, qos = qos))

		self.assertTrue(listener.actuatorCmdEvent.wait(timeout = delay), "Actuator command not received.")

		self.assertTrue(self.mcc.disconnectClient())
		
	def testDeviceSpecificActuatorCmd(self):
		"""
		Lab Module 12 (PIOT-CDA-12-001): checks that the connector only receives
		commands for its own device. A command on another device's topic
		(PIOT/cda002/ActuatorCmd) must be ignored, a command on this device's
		topic (PIOT/<deviceLocationID>/ActuatorCmd) must arrive, and publishing
		must be refused when the device ID contains the '+' wildcard. Needs a
		broker on localhost:1883 with TLS left off.
		"""
		qos = 1
		otherDeviceTopic = 'PIOT/cda002/ActuatorCmd'

		listener = RecordingDataMessageListener()
		self.mcc.setDataMessageListener(listener)

		self.assertTrue(self.mcc.connectClient())
		sleep(5)

		# 1. A command for another device. publishMessage() always uses this
		# device's ID, so publish to the other topic with the Paho client directly,
		# the way the GDA would for a second CDA.
		otherCmd = ActuatorData()
		otherCmd.setLocationID('cda002')
		self.mcc.mqttClient.publish(topic = otherDeviceTopic, payload = DataUtil().actuatorDataToJson(otherCmd), qos = qos)

		self.assertFalse(listener.actuatorCmdEvent.wait(timeout = 5), "Received a command meant for another device.")

		# 2. A command for this device, on PIOT/<deviceLocationID>/ActuatorCmd.
		ownCmd = ActuatorData()
		ownCmd.setLocationID(self.mcc.deviceLocationID)
		self.assertTrue(self.mcc.publishMessage(resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, msg = DataUtil().actuatorDataToJson(ownCmd), qos = qos))

		self.assertTrue(listener.actuatorCmdEvent.wait(timeout = 10), "This device's command was not received.")

		# 3. A device ID with a wildcard can't name a single topic, so publishing is refused.
		deviceID = self.mcc.deviceLocationID
		try:
			self.mcc.deviceLocationID = 'cda+'
			self.assertFalse(self.mcc.publishMessage(resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, msg = "{}", qos = qos))
		finally:
			self.mcc.deviceLocationID = deviceID

		self.assertTrue(self.mcc.disconnectClient())

	@unittest.skip("Ignore for now.")
	def testActuatorCmdPubSub(self):
		qos = 0
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)
		
		actuatorData = ActuatorData()
		actuatorData.setCommand(7)
		
		self.mcc.setDataMessageListener(DefaultDataMessageListener())
		
		payload = DataUtil().actuatorDataToJson(actuatorData)
		
		self.mcc.connectClient()
		
		sleep(5)
				
		self.mcc.publishMessage(resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, msg = payload, qos = qos)
		
		sleep(delay + 5)
		
		self.mcc.disconnectClient()

	@unittest.skip("Ignore for now.")
	def testSensorMsgPub(self):
		qos = 0
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)
		
		sensorData = SensorData()
		sensorData.setValue(22.0)
		
		self.mcc.setDataMessageListener(DefaultDataMessageListener())
		
		payload = DataUtil().sensorDataToJson(sensorData)
		
		self.mcc.connectClient()
		
		sleep(5)
				
		self.mcc.publishMessage(resource = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, msg = payload, qos = qos)
		
		sleep(delay + 5)
		
		self.mcc.disconnectClient()

	@unittest.skip("Ignore for now.")
	def testCDAManagementStatusSubscribe(self):
		qos = 1
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)
		
		self.mcc.connectClient()
		self.mcc.subscribeToTopic(resource = ResourceNameEnum.CDA_MGMT_STATUS_CMD_RESOURCE, qos = qos)
		
		sleep(delay)
		
		self.mcc.disconnectClient()

	@unittest.skip("Ignore for now.")
	def testCDAActuatorCmdSubscribe(self):
		qos = 1
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)
		
		self.mcc.connectClient()
		self.mcc.subscribeToTopic(resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, qos = qos)
		
		sleep(300)
		
		self.mcc.disconnectClient()

	@unittest.skip("Ignore for now.")
	def testCDAManagementStatusPublish(self):
		"""
		Uncomment this test when integration between the GDA and CDA using MQTT.
		
		"""
		qos = 1
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)
		
		self.mcc.connectClient()
		self.mcc.publishMessage(resource = ResourceNameEnum.CDA_MGMT_STATUS_MSG_RESOURCE, msg = "TEST: This is the CDA message payload.", qos = qos)
		
		sleep(delay)
		
		self.mcc.disconnectClient()

if __name__ == "__main__":
	unittest.main()
	