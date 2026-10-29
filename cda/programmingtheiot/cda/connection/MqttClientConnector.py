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
import paho.mqtt.client as mqttClient

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.IDataMessageListener import IDataMessageListener
from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum

from programmingtheiot.cda.connection.IPubSubClient import IPubSubClient

class MqttClientConnector(IPubSubClient):
	"""
	MQTT client connector for the CDA. Wraps a paho-mqtt client and
	delegates connect, disconnect, publish and subscribe calls to it,
	using the broker settings in the Mqtt.GatewayService section of
	the configuration file.

	"""

	# used when neither a clientID nor a deviceLocationID is available
	DEFAULT_CLIENT_ID = 'CDAMqttClientID001'

	def __init__(self, clientID: str = None):
		"""
		Default constructor. This will set remote broker information and client connection
		information based on the default configuration file contents.
		
		@param clientID Defaults to None. Can be set by caller. If this is used, it's
		critically important that a unique, non-conflicting name be used so to avoid
		causing the MQTT broker to disconnect any client using the same name. With
		auto-reconnect enabled, this can cause a race condition where each client with
		the same clientID continuously attempts to re-connect, causing the broker to
		disconnect the previous instance.
		"""
		self.configUtil = ConfigUtil()

		self.dataMsgListener = None

		# the paho-mqtt client is created on the first call to connectClient()
		self.mqttClient = None

		self.host = \
			self.configUtil.getProperty( \
				section = ConfigConst.MQTT_GATEWAY_SERVICE, key = ConfigConst.HOST_KEY, defaultVal = ConfigConst.DEFAULT_HOST)

		self.port = \
			self.configUtil.getInteger( \
				section = ConfigConst.MQTT_GATEWAY_SERVICE, key = ConfigConst.PORT_KEY, defaultVal = ConfigConst.DEFAULT_MQTT_PORT)

		self.keepAlive = \
			self.configUtil.getInteger( \
				section = ConfigConst.MQTT_GATEWAY_SERVICE, key = ConfigConst.KEEP_ALIVE_KEY, defaultVal = ConfigConst.DEFAULT_KEEP_ALIVE)

		self.defaultQos = \
			self.configUtil.getInteger( \
				section = ConfigConst.MQTT_GATEWAY_SERVICE, key = ConfigConst.DEFAULT_QOS_KEY, defaultVal = ConfigConst.DEFAULT_QOS)

		# a clientID passed in by the caller (such as a test) takes precedence,
		# then the configured deviceLocationID, then DEFAULT_CLIENT_ID; the ID
		# must be non-empty, since connectClient() sets clean_session to False
		if not clientID:
			clientID = \
				self.configUtil.getProperty( \
					section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.DEVICE_LOCATION_ID_KEY)

		if not clientID:
			clientID = self.DEFAULT_CLIENT_ID

		self.clientID = clientID

		logging.info('\tMQTT Client ID:   ' + self.clientID)
		logging.info('\tMQTT Broker Host: ' + self.host)
		logging.info('\tMQTT Broker Port: ' + str(self.port))
		logging.info('\tMQTT Keep Alive:  ' + str(self.keepAlive))

	def connectClient(self) -> bool:
		"""
		Creates the paho-mqtt client on the first call, then connects to the
		broker and starts the network loop thread if not already connected.
		The broker confirms the connection later, through onConnect().

		@return True if the connect request was sent to the broker; False if
		the client is already connected or the broker can't be reached.
		"""
		if not self.mqttClient:
			# clean_session = False keeps the session (including subscriptions)
			# on the broker across a reconnect, which needs a stable clientID
			self.mqttClient = \
				mqttClient.Client( \
					callback_api_version = mqttClient.CallbackAPIVersion.VERSION2, \
					client_id = self.clientID, clean_session = False)

			self.mqttClient.on_connect = self.onConnect
			self.mqttClient.on_disconnect = self.onDisconnect
			self.mqttClient.on_message = self.onMessage
			self.mqttClient.on_publish = self.onPublish
			self.mqttClient.on_subscribe = self.onSubscribe

		if self.mqttClient.is_connected():
			logging.warning('MQTT client is already connected. Ignoring connect request.')
			return False

		logging.info('MQTT client connecting to broker at host: ' + self.host)

		# connect() raises an OSError (such as ConnectionRefusedError) when the
		# broker is down or unreachable
		try:
			self.mqttClient.connect(self.host, self.port, self.keepAlive)
		except OSError as e:
			logging.error('MQTT client failed to connect to broker at host: %s. %s', self.host, e)
			return False

		# the loop thread sends and receives packets (CONNACK, pings, messages)
		# and runs the callbacks
		self.mqttClient.loop_start()

		return True

	def disconnectClient(self) -> bool:
		"""
		Sends a DISCONNECT to the broker, then stops the network loop thread.

		@return True if the client disconnected; False if the client was never
		created or has no connection to close.
		"""
		if not self.mqttClient:
			logging.warning('MQTT client not yet initialized. Ignoring disconnect request.')
			return False

		# don't gate on is_connected(): it stays False until the broker's CONNACK
		# arrives, so a disconnect right after connectClient() would be skipped
		#
		# disconnect first so the DISCONNECT packet is sent, then stop the loop
		rc = self.mqttClient.disconnect()
		self.mqttClient.loop_stop()

		if rc != mqttClient.MQTT_ERR_SUCCESS:
			logging.warning('MQTT client already disconnected. Ignoring disconnect request.')
			return False

		logging.info('Disconnected MQTT client from broker: ' + self.host)

		return True

	def onConnect(self, client, userdata, flags, reason_code, properties):
		"""
		Called by the paho-mqtt network thread when the broker's CONNACK
		arrives. Logs whether the broker accepted the connection.

		@param client The paho-mqtt client that connected.
		@param userdata The user data set on the client (not used).
		@param flags The CONNACK flags, including session_present.
		@param reason_code The broker's ReasonCode; is_failure is True if
		the connection was refused.
		@param properties The MQTT 5 properties (not used with MQTT 3.1.1).
		"""
		if reason_code.is_failure:
			logging.error('MQTT client failed to connect to broker. Reason: %s', reason_code)

			return

		logging.info('MQTT client connected to broker: ' + str(client))

	def onDisconnect(self, client, userdata, flags, reason_code, properties):
		"""
		Called by the paho-mqtt network thread when the connection to the
		broker closes. Logs a warning if the disconnect was unexpected, such
		as the broker dropping this client when another client connects with
		the same client ID.

		@param client The paho-mqtt client that disconnected.
		@param userdata The user data set on the client (not used).
		@param flags The disconnect flags.
		@param reason_code The ReasonCode; is_failure is True if the
		disconnect was not requested by this client.
		@param properties The MQTT 5 properties (not used with MQTT 3.1.1).
		"""
		if reason_code.is_failure:
			logging.warning('MQTT client disconnected unexpectedly from broker. Reason: %s', reason_code)
		else:
			logging.info('MQTT client disconnected from broker: ' + str(client))

	def onMessage(self, client, userdata, msg):
		"""
		Called by the paho-mqtt network thread when a message arrives on a
		topic this client is subscribed to. Logs the payload, decoded from
		bytes as UTF-8.

		@param client The paho-mqtt client that received the message.
		@param userdata The user data set on the client (not used).
		@param msg The MQTTMessage, with the topic, QoS and byte payload.
		"""
		payload = msg.payload

		if payload:
			logging.info('MQTT message received with payload: ' + str(payload.decode('utf-8')))
		else:
			logging.info('MQTT message received with no payload: ' + str(msg))

	def onPublish(self, client, userdata, mid, reason_code, properties):
		"""
		Called by the paho-mqtt network thread when a publish completes: for
		QoS 0 once it is sent, for QoS 1 on PUBACK, and for QoS 2 on PUBCOMP.

		@param client The paho-mqtt client that published the message.
		@param userdata The user data set on the client (not used).
		@param mid The message ID of the completed publish.
		@param reason_code The ReasonCode from the broker's acknowledgment.
		@param properties The MQTT 5 properties (not used with MQTT 3.1.1).
		"""
		logging.info('MQTT message published: ' + str(client))

	def onSubscribe(self, client, userdata, mid, reason_codes, properties):
		"""
		Called by the paho-mqtt network thread when the broker's SUBACK
		arrives for a subscribe request.

		@param client The paho-mqtt client that subscribed.
		@param userdata The user data set on the client (not used).
		@param mid The message ID of the subscribe request.
		@param reason_codes A list of ReasonCodes, one per topic, holding the
		granted QoS (or a failure code of 128 or higher).
		@param properties The MQTT 5 properties (not used with MQTT 3.1.1).
		"""
		logging.info('MQTT client subscribed: ' + str(client))

	def onActuatorCommandMessage(self, client, userdata, msg):
		"""
		This callback is defined as a convenience, but does not
		need to be used and can be ignored.
		
		It's simply an example for how you can create your own
		custom callback for incoming messages from a specific
		topic subscription (such as for actuator commands).
		
		@param client The client reference context.
		@param userdata The user reference context.
		@param msg The message context, including the embedded payload.
		"""
		pass
	
	def publishMessage(self, resource: ResourceNameEnum = None, msg: str = None, qos: int = ConfigConst.DEFAULT_QOS) -> bool:
		"""
		Publishes a message to the resource's topic, then waits up to
		ConfigConst.DEFAULT_TIMEOUT seconds for the publish to complete
		(sent for QoS 0, PUBACK for QoS 1, PUBCOMP for QoS 2).

		@param resource The topic to publish to.
		@param msg The message payload.
		@param qos The QoS level (0 - 2); any other value falls back to
		ConfigConst.DEFAULT_QOS.
		@return bool True if the publish completed; False if the topic or
		message is missing, the client was never created, or the publish
		failed or timed out.
		"""
		if not resource:
			logging.warning('No topic specified. Cannot publish message.')
			return False

		if not msg:
			logging.warning('No message specified. Cannot publish message to topic: ' + resource.value)
			return False

		if qos < 0 or qos > 2:
			qos = ConfigConst.DEFAULT_QOS

		if not self.mqttClient:
			logging.warning('MQTT client not yet initialized. Cannot publish message to topic: ' + resource.value)
			return False

		msgInfo = self.mqttClient.publish(topic = resource.value, payload = msg, qos = qos)

		if msgInfo.rc != mqttClient.MQTT_ERR_SUCCESS:
			logging.warning('Failed to publish message to topic: %s. %s', resource.value, mqttClient.error_string(msgInfo.rc))
			return False

		# the timeout keeps an unreachable broker from blocking the caller forever
		try:
			msgInfo.wait_for_publish(timeout = ConfigConst.DEFAULT_TIMEOUT)
		except (RuntimeError, ValueError) as e:
			logging.warning('Failed to publish message to topic: %s. %s', resource.value, e)
			return False

		if not msgInfo.is_published():
			logging.warning('Timed out waiting for publish to complete on topic: ' + resource.value)
			return False

		return True

	def subscribeToTopic(self, resource: ResourceNameEnum = None, callback = None, qos: int = ConfigConst.DEFAULT_QOS) -> bool:
		"""
		Sends a SUBSCRIBE for the resource's topic. The broker confirms it
		later with a SUBACK, through onSubscribe(), and messages on the topic
		arrive through onMessage().

		@param resource The topic to subscribe to.
		@param callback Not used yet; messages go to onMessage().
		@param qos The QoS level (0 - 2); any other value falls back to
		ConfigConst.DEFAULT_QOS.
		@return bool True if the subscribe request was sent; False if the
		topic is missing, the client was never created, or paho-mqtt
		reported an error.
		"""
		if not resource:
			logging.warning('No topic specified. Cannot subscribe.')
			return False

		if qos < 0 or qos > 2:
			qos = ConfigConst.DEFAULT_QOS

		if not self.mqttClient:
			logging.warning('MQTT client not yet initialized. Cannot subscribe to topic: ' + resource.value)
			return False

		logging.info('Subscribing to topic %s', resource.value)

		rc, mid = self.mqttClient.subscribe(resource.value, qos)

		if rc != mqttClient.MQTT_ERR_SUCCESS:
			logging.warning('Failed to subscribe to topic: %s. %s', resource.value, mqttClient.error_string(rc))
			return False

		return True

	def unsubscribeFromTopic(self, resource: ResourceNameEnum = None) -> bool:
		"""
		Sends an UNSUBSCRIBE for the resource's topic. The broker confirms it
		with an UNSUBACK.

		@param resource The topic to unsubscribe from.
		@return bool True if the unsubscribe request was sent; False if the
		topic is missing, the client was never created, or paho-mqtt
		reported an error.
		"""
		if not resource:
			logging.warning('No topic specified. Cannot unsubscribe.')
			return False

		if not self.mqttClient:
			logging.warning('MQTT client not yet initialized. Cannot unsubscribe from topic: ' + resource.value)
			return False

		logging.info('Unsubscribing from topic %s', resource.value)

		rc, mid = self.mqttClient.unsubscribe(resource.value)

		if rc != mqttClient.MQTT_ERR_SUCCESS:
			logging.warning('Failed to unsubscribe from topic: %s. %s', resource.value, mqttClient.error_string(rc))
			return False

		return True

	def setDataMessageListener(self, listener: IDataMessageListener = None) -> bool:
		"""
		Sets the listener that incoming MQTT messages will be passed to.

		@param listener The IDataMessageListener instance (usually DeviceDataManager).
		@return bool True if the listener was set; False if it was None.
		"""
		if listener:
			self.dataMsgListener = listener
			return True

		return False
