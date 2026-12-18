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

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.DefaultDataMessageListener import DefaultDataMessageListener
from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum

from programmingtheiot.cda.connection.CoapClientConnector import CoapClientConnector

from programmingtheiot.data.DataUtil import DataUtil
from programmingtheiot.data.SensorData import SensorData

class CoapClientConnectorTest(unittest.TestCase):
	"""
	This test case class contains very basic integration tests for
	CoapClientConnector using a separately running CoAP server.
	
	It should not be considered complete,
	but serve as a starting point for the student implementing
	additional functionality within their Programming the IoT
	environment.
	
	NOTE: This is different from CoapServerAdapterTest in that it depends
	upon an external CoAP server (e.g., the GDA's CoAP server).
	
	Each test asserts the result the Lab Module 09 cards expect from the
	GDA's server: discovery, GET and PUT succeed, while POST and DELETE on
	SensorMsg come back 4.05 (Method Not Allowed), so those return False.
	"""
	
	@classmethod
	def setUpClass(self):
		"""
		Creates one CoapClientConnector for the whole class. It reads the
		GDA's host and port from the Coap.GatewayService section.
		"""
		logging.basicConfig(format = '%(asctime)s:%(module)s:%(levelname)s:%(message)s', level = logging.INFO)
		logging.info("Testing CoapClientConnector class...")
		
		self.dataMsgListener = DefaultDataMessageListener()
		
		self.pollRate = ConfigUtil().getInteger(ConfigConst.CONSTRAINED_DEVICE, ConfigConst.POLL_CYCLES_KEY, ConfigConst.DEFAULT_POLL_CYCLES)
		
		self.coapClient = CoapClientConnector()
		
	@classmethod
	def tearDownClass(self):
		"""
		Nothing to release. An observation is stopped by the test that
		started it.
		"""
		pass
	
	def setUp(self):
		"""
		No per-test setup.
		"""
		pass

	def tearDown(self):
		"""
		No per-test cleanup.
		"""
		pass

	def testConnectAndDiscover(self):
		"""
		Comment the annotation to test Connect and Discover
		"""
		self.assertTrue(self.coapClient.sendDiscoveryRequest(timeout = 5))

	def testGetActuatorCommandCon(self):
		"""
		Comment the annotation to test CON GET
		"""
		self.assertTrue(self.coapClient.sendGetRequest( \
			resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, enableCON = True, timeout = 5))
		
	def testGetActuatorCommandNon(self):
		"""
		Comment the annotation to test NON GET
		"""
		self.assertTrue(self.coapClient.sendGetRequest( \
			resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, enableCON = False, timeout = 5))
		
	def testDeleteSensorMessageCon(self):
		"""
		Comment the annotation to test CON DELETE
		"""
		self.assertFalse(self.coapClient.sendDeleteRequest( \
			resource = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, enableCON = True, timeout = 5))
	
	def testDeleteSensorMessageNon(self):
		"""
		Comment the annotation to test NON DELETE
		"""
		self.assertFalse(self.coapClient.sendDeleteRequest( \
			resource = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, enableCON = False, timeout = 5))

	def testPostSensorMessageCon(self):
		"""
		Comment the annotation to test CON POST
		"""
		data = SensorData()
		jsonData = DataUtil().sensorDataToJson(data = data)
		
		self.assertFalse(self.coapClient.sendPostRequest( \
			resource = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, enableCON = True, payload = jsonData, timeout = 5))
	
	def testPostSensorMessageNon(self):
		"""
		Comment the annotation to test NON POST
		"""
		data = SensorData()
		jsonData = DataUtil().sensorDataToJson(data = data)
		
		self.assertFalse(self.coapClient.sendPostRequest( \
			resource = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, enableCON = False, payload = jsonData, timeout = 5))
	
	def testPutSensorMessageCon(self):
		"""
		Comment the annotation to test CON PUT
		"""
		data = SensorData()
		jsonData = DataUtil().sensorDataToJson(data = data)
		
		self.assertTrue(self.coapClient.sendPutRequest( \
			resource = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, enableCON = True, payload = jsonData, timeout = 5))
	
	def testPutSensorMessageNon(self):
		"""
		Comment the annotation to test NON PUT
		"""
		data = SensorData()
		jsonData = DataUtil().sensorDataToJson(data = data)
		
		self.assertTrue(self.coapClient.sendPutRequest( \
			resource = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, enableCON = False, payload = jsonData, timeout = 5))

	def testActuatorCommandObserve(self):
		"""
		Comment the annotation to test Observe
		"""
		self._startObserver()
		sleep(30)
		self._stopObserver()
		
	def _startObserver(self):
		"""
		Starts observing the GDA's actuator command resource.
		"""
		self.assertTrue(self.coapClient.startObserver(resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE))

	def _stopObserver(self):
		"""
		Stops the observation started by _startObserver().
		"""
		self.assertTrue(self.coapClient.stopObserver(resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE))

if __name__ == "__main__":
	unittest.main()
	