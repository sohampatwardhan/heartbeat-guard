#####
#
# This class is part of the Programming the Internet of Things
# project, and is available via the MIT License, which can be
# found in the LICENSE file at the top level of this repository.
#
# You may find it more helpful to your design to adjust the
# functionality, constants and interfaces (if there are any)
# provided within in order to meet the needs of your specific
# Programming the Internet of Things project.
#

import logging
import unittest

from time import sleep

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.cda.connection.MqttClientConnector import MqttClientConnector
from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum

class MqttClientControlPacketTest(unittest.TestCase):
	"""
	Integration tests that, between them, make MqttClientConnector exchange
	all 14 MQTT 3.1.1 control packet types with the broker, so they can be
	captured with Wireshark (or seen in the 'mosquitto -v' log):

	- testConnectAndDisconnect: CONNECT, CONNACK, DISCONNECT
	- testServerPing: PINGREQ, PINGRESP
	- testPubSub: SUBSCRIBE, SUBACK, PUBLISH, PUBACK (QoS 1), PUBREC,
	  PUBREL, PUBCOMP (QoS 2), UNSUBSCRIBE, UNSUBACK

	Each test needs a running MQTT broker.
	"""

	@classmethod
	def setUpClass(self):
		"""
		Sets up logging and creates the MqttClientConnector, with a client ID
		distinct from the CDA's so the two can run at the same time.
		"""
		logging.basicConfig(format = '%(asctime)s:%(module)s:%(levelname)s:%(message)s', level = logging.DEBUG)
		logging.info("Executing the MqttClientControlPacketTest class...")

		self.cfg = ConfigUtil()
		self.mcc = MqttClientConnector(clientID = 'CDAMqttControlPacketTest001')

	def setUp(self):
		"""
		Nothing to set up before each test.
		"""
		pass

	def tearDown(self):
		"""
		Nothing to clean up after each test.
		"""
		pass

	def testConnectAndDisconnect(self):
		"""
		Connects and disconnects: CONNECT, CONNACK and DISCONNECT.
		"""
		self.assertTrue(self.mcc.connectClient())

		sleep(5)

		self.assertTrue(self.mcc.disconnectClient())

	def testServerPing(self):
		"""
		Stays connected for longer than the keep alive interval, so the
		client sends a PINGREQ and the broker answers with a PINGRESP.
		"""
		delay = self.cfg.getInteger(ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE)

		self.assertTrue(self.mcc.connectClient())

		sleep(delay + 5)

		self.assertTrue(self.mcc.disconnectClient())

	def testPubSub(self):
		"""
		Subscribes at QoS 2, publishes once at QoS 1 and once at QoS 2, then
		unsubscribes: SUBSCRIBE, SUBACK, PUBLISH, PUBACK, PUBREC, PUBREL,
		PUBCOMP, UNSUBSCRIBE and UNSUBACK.
		"""
		resource = ResourceNameEnum.CDA_MGMT_STATUS_MSG_RESOURCE

		self.assertTrue(self.mcc.connectClient())
		self.assertTrue(self.mcc.subscribeToTopic(resource = resource, qos = 2))

		sleep(5)

		# QoS 1: PUBLISH, then PUBACK
		self.assertTrue(self.mcc.publishMessage(resource = resource, msg = "TEST: QoS 1 control packet payload.", qos = 1))

		sleep(5)

		# QoS 2: PUBLISH, PUBREC, PUBREL, then PUBCOMP
		self.assertTrue(self.mcc.publishMessage(resource = resource, msg = "TEST: QoS 2 control packet payload.", qos = 2))

		sleep(5)

		self.assertTrue(self.mcc.unsubscribeFromTopic(resource = resource))

		sleep(5)

		self.assertTrue(self.mcc.disconnectClient())

if __name__ == "__main__":
	unittest.main()
