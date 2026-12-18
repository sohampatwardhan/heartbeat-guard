#####
# 
# This class is part of the Programming the Internet of Things
# project, and is available via the MIT License, which can be
# found in the LICENSE file at the top level of this repository.
# 
# Copyright (c) 2020 - 2025 by Andrew D. King
# 

import logging
import unittest

from time import sleep

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.cda.app.DeviceDataManager import DeviceDataManager
from programmingtheiot.cda.connection.MqttClientConnector import MqttClientConnector

from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum
from programmingtheiot.data.DataUtil import DataUtil
from programmingtheiot.data.ActuatorData import ActuatorData

class DeviceDataManagerWithMqttClientOnlyTest(unittest.TestCase):
	"""
	This test case class contains very basic integration tests for
	DeviceDataManager. It should not be considered complete,
	but serve as a starting point for the student implementing
	additional functionality within their Programming the IoT
	environment.
	
	NOTE: This test MAY require the sense_emu_gui to be running,
	depending on whether or not the 'enableEmulator' flag is
	True within the ConstraineDevice section of PiotConfig.props.
	If so, it must have access to the underlying libraries that
	support the pisense module. On Windows, one way to do
	this is by installing pisense and sense-emu within the
	Bash on Ubuntu on Windows environment and then execute this
	test case from the command line, as it will likely fail
	if run within an IDE in native Windows.
	
	"""
	
	@classmethod
	def setUpClass(self):
		logging.basicConfig(format = '%(asctime)s:%(module)s:%(levelname)s:%(message)s', level = logging.DEBUG)
		logging.info("Testing DeviceDataManager class...")
		
	def setUp(self):
		pass

	def tearDown(self):
		pass

	#@unittest.skip("Ignore for now.")
	def testStartAndStopManagerWithMqtt(self):
		"""
		NOTE: Be sure to enable MQTT by setting the following flags
		within PiotConfig.props
		enableMqttClient = True
		enableCoapClient = False
		
		"""
		ddMgr = DeviceDataManager()
		ddMgr.startManager()
		
		# use a clientID distinct from the DeviceDataManager's client, which
		# uses the deviceLocationID, or the broker disconnects one of them
		mqttClient = MqttClientConnector(clientID = 'CDADeviceDataManagerMqttOnlyTest001')
		mqttClient.connectClient()
		
		# the DeviceDataManager's client connects in the background and only
		# subscribes to its ActuatorCmd topic once connected; wait so the
		# command below isn't published before that subscription exists
		sleep(5)
		
		ad = ActuatorData()
		ad.setCommand(1)
		
		adJson = DataUtil().actuatorDataToJson(ad)
		
		mqttClient.publishMessage(ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, msg = adJson, qos = 1)
		
		sleep(10)
		
		mqttClient.disconnectClient()
		ddMgr.stopManager()

if __name__ == "__main__":
	unittest.main()
	