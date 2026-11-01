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

"""
CoAP server for the CDA, built on the synchronous CoAPthon3 library.

The server binds to the host and port in the Coap.GatewayService section
and registers resource handlers for actuator commands, sensor telemetry
and system performance. listen() blocks, so startServer() runs it on a
daemon thread.
"""

import logging
import traceback

from threading import Thread

from coapthon.server.coap import CoAP

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum

from programmingtheiot.common.IDataMessageListener import IDataMessageListener
from programmingtheiot.cda.connection.handlers.GetTelemetryResourceHandler import GetTelemetryResourceHandler
from programmingtheiot.cda.connection.handlers.UpdateActuatorResourceHandler import UpdateActuatorResourceHandler
from programmingtheiot.cda.connection.handlers.GetSystemPerformanceResourceHandler import GetSystemPerformanceResourceHandler

class CoapServerAdapter():
	"""
	Hosts the CDA's CoAP server and the resource handlers the GDA calls.

	Resource paths come from ResourceNameEnum, which uses the same strings
	as the GDA (for example PIOT/ConstrainedDevice/SensorMsg/TempSensor).

	"""

	def __init__(self, dataMsgListener: IDataMessageListener = None):
		"""
		Reads the CoAP host and port, creates the server, and registers the
		default resource handlers.

		@param dataMsgListener DeviceDataManager, passed into each handler so
		a PUT actuation command and a new sensor reading have somewhere to go.
		The integration test passes DefaultDataMessageListener instead.
		"""
		self.config = ConfigUtil()
		self.dataMsgListener = dataMsgListener
		self.enableConfirmedMsgs = False

		self.host = self.config.getProperty( \
			ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.HOST_KEY, ConfigConst.DEFAULT_HOST)

		self.port = self.config.getInteger( \
			ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.PORT_KEY, ConfigConst.DEFAULT_COAP_PORT)

		self.serverUri = "coap://%s:%s" % (self.host, self.port)

		self.coapServer     = None
		self.coapServerTask = None

		# how long listen() blocks in recvfrom before it checks the stop flag
		self.listenTimeout = 1

		self._initServer()

		logging.info("CoAP server configured for host and port: %s", self.serverUri)

	def addResource(self, resourcePath: ResourceNameEnum = None, endName: str = None, resource = None):
		"""
		Registers a resource handler at the path in resourcePath.

		CoAPthon keeps resources in a flat dictionary keyed by the full
		path, including the leading slash. An optional endName is appended
		so one resource enum can hold several leaves (one per actuator or
		sensor). If that full path is already registered, the existing
		handler is left in place.

		@param resourcePath The ResourceNameEnum whose value is the path.
		@param endName Optional last path segment, such as TempSensor.
		@param resource The CoAPthon Resource handler to register.
		@return None
		"""
		if resourcePath and resource:
			uriPath = resourcePath.value

			if endName:
				uriPath = uriPath + '/' + endName
				resource.name = endName

			trimmedUriPath   = uriPath.strip("/")
			resourceList     = trimmedUriPath.split("/")
			resourceTree     = None
			registrationPath = ""
			generationCount  = 0

			for resourceName in resourceList:
				generationCount = generationCount + 1
				registrationPath = registrationPath + "/" + resourceName

				try:
					resourceTree = self.coapServer.root[registrationPath]
				except KeyError:
					resourceTree = None

			if not resourceTree:
				if len(resourceList) != generationCount:
					return None

				resource.path = registrationPath
				self.coapServer.root[registrationPath] = resource

				logging.info("Added CoAP resource at path: %s", registrationPath)
		else:
			logging.warning("No resource provided for path: %s", \
				resourcePath.value if resourcePath else None)

	def startServer(self):
		"""
		Starts the CoAP listen loop on a daemon thread.

		If a previous listen thread is still running, it is stopped first
		so the port is not listened on twice.
		"""
		if self.coapServer:
			logging.info("Starting CoAP server...")

			if self.coapServerTask and self.coapServerTask.is_alive():
				self.stopServer()
				self.coapServerTask = None

			self.coapServerTask = Thread(target = self._runServer)
			self.coapServerTask.daemon = True
			self.coapServerTask.start()

			logging.info("\n\n***** CoAP server started. *****\n\n")
		else:
			logging.warning("CoAP server not yet initialized (shouldn't happen).")

	def stopServer(self):
		"""
		Tells the listen loop to stop and waits for that thread to finish.

		close() only sets the stop flag. listen() notices it after the
		current recvfrom times out, so the join waits one timeout past that.
		"""
		if self.coapServer:
			logging.info("Stopping CoAP server...")

			self.coapServer.close()

			if self.coapServerTask:
				self.coapServerTask.join(self.listenTimeout + 1)
		else:
			logging.warning("CoAP server not yet initialized (shouldn't happen).")

	def setDataMessageListener(self, listener: IDataMessageListener = None) -> bool:
		"""
		Replaces the listener stored on this adapter.

		Handlers created in _initServer() keep the listener they were given
		at construction. This setter updates the adapter's own reference so
		a later caller can see which listener the server was built with.

		@param listener The IDataMessageListener to store.
		@return bool True if the listener was stored; False if it was None.
		"""
		if listener:
			self.dataMsgListener = listener
			return True

		return False

	def _initServer(self):
		"""
		Creates the CoAPthon server and registers the default handlers.

		Actuator handlers: humidifier and HVAC, under ActuatorCmd.
		Telemetry handlers: temperature, humidity and pressure, under
		SensorMsg. One system performance handler, under SystemPerfMsg.
		Each Get* handler registers itself with the data message listener
		when one was passed in.

		If the socket cannot be created, coapServer is set back to None and
		startServer() will log a warning instead of raising.
		"""
		try:
			self.coapServer = CoAP(server_address = (self.host, self.port))

			self.addResource( \
				resourcePath = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, \
				endName = ConfigConst.HUMIDIFIER_ACTUATOR_NAME, \
				resource = UpdateActuatorResourceHandler( \
					name = ConfigConst.HUMIDIFIER_ACTUATOR_NAME, dataMsgListener = self.dataMsgListener))

			self.addResource( \
				resourcePath = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, \
				endName = ConfigConst.HVAC_ACTUATOR_NAME, \
				resource = UpdateActuatorResourceHandler( \
					name = ConfigConst.HVAC_ACTUATOR_NAME, dataMsgListener = self.dataMsgListener))

			# each handler registers itself with the data message listener
			sysPerfDataListener = \
				GetSystemPerformanceResourceHandler( \
					coap_server = self.coapServer, dataMsgListener = self.dataMsgListener)

			self.addResource( \
				resourcePath = ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, \
				resource = sysPerfDataListener)

			for sensorName in ( \
				ConfigConst.TEMP_SENSOR_NAME, \
				ConfigConst.HUMIDITY_SENSOR_NAME, \
				ConfigConst.PRESSURE_SENSOR_NAME):

				telemetryHandler = GetTelemetryResourceHandler( \
					name = sensorName, coap_server = self.coapServer, dataMsgListener = self.dataMsgListener)

				self.addResource( \
					resourcePath = ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, \
					endName = sensorName, \
					resource = telemetryHandler)

			logging.info("Created CoAP server with default resources.")

		except Exception as e:
			self.coapServer = None

			traceback.print_exception(type(e), e, e.__traceback__)
			logging.warning("Failed to create CoAP server at %s.", self.serverUri)

	def _runServer(self):
		"""
		Runs the blocking listen loop. Called on the server thread.

		Exceptions are logged and the thread exits. stopServer() is still
		safe to call after that.
		"""
		try:
			self.coapServer.listen(self.listenTimeout)

		except Exception as e:
			traceback.print_exception(type(e), e, e.__traceback__)
			logging.warning("Failed to run server.")
