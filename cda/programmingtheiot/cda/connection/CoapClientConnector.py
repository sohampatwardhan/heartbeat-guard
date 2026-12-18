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
CoAP client for the CDA, built on the synchronous CoAPthon3 library.

The client talks to the host and port in the Coap.GatewayService section,
which is the GDA's CoAP server when the GDA is the server. GET, PUT, POST,
DELETE and discovery are sent on the caller's thread and the matching
handler runs before the method returns. Each OBSERVE gets its own CoAPthon
client, so later notifications can arrive after startObserver() returns
without getting mixed up with the responses to other requests.
"""

import logging
import socket
import threading
import traceback

from coapthon import defines
from coapthon.client.helperclient import HelperClient
from coapthon.utils import generate_random_token

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum
from programmingtheiot.common.IDataMessageListener import IDataMessageListener

from programmingtheiot.cda.connection.IRequestResponseClient import IRequestResponseClient

from programmingtheiot.data.DataUtil import DataUtil

class CoapClientConnector(IRequestResponseClient):
	"""
	CoAP client that implements IRequestResponseClient.

	Resource paths are built from ResourceNameEnum plus an optional name,
	so a request for CDA_SENSOR_MSG_RESOURCE and "TempSensor" goes to
	PIOT/ConstrainedDevice/SensorMsg/TempSensor, the same path the CDA's
	own server and the GDA use.

	"""

	def __init__(self, dataMsgListener: IDataMessageListener = None):
		"""
		Resolves the configured host and creates the CoAPthon client.

		@param dataMsgListener Where parsed ActuatorData from a GET or an
		OBSERVE notification is delivered. Usually DeviceDataManager.
		"""
		self.config = ConfigUtil()
		self.dataMsgListener = dataMsgListener
		self.coapClient = None

		# resource enum -> last observe response, so stopObserver can cancel it
		self.observeRequests = {}

		# resource enum -> the CoAPthon client that carries that observation
		self.observeClients = {}

		# resource enum -> the timer that ends the observation after its ttl
		self.observeTimers = {}

		self.host = self.config.getProperty( \
			ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.HOST_KEY, ConfigConst.DEFAULT_HOST)

		self.port = self.config.getInteger( \
			ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.PORT_KEY, ConfigConst.DEFAULT_COAP_PORT)

		try:
			tmpHost = socket.gethostbyname(self.host)

			if tmpHost:
				self.host = tmpHost
				self.uriPath = "coap://%s:%s/" % (self.host, self.port)
				logging.info("CoAP client will connect to: %s", self.uriPath)
				self._initClient()
			else:
				logging.error("Can't resolve host: %s", self.host)
				raise socket.gaierror("Can't resolve host: %s" % self.host)

		except socket.gaierror:
			logging.error("Failed to resolve host: %s", self.host)
			raise

	def sendDiscoveryRequest(self, timeout: int = IRequestResponseClient.DEFAULT_TIMEOUT) -> bool:
		"""
		Sends a GET to .well-known/core and logs the returned link format.

		Discovery is a GET of the well-known core path. The response is
		handled on this thread. CoAPthon's callback form starts a
		non-daemon thread that blocks until the client is stopped, which
		keeps the process from exiting, so the handler is called directly.

		@param timeout Seconds to wait for the response.
		@return bool True if a 2.xx response arrived; False on an error code or a timeout.
		"""
		logging.info("Discovering remote resources...")

		resourcePath, request = self._prepareRequest( \
			defines.Codes.GET, None, ".well-known/core", True, None)

		if not request:
			logging.warning("Can't issue DISCOVERY - CoAP client is not initialized.")
			return False

		logging.info("Issuing DISCOVERY with path: %s", resourcePath)

		response = self.coapClient.send_request(request = request, timeout = timeout)
		self._onDiscoveryResponse(response)

		return self._isSuccess(response)

	def sendDeleteRequest(self, resource: ResourceNameEnum = None, name: str = None, enableCON: bool = False, timeout: int = IRequestResponseClient.DEFAULT_TIMEOUT) -> bool:
		"""
		Sends a DELETE to the resource path.

		The GDA's telemetry resource answers DELETE with 4.05 (Method Not
		Allowed), so this method returns False against the GDA.

		@param resource The resource enum containing the resource path.
		@param name Optional extra path segment.
		@param enableCON True for a confirmable message; False for non-confirmable.
		@param timeout Seconds to wait for the response.
		@return bool True if a 2.xx response arrived; False on an error code or a timeout.
		"""
		resourcePath, request = self._prepareRequest( \
			defines.Codes.DELETE, resource, name, enableCON, None)

		if not request:
			logging.warning("Can't issue DELETE - no path or path list provided.")
			return False

		logging.info("Issuing DELETE with path: %s", resourcePath)

		response = self.coapClient.send_request(request = request, timeout = timeout)
		self._onDeleteResponse(response)

		return self._isSuccess(response)

	def sendGetRequest(self, resource: ResourceNameEnum = None, name: str = None, enableCON: bool = False, timeout: int = IRequestResponseClient.DEFAULT_TIMEOUT) -> bool:
		"""
		Sends a GET to the resource path.

		An ActuatorCmd payload is converted to ActuatorData and passed to
		the listener. Any other payload is logged.

		@param resource The resource enum containing the resource path.
		@param name Optional extra path segment.
		@param enableCON True for a confirmable message; False for non-confirmable.
		@param timeout Seconds to wait for the response.
		@return bool True if a 2.xx response arrived; False on an error code or a timeout.
		"""
		resourcePath, request = self._prepareRequest( \
			defines.Codes.GET, resource, name, enableCON, None)

		if not request:
			logging.warning("Can't issue GET - no path or path list provided.")
			return False

		logging.info("Issuing GET with path: %s", resourcePath)

		response = self.coapClient.send_request(request = request, timeout = timeout)
		self._onGetResponse(response = response, resourcePath = resourcePath)

		return self._isSuccess(response)

	def sendPostRequest(self, resource: ResourceNameEnum = None, name: str = None, enableCON: bool = False, payload: str = None, timeout: int = IRequestResponseClient.DEFAULT_TIMEOUT) -> bool:
		"""
		Sends a POST of payload to the resource path.

		The GDA's telemetry resource implements PUT, not POST, and answers
		POST with 4.05 (Method Not Allowed), so this method returns False
		against the GDA.

		@param resource The resource enum containing the resource path.
		@param name Optional extra path segment.
		@param enableCON True for a confirmable message; False for non-confirmable.
		@param payload The body to send, usually JSON.
		@param timeout Seconds to wait for the response.
		@return bool True if a 2.xx response arrived; False on an error code or a timeout.
		"""
		resourcePath, request = self._prepareRequest( \
			defines.Codes.POST, resource, name, enableCON, payload)

		if not request:
			logging.warning("Can't issue POST - no path or path list provided.")
			return False

		logging.info("Issuing POST with path: %s", resourcePath)
		logging.info("Sending POST with payload: %s", payload)

		response = self.coapClient.send_request(request = request, timeout = timeout)
		self._onPostResponse(response)

		return self._isSuccess(response)

	def sendPutRequest(self, resource: ResourceNameEnum = None, name: str = None, enableCON: bool = False, payload: str = None, timeout: int = IRequestResponseClient.DEFAULT_TIMEOUT) -> bool:
		"""
		Sends a PUT of payload to the resource path.

		PUT is how the CDA gives SensorData and SystemPerformanceData to
		the GDA. The GDA answers a successful PUT with 2.04.

		@param resource The resource enum containing the resource path.
		@param name Optional extra path segment.
		@param enableCON True for a confirmable message; False for non-confirmable.
		@param payload The body to send, usually JSON.
		@param timeout Seconds to wait for the response.
		@return bool True if a 2.xx response arrived; False on an error code or a timeout.
		"""
		resourcePath, request = self._prepareRequest( \
			defines.Codes.PUT, resource, name, enableCON, payload)

		if not request:
			logging.warning("Can't issue PUT - no path or path list provided.")
			return False

		logging.info("Issuing PUT with path: %s", resourcePath)

		response = self.coapClient.send_request(request = request, timeout = timeout)
		self._onPutResponse(response)

		return self._isSuccess(response)

	def setDataMessageListener(self, listener: IDataMessageListener = None) -> bool:
		"""
		Sets the listener that receives ActuatorData from GET and OBSERVE.

		@param listener The IDataMessageListener, usually DeviceDataManager.
		@return bool True if the listener was stored; False if it was None.
		"""
		if listener:
			self.dataMsgListener = listener
			return True

		return False

	def startObserver(self, resource: ResourceNameEnum = None, name: str = None, ttl: int = IRequestResponseClient.DEFAULT_TTL) -> bool:
		"""
		Starts an OBSERVE on the resource so later updates are delivered
		to the listener as ActuatorData.

		The observation runs on its own CoAPthon client. CoAPthon's
		callback thread reads every response that client receives, so
		sharing the main client would let it swallow the response to a
		later GET or PUT. The method waits up to DEFAULT_TIMEOUT seconds
		for the server's first response, so True means the server accepted
		the observation. ttl isn't sent to the server; when it is greater
		than 0, a timer calls stopObserver() after ttl seconds. A second
		start for the same resource is ignored.

		@param resource The resource enum to observe.
		@param name Optional extra path segment.
		@param ttl Seconds before the observation is stopped automatically.
		0 or less keeps it open until stopObserver() is called.
		@return bool True if the first response arrived in time; False otherwise.
		"""
		if not resource and not name:
			logging.warning("Can't start OBSERVE - no path provided.")
			return False

		if resource in self.observeRequests:
			logging.warning("Already observing resource %s. Ignoring start observe request.", resource)
			return False

		if not self.coapClient:
			logging.warning("Can't start OBSERVE - CoAP client is not initialized.")
			return False

		self.observeRequests[resource] = None

		resourcePath = self._createResourcePath(resource, name)

		observeActuatorCmdHandler = \
			HandleActuatorEvent( \
				listener = self.dataMsgListener, resource = resource, requests = self.observeRequests)

		try:
			observeClient = HelperClient(server = (self.host, self.port))
			self.observeClients[resource] = observeClient

			# HelperClient.observe() sends no token unless one is passed. The
			# server keys the observation by token, and the RST in
			# stopObserver() echoes it.
			observeClient.observe( \
				path = resourcePath, callback = observeActuatorCmdHandler.handleActuatorResponse, \
				token = generate_random_token(2))

			if not observeActuatorCmdHandler.firstResponse.wait(IRequestResponseClient.DEFAULT_TIMEOUT):
				logging.warning("No response to OBSERVE on path: %s", resourcePath)
				self._closeObserveClient(resource)
				return False

			if ttl and ttl > 0:
				timer = threading.Timer(ttl, self.stopObserver, kwargs = {'resource': resource})
				timer.daemon = True
				self.observeTimers[resource] = timer
				timer.start()

			logging.info("Started OBSERVE on path: %s", resourcePath)
			return True

		except Exception as e:
			logging.warning("Failed to observe path: %s", resourcePath)
			traceback.print_exception(type(e), e, e.__traceback__)

			self._closeObserveClient(resource)

			return False

	def stopObserver(self, resource: ResourceNameEnum = None, name: str = None, timeout: int = IRequestResponseClient.DEFAULT_TIMEOUT) -> bool:
		"""
		Cancels an observation started by startObserver().

		When a notification has arrived, a RST with its token tells the
		server to drop this client from its observer list. CoAPthon's
		cancel_observing() then stops the observation's own client, so the
		main client keeps working for later requests. Without a
		notification there is no token to reset, so the observation's
		client is only stopped.

		@param resource The resource enum passed to startObserver().
		@param name Unused. The observation is tracked by resource.
		@param timeout Unused. Cancel does not wait on a new response.
		@return bool True if the observation was cancelled; False otherwise.
		"""
		if not resource and not name:
			logging.warning("Can't stop OBSERVE - no path provided.")
			return False

		if resource not in self.observeRequests:
			logging.warning("Resource %s not being observed. Ignoring stop observe request.", resource)
			return False

		response = self.observeRequests.pop(resource, None)
		observeClient = self.observeClients.pop(resource, None)
		self._cancelObserveTimer(resource)

		if not observeClient:
			logging.warning("No client for observed resource %s.", resource)
			return False

		try:
			if response:
				logging.info("Cancelling observe for resource %s.", resource)
				observeClient.cancel_observing(response = response, send_rst = True)
			else:
				logging.warning("No notification yet for resource %s. Stopping its client.", resource)
				observeClient.stop()

			logging.info("Cancelled observe for resource %s.", resource)
			return True

		except Exception as e:
			logging.warning("Failed to cancel observe for resource %s.", resource)
			traceback.print_exception(type(e), e, e.__traceback__)
			return False

	def disconnectClient(self) -> bool:
		"""
		Stops every active observation.

		CoAP has no connection to close, so this only cancels the
		observations started by startObserver(). The main client stays
		usable for later requests.

		@return bool Always True.
		"""
		for resource in list(self.observeClients.keys()):
			self.stopObserver(resource = resource)

		return True

	def _closeObserveClient(self, resource: ResourceNameEnum = None):
		"""
		Forgets an observation and stops its client, if it has one.

		@param resource The resource enum the observation was for.
		"""
		self.observeRequests.pop(resource, None)
		observeClient = self.observeClients.pop(resource, None)
		self._cancelObserveTimer(resource)

		if observeClient:
			try:
				observeClient.stop()
			except Exception:
				logging.warning("Failed to stop the observe client for resource %s.", resource)

	def _cancelObserveTimer(self, resource: ResourceNameEnum = None):
		"""
		Cancels the ttl timer of an observation, if it has one.

		@param resource The resource enum the observation was for.
		"""
		timer = self.observeTimers.pop(resource, None)

		if timer and timer is not threading.current_thread():
			timer.cancel()

	def _isSuccess(self, response) -> bool:
		"""
		Checks that a response arrived with a 2.xx (success) code.

		CoAP codes are a class and a detail packed into one byte: 2.05 is
		2 * 32 + 5 = 69 and 4.05 is 4 * 32 + 5 = 133. A timeout gives None.

		@param response The CoAPthon response, or None.
		@return bool True for a 2.xx response; False otherwise.
		"""
		if response is None:
			return False

		if (response.code >> 5) != 2:
			logging.warning("Response code %d.%02d is not a success.", response.code >> 5, response.code & 0x1F)
			return False

		return True

	def _initClient(self):
		"""
		Creates the CoAPthon HelperClient for the resolved host and port.

		A failure here is logged and leaves coapClient as None. Request
		methods then return False instead of raising.
		"""
		try:
			self.coapClient = HelperClient(server = (self.host, self.port))

			logging.info("Client created. Will invoke resources at %s", self.uriPath)

		except Exception as e:
			logging.error("Failed to create CoAP client to URI path %s", self.uriPath)
			traceback.print_exception(type(e), e, e.__traceback__)
			self.coapClient = None

	def _createResourcePath(self, resource: ResourceNameEnum = None, name: str = None) -> str:
		"""
		Builds the path string the client puts in Uri-Path.

		@param resource The resource enum, or None for a path that is only a name.
		@param name Optional last segment, such as a sensor or actuator name.
		@return str The path, with no leading slash.
		"""
		resourcePath = ""
		hasResource = False

		if resource:
			resourcePath = resourcePath + resource.value
			hasResource = True

		if name:
			if hasResource:
				resourcePath = resourcePath + "/"

			resourcePath = resourcePath + name

		return resourcePath

	def _prepareRequest(self, code, resource: ResourceNameEnum = None, name: str = None, enableCON: bool = False, payload: str = None):
		"""
		Builds a CoAP request for one method.

		Confirmable is the library default. enableCON False switches the
		message to non-confirmable. A payload is marked as JSON with the
		Content-Format option, since every payload this client sends is JSON.

		@param code The CoAPthon method code, such as defines.Codes.GET.
		@param resource The resource enum, or None.
		@param name Optional last path segment.
		@param enableCON True to leave the message confirmable.
		@param payload Body to attach, or None.
		@return tuple (path, request). Both are None when there is no path
		or the client was not created.
		"""
		if not resource and not name:
			return None, None

		if not self.coapClient:
			logging.warning("CoAP client is not initialized.")
			return None, None

		resourcePath = self._createResourcePath(resource, name)

		request = self.coapClient.mk_request(code, path = resourcePath)
		request.token = generate_random_token(2)

		if payload is not None:
			request.payload = payload
			request.content_type = defines.Content_types["application/json"]

		if not enableCON:
			request.type = defines.Types["NON"]

		return resourcePath, request

	def _onGetResponse(self, response, resourcePath: str = None):
		"""
		Handles a GET response.

		The third path segment (index 2, after PIOT and ConstrainedDevice)
		decides the payload type. For this client
		that is ActuatorCmd, SensorMsg or SystemPerfMsg. Only ActuatorCmd
		is turned into ActuatorData and handed to the listener, because
		that is the command the GDA exposes for the CDA to poll.

		@param response The CoAPthon response, or None on timeout.
		@param resourcePath The path that was requested.
		"""
		if not response:
			logging.warning("GET response invalid. Ignoring.")
			return

		if not self._isSuccess(response):
			logging.warning("GET response was an error. Payload: %s", response.payload)
			return

		logging.info("GET response received.")

		jsonData = response.payload
		locationPath = resourcePath.split('/') if resourcePath else []

		if len(locationPath) > 2:
			dataType = locationPath[2]

			if dataType == ConfigConst.ACTUATOR_CMD:
				logging.info("ActuatorData received: %s", jsonData)

				try:
					ad = DataUtil().jsonToActuatorData(jsonData)

					if self.dataMsgListener and ad:
						self.dataMsgListener.handleActuatorCommandMessage(ad)
				except Exception:
					logging.warning("Failed to decode actuator data. Ignoring: %s", jsonData)
					return
			else:
				logging.info("Response data received. Payload: %s", jsonData)
		else:
			logging.info("Response data received. Payload: %s", jsonData)

	def _onPutResponse(self, response):
		"""
		Logs a PUT response.

		@param response The CoAPthon response, or None on timeout.
		"""
		if not response:
			logging.warning("PUT response invalid. Ignoring.")
			return

		logging.info("PUT response received: %s", response.payload)

	def _onPostResponse(self, response):
		"""
		Logs a POST response.

		@param response The CoAPthon response, or None on timeout.
		"""
		if not response:
			logging.warning("POST response invalid. Ignoring.")
			return

		logging.info("POST response received: %s", response.payload)

	def _onDeleteResponse(self, response):
		"""
		Logs a DELETE response.

		@param response The CoAPthon response, or None on timeout.
		"""
		if not response:
			logging.warning("DELETE response invalid. Ignoring.")
			return

		logging.info("DELETE response received: %s", response.payload)

	def _onDiscoveryResponse(self, response):
		"""
		Logs the link-format payload from .well-known/core.

		@param response The CoAPthon response, or None on timeout.
		"""
		if not response:
			logging.warning("DISCOVERY response invalid. Ignoring.")
			return

		logging.info("DISCOVERY response received: %s", response.payload)


class HandleActuatorEvent():
	"""
	Callback used by startObserver().

	CoAPthon calls handleActuatorResponse() once for the first response
	and again for each notification. The JSON payload is ActuatorData
	from the GDA's actuator-command resource.

	"""

	def __init__(self, \
		listener: IDataMessageListener = None, \
		resource: ResourceNameEnum = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, \
		requests = None):
		"""
		@param listener Where the decoded ActuatorData is delivered.
		@param resource The resource this observation is for. Also the key
		in the connector's observeRequests map.
		@param requests That map. The latest response is stored there so
		stopObserver() can cancel it.
		"""
		self.listener = listener
		self.resource = resource
		self.observeRequests = requests

		# set once the server's first response arrives, so startObserver() can wait for it
		self.firstResponse = threading.Event()

		if not self.resource:
			self.resource = ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE

	def handleActuatorResponse(self, response):
		"""
		Stores the response and, when the payload is ActuatorData JSON,
		passes it to the listener.

		@param response The CoAPthon response for this notification.
		"""
		if response:
			jsonData = response.payload

			# only while the observation is still registered, so a late
			# notification can't bring back one that was already stopped
			if self.observeRequests is not None and self.resource in self.observeRequests:
				self.observeRequests[self.resource] = response

			self.firstResponse.set()

			logging.info("Received actuator command response to resource %s -> %s", self.resource, jsonData)

			if self.listener:
				try:
					data = DataUtil().jsonToActuatorData(jsonData = jsonData)

					if data:
						self.listener.handleActuatorCommandMessage(data = data)

				except Exception:
					logging.warning("Failed to decode actuator data. Ignoring: %s", jsonData)
