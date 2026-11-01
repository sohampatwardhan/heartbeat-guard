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

from programmingtheiot.cda.connection.CoapClientConnector import CoapClientConnector
from programmingtheiot.cda.connection.CoapServerAdapter import CoapServerAdapter
from programmingtheiot.cda.connection.MqttClientConnector import MqttClientConnector

from programmingtheiot.cda.system.ActuatorAdapterManager import ActuatorAdapterManager
from programmingtheiot.cda.system.SensorAdapterManager import SensorAdapterManager
from programmingtheiot.cda.system.SystemPerformanceManager import SystemPerformanceManager

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.IDataMessageListener import IDataMessageListener
from programmingtheiot.common.ISystemPerformanceDataListener import ISystemPerformanceDataListener
from programmingtheiot.common.ITelemetryDataListener import ITelemetryDataListener
from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum

from programmingtheiot.data.DataUtil import DataUtil
from programmingtheiot.data.ActuatorData import ActuatorData
from programmingtheiot.data.SensorData import SensorData
from programmingtheiot.data.SystemPerformanceData import SystemPerformanceData

class DeviceDataManager(IDataMessageListener):
	"""
	Core coordinator of the CDA. Creates the system performance, sensor,
	and actuator managers, the MQTT client and the CoAP client (each with
	this instance as its data message listener). Connects the MQTT client
	and subscribes it to actuator commands on start, and starts the CoAP
	server when enableCoapServer is true. Caches the latest data, pushes new sensor and
	system performance readings to any registered CoAP resource handler, and
	applies simple on-device analytics: when handleTempChangeOnDevice is
	enabled, a temperature reading outside the configured HVAC trigger range
	turns the HVAC on, otherwise it is turned off.

	"""

	def __init__(self, disableAllComms: bool = False):
		"""
		Constructor. Reads the enablement flags and HVAC trigger thresholds
		from the ConstrainedDevice configuration section and creates the
		enabled managers.

		@param disableAllComms When True, MQTT and CoAP are forced off so a
		test can exercise actuation without a broker or a CoAP server.
		"""
		self.configUtil = ConfigUtil()

		self.enableSystemPerf   = \
			self.configUtil.getBoolean( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_SYSTEM_PERF_KEY)

		self.enableSensing      = \
			self.configUtil.getBoolean( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_SENSING_KEY)

		# there's no enableActuation key in PiotConfig.props, so actuation
		# is always on; the actuator tasks only run when sent a command
		self.enableActuation    = True

		self.sysPerfMgr         = None
		self.sensorAdapterMgr   = None
		self.actuatorAdapterMgr = None

		self.mqttClient         = None

		if disableAllComms:
			self.enableMqttClient = False
			self.enableCoapServer = False
			self.enableCoapClient = False
		else:
			self.enableMqttClient = \
				self.configUtil.getBoolean( \
					section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_MQTT_CLIENT_KEY)

			self.enableCoapServer = \
				self.configUtil.getBoolean( \
					section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_COAP_SERVER_KEY)

			self.enableCoapClient = \
				self.configUtil.getBoolean( \
					section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_COAP_CLIENT_KEY)

		self.coapClient         = None
		self.coapServer         = None

		self.actuatorResponseCache = {}
		self.sensorDataCache       = {}
		self.systemPerformanceDataCache = {}

		# stored by the setter methods now, but not called until a later lab module
		self.sysPerfDataListener = None
		self.telemetryDataListeners = {}

		if self.enableSystemPerf:
			self.sysPerfMgr = SystemPerformanceManager()
			self.sysPerfMgr.setDataMessageListener(self)
			logging.info("Local system performance tracking enabled")

		if self.enableSensing:
			self.sensorAdapterMgr = SensorAdapterManager()
			self.sensorAdapterMgr.setDataMessageListener(self)
			logging.info("Local sensor tracking enabled")

		if self.enableActuation:
			self.actuatorAdapterMgr = ActuatorAdapterManager(dataMsgListener = self)
			logging.info("Local actuation capabilities enabled")

		if self.enableMqttClient:
			# uses the deviceLocationID as its MQTT client ID
			self.mqttClient = MqttClientConnector()
			self.mqttClient.setDataMessageListener(self)
			logging.info("MQTT client enabled")

		if self.enableCoapServer:
			self.coapServer = CoapServerAdapter(dataMsgListener = self)
			logging.info("CoAP server enabled")

		if self.enableCoapClient:
			self.coapClient = CoapClientConnector(dataMsgListener = self)
			logging.info("CoAP client enabled")

		self.handleTempChangeOnDevice = \
			self.configUtil.getBoolean( \
				ConfigConst.CONSTRAINED_DEVICE, ConfigConst.HANDLE_TEMP_CHANGE_ON_DEVICE_KEY)

		self.triggerHvacTempFloor     = \
			self.configUtil.getFloat( \
				ConfigConst.CONSTRAINED_DEVICE, ConfigConst.TRIGGER_HVAC_TEMP_FLOOR_KEY)

		self.triggerHvacTempCeiling   = \
			self.configUtil.getFloat( \
				ConfigConst.CONSTRAINED_DEVICE, ConfigConst.TRIGGER_HVAC_TEMP_CEILING_KEY)

	def getLatestActuatorDataResponseFromCache(self, name: str = None) -> ActuatorData:
		"""
		Retrieves the named actuator data (response) item from the internal data cache.

		@param name The actuator name.
		@return ActuatorData The cached response, or None if not found.
		"""
		return self.actuatorResponseCache.get(name)

	def getLatestSensorDataFromCache(self, name: str = None) -> SensorData:
		"""
		Retrieves the named sensor data item from the internal data cache.

		@param name The sensor name.
		@return SensorData The cached reading, or None if not found.
		"""
		return self.sensorDataCache.get(name)

	def getLatestSystemPerformanceDataFromCache(self, name: str = None) -> SystemPerformanceData:
		"""
		Retrieves the named system performance data from the internal data cache.

		@param name The system performance data name.
		@return SystemPerformanceData The cached data, or None if not found.
		"""
		return self.systemPerformanceDataCache.get(name)

	def handleActuatorCommandMessage(self, data: ActuatorData = None) -> ActuatorData:
		"""
		This callback method will be invoked by the connection that's handling
		an incoming ActuatorData command message (or by local analytics), and
		passes it to the actuator adapter manager.

		@param data The incoming ActuatorData command message.
		@return ActuatorData The actuator response, or None if invalid / ignored.
		"""
		logging.info("Actuator data: " + str(data))

		if data and self.actuatorAdapterMgr:
			logging.info("Processing actuator command message.")
			return self.actuatorAdapterMgr.sendActuatorCommand(data)
		elif not data:
			logging.warning("Incoming actuator command is invalid (null). Ignoring.")
		else:
			logging.warning("No actuator adapter manager available. Ignoring actuator command.")

		return None

	def handleActuatorCommandResponse(self, data: ActuatorData = None) -> bool:
		"""
		This callback method will be invoked by the actuator manager that just
		processed an ActuatorData command. Caches the response and hands it to
		_handleUpstreamTransmission() for eventual delivery to the GDA.

		@param data The incoming ActuatorData response message.
		@return bool True if processed; False if invalid.
		"""
		if data:
			logging.debug("Incoming actuator response received (from actuator manager): " + str(data))

			self.actuatorResponseCache[data.getName()] = data

			actuatorMsg = DataUtil().actuatorDataToJson(data)
			resourceName = ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE

			self._handleUpstreamTransmission(resourceName = resourceName, msg = actuatorMsg)

			return True
		else:
			logging.warning("Incoming actuator response is invalid (null). Ignoring.")

			return False

	def handleIncomingMessage(self, resourceEnum: ResourceNameEnum, msg: str) -> bool:
		"""
		This callback method is generic and designed to handle any incoming string-based
		message, which will likely be JSON-formatted ActuatorData from the GDA.

		@param resourceEnum The resource the message was received on.
		@param msg The incoming JSON message.
		@return bool True if a message was received; False if empty.
		"""
		logging.info("Incoming message received for resource %s.", str(resourceEnum))

		if msg:
			self._handleIncomingDataAnalysis(msg)
			return True

		logging.warning("Incoming message is empty. Ignoring.")
		return False

	def handleSensorMessage(self, data: SensorData = None) -> bool:
		"""
		This callback method will be invoked by the sensor manager that just processed
		a new sensor reading. Caches the reading, runs local analytics on it,
		pushes it to the CoAP telemetry handler registered under the same
		name, and sends the JSON upstream.

		@param data The incoming SensorData message.
		@return bool True if processed; False if invalid.
		"""
		if data:
			logging.info("Incoming sensor data received (from sensor manager): " + str(data))

			self.sensorDataCache[data.getName()] = data
			self._handleSensorDataAnalysis(data = data)

			# the CoAP telemetry handler registered under this sensor name
			listener = self.telemetryDataListeners.get(data.getName())

			if listener:
				listener.onSensorDataUpdate(data)

			jsonData = DataUtil().sensorDataToJson(data = data)

			self._handleUpstreamTransmission( \
				resourceName = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, msg = jsonData)

			return True
		else:
			logging.warning("Incoming sensor data is invalid (null). Ignoring.")
			return False

	def handleSystemPerformanceMessage(self, data: SystemPerformanceData = None) -> bool:
		"""
		This callback method will be invoked by the system performance manager that just
		collected new CPU / memory utilization values. Caches the data, pushes
		it to the CoAP system performance handler when one is registered, and
		sends the JSON upstream.

		@param data The incoming SystemPerformanceData message.
		@return bool True if processed; False if invalid.
		"""
		if data:
			logging.debug("Incoming system performance message received (from sys perf manager): " + str(data))

			self.systemPerformanceDataCache[data.getName()] = data

			if self.sysPerfDataListener:
				self.sysPerfDataListener.onSystemPerformanceDataUpdate(data)

			jsonData = DataUtil().systemPerformanceDataToJson(data = data)

			self._handleUpstreamTransmission( \
				resourceName = ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, msg = jsonData)

			return True
		else:
			logging.warning("Incoming system performance data is invalid (null). Ignoring.")
			return False

	def setSystemPerformanceDataListener(self, listener: ISystemPerformanceDataListener = None):
		"""
		Sets the listener for system performance data updates.

		@param listener The ISystemPerformanceDataListener instance.
		"""
		if listener:
			self.sysPerfDataListener = listener

	def setTelemetryDataListener(self, name: str = None, listener: ITelemetryDataListener = None):
		"""
		Sets a named listener for telemetry data updates.

		@param name The telemetry (sensor) name the listener is registered for.
		@param listener The ITelemetryDataListener instance.
		"""
		if name and listener:
			self.telemetryDataListeners[name] = listener

	def startManager(self):
		"""
		Starts the system performance and sensor managers, connects the MQTT
		client (if enabled), then starts the CoAP server when it is enabled.
		The actuator-command subscription is sent from the client's onConnect
		callback, not from here.
		"""
		logging.info("Starting DeviceDataManager...")

		if self.sysPerfMgr:
			self.sysPerfMgr.startManager()

		if self.sensorAdapterMgr:
			self.sensorAdapterMgr.startManager()

		if self.mqttClient:
			# the actuator-command subscription is issued from onConnect(),
			# after the broker accepts the connection, and again on reconnect
			if not self.mqttClient.connectClient():
				logging.warning("Failed to connect MQTT client to broker.")

		if self.coapServer:
			self.coapServer.startServer()

		logging.info("Started DeviceDataManager.")

	def stopManager(self):
		"""
		Stops the CoAP server (if enabled) and the system performance and
		sensor managers, then unsubscribes the MQTT client from the actuator
		command topic and disconnects it.

		The subscription itself is created in MqttClientConnector.onConnect.
		It is removed here because the client uses a persistent session
		(clean_session is false). A disconnect alone would leave ActuatorCmd
		subscribed on the broker under this client id.
		"""
		logging.info("Stopping DeviceDataManager...")

		if self.coapServer:
			self.coapServer.stopServer()

		if self.sysPerfMgr:
			self.sysPerfMgr.stopManager()

		if self.sensorAdapterMgr:
			self.sensorAdapterMgr.stopManager()

		if self.mqttClient:
			self.mqttClient.unsubscribeFromTopic(ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE)
			self.mqttClient.disconnectClient()

		logging.info("Stopped DeviceDataManager.")

	def _handleIncomingDataAnalysis(self, msg: str):
		"""
		Call this from handleIncomingMessage() to determine if there's
		any action to take on the message. JSON validation and conversion
		(via DataUtil) are added in a later lab module; for now this logs only.

		@param msg The incoming JSON message.
		"""
		logging.debug("Incoming data analysis requested for message: %s", msg)

	def _handleSensorDataAnalysis(self, data: SensorData = None):
		"""
		Call this from handleSensorMessage() to determine if there's any
		action to take. When handleTempChangeOnDevice is enabled and the
		reading is temperature, sends an HVAC ON command (target = the crossed
		threshold) if outside [triggerHvacTempFloor, triggerHvacTempCeiling],
		or an HVAC OFF command otherwise. Duplicate commands are filtered by
		the actuator tasks.

		@param data The SensorData reading to analyze.
		"""
		if self.handleTempChangeOnDevice and data.getTypeID() == ConfigConst.TEMP_SENSOR_TYPE:
			logging.info("Handle temp change: %s - type ID: %s", str(self.handleTempChangeOnDevice), str(data.getTypeID()))

			# no setLocationID() needed: BaseIotData already reads the location ID
			# from the config, so it matches the one ActuatorAdapterManager checks
			ad = ActuatorData(typeID = ConfigConst.HVAC_ACTUATOR_TYPE, name = ConfigConst.HVAC_ACTUATOR_NAME)

			# the ON value is the threshold that was crossed, which the HVAC
			# treats as its target temperature
			if data.getValue() > self.triggerHvacTempCeiling:
				ad.setCommand(ConfigConst.COMMAND_ON)
				ad.setValue(self.triggerHvacTempCeiling)
			elif data.getValue() < self.triggerHvacTempFloor:
				ad.setCommand(ConfigConst.COMMAND_ON)
				ad.setValue(self.triggerHvacTempFloor)
			else:
				ad.setCommand(ConfigConst.COMMAND_OFF)

			self.handleActuatorCommandMessage(ad)

	def _handleUpstreamTransmission(self, resourceName: ResourceNameEnum, msg: str):
		"""
		Sends a JSON message to the GDA.

		MQTT publishes it on the resource's topic. CoAP PUTs it to the same
		resource. PUT is used rather than POST because the GDA answers POST
		with 4.05. Publish does not wait for the broker, so this is safe to
		call from the paho network thread (an actuation response). The CoAP
		PUT waits for the GDA, so leave enableCoapClient false unless that
		server is running.

		@param resourceName The resource to publish or PUT to.
		@param msg The JSON message to transmit.
		"""
		logging.info("Upstream transmission invoked. Checking comm's integration.")

		if self.mqttClient:
			if self.mqttClient.publishMessage(resource = resourceName, msg = msg):
				logging.debug("Published incoming data to resource (MQTT): %s", str(resourceName))
			else:
				logging.warning("Failed to publish incoming data to resource (MQTT): %s", str(resourceName))

		if self.coapClient:
			if self.coapClient.sendPutRequest(resource = resourceName, payload = msg):
				logging.debug("Put incoming message data to resource (CoAP): %s", str(resourceName))
			else:
				logging.warning("Failed to put incoming message data to resource (CoAP): %s", str(resourceName))
