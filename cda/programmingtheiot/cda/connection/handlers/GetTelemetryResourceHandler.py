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
CoAP resource that serves the latest SensorData for one sensor name.

A GET returns the cached reading as JSON. When DeviceDataManager pushes a
new reading through onSensorDataUpdate(), any CoAP observer is notified.
PUT, POST and DELETE are accepted and logged; they do not change the
cached reading.
"""

import logging

from coapthon import defines
from coapthon.resources.resource import Resource

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.IDataMessageListener import IDataMessageListener
from programmingtheiot.common.ITelemetryDataListener import ITelemetryDataListener

from programmingtheiot.data.DataUtil import DataUtil
from programmingtheiot.data.SensorData import SensorData

class GetTelemetryResourceHandler(Resource, ITelemetryDataListener):
	"""
	Observable CoAP resource for one named SensorData reading.

	Extends CoAPthon's Resource so the server can route requests to it, and
	implements ITelemetryDataListener so DeviceDataManager can push a new
	reading into the resource. One instance is registered per sensor name
	(temperature, humidity, pressure).

	"""

	def __init__(self, name: str = ConfigConst.SENSOR_MSG, coap_server = None, dataMsgListener: IDataMessageListener = None):
		"""
		Creates the resource and, when a listener is given, registers this
		handler under `name` so only that sensor's updates are pushed here.

		@param name The sensor name, matching SensorData.getName().
		@param coap_server The CoAP server that owns this resource, used to
		notify observers.
		@param dataMsgListener DeviceDataManager, or None in a unit test that
		registers the listener itself.
		"""
		super(GetTelemetryResourceHandler, self).__init__( \
			name, coap_server, visible = True, observable = True, allow_children = True)

		self.pollCycles = \
			ConfigUtil().getInteger( \
				section = ConfigConst.CONSTRAINED_DEVICE, \
				key = ConfigConst.POLL_CYCLES_KEY, \
				defaultVal = ConfigConst.DEFAULT_POLL_CYCLES)

		self.dataUtil = DataUtil()
		self.sensorData = SensorData()

		self.dataMsgListener = dataMsgListener

		# register with DeviceDataManager so it can push updates
		if self.dataMsgListener:
			self.dataMsgListener.setTelemetryDataListener(name = name, listener = self)

		# for testing
		self.payload = "GetSensorData"

	def render_GET_advanced(self, request, response):
		"""
		Handles a GET by returning the latest SensorData as JSON.

		@param request The incoming CoAP request.
		@param response The response CoAPthon has started to fill in.
		@return tuple This resource and the completed response.
		"""
		if request:
			response.code = defines.Codes.CONTENT.number

			if not self.sensorData:
				response.code = defines.Codes.EMPTY.number
				self.sensorData = SensorData()

			jsonData = self.dataUtil.sensorDataToJson(self.sensorData)

			logging.info("Latest SensorData JSON: " + jsonData)

			response.payload = (defines.Content_types["application/json"], jsonData)
			response.max_age = self.pollCycles

			# 'changed' is set by onSensorDataUpdate(); a GET itself
			# is not a new observation
			self.changed = False

		return self, response

	def render_PUT_advanced(self, request, response):
		"""
		Accepts a PUT, logs the payload, and answers 2.04 Changed.
		The cached sensor reading is left as it is.

		@param request The incoming CoAP request.
		@param response The response CoAPthon has started to fill in.
		@return tuple This resource and the completed response.
		"""
		if request:
			logging.info("PUT received on telemetry resource. Payload: %s", str(request.payload))

			response.code = defines.Codes.CHANGED.number

		return self, response

	def render_POST_advanced(self, request, response):
		"""
		Accepts a POST, logs the payload, and answers 2.01 Created.
		The cached sensor reading is left as it is.

		@param request The incoming CoAP request.
		@param response The response CoAPthon has started to fill in.
		@return tuple This resource and the completed response.
		"""
		if request:
			logging.info("POST received on telemetry resource. Payload: %s", str(request.payload))

			response.code = defines.Codes.CREATED.number

		return self, response

	def render_DELETE_advanced(self, request, response):
		"""
		Accepts a DELETE, logs it, and answers 2.02 Deleted.
		The resource stays registered; this does not remove it from the server.

		@param request The incoming CoAP request.
		@param response The response CoAPthon has started to fill in.
		@return tuple This resource and the completed response.
		"""
		if request:
			logging.info("DELETE received on telemetry resource. Payload: %s", str(request.payload))

			response.code = defines.Codes.DELETED.number

		return self, response

	def onSensorDataUpdate(self, data: SensorData) -> bool:
		"""
		Stores a new sensor reading and notifies CoAP observers.

		CoAPthon only advances the observe sequence itself for PUT and POST,
		so this method bumps observe_count and calls notify() directly.

		@param data The new SensorData reading.
		@return bool True if the reading was stored; False if data was None.
		"""
		if not data:
			return False

		self.sensorData = data

		self.changed = True
		self.observe_count += 1

		if self._coap_server:
			self._coap_server.notify(self)

		return True
