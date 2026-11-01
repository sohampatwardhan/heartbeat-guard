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
CoAP resource that accepts an actuation command from the GDA.

A PUT carries a JSON ActuatorData command. The handler asks
DeviceDataManager to run it and returns the actuator's response as JSON.
GET, POST and DELETE are logged and rejected with 4.05 Method Not Allowed,
because an actuation command is a PUT.
"""

import logging

from coapthon import defines
from coapthon.resources.resource import Resource

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.IDataMessageListener import IDataMessageListener

from programmingtheiot.data.DataUtil import DataUtil
from programmingtheiot.data.ActuatorData import ActuatorData

class UpdateActuatorResourceHandler(Resource):
	"""
	CoAP resource for one actuator command path, such as
	PIOT/ConstrainedDevice/ActuatorCmd/HvacActuator.

	"""

	def __init__(self, name: str = ConfigConst.ACTUATOR_CMD, coap_server = None, dataMsgListener: IDataMessageListener = None):
		"""
		Creates a non-observable resource. Actuation is a one-shot PUT,
		not a value the GDA observes.

		@param name The actuator name used as the last path segment.
		@param coap_server The CoAP server that owns this resource.
		@param dataMsgListener DeviceDataManager, which runs the command.
		"""
		super(UpdateActuatorResourceHandler, self).__init__( \
			name, coap_server, visible = True, observable = False, allow_children = True)

		self.pollCycles = \
			ConfigUtil().getInteger( \
				section = ConfigConst.CONSTRAINED_DEVICE, \
				key = ConfigConst.POLL_CYCLES_KEY, \
				defaultVal = ConfigConst.DEFAULT_POLL_CYCLES)

		self.dataMsgListener = dataMsgListener
		self.dataUtil = DataUtil()

	def render_GET_advanced(self, request, response):
		"""
		Logs a GET and answers 4.05 Method Not Allowed.

		@param request The incoming CoAP request.
		@param response The response CoAPthon has started to fill in.
		@return tuple This resource and the completed response.
		"""
		if request:
			logging.info("GET received on actuator resource. Actuator commands use PUT.")

			response.code = defines.Codes.METHOD_NOT_ALLOWED.number

		return self, response

	def render_PUT_advanced(self, request, response):
		"""
		Handles a PUT actuation command.

		The payload is JSON ActuatorData. DeviceDataManager runs the command
		and the actuator's response is returned as JSON. A missing listener
		is 5.03 Service Unavailable. A payload that is not ActuatorData JSON
		is 4.00 Bad Request. A command the actuator manager does not run is
		4.12 Precondition Failed.

		@param request The incoming CoAP request.
		@param response The response CoAPthon has started to fill in.
		@return tuple This resource and the completed response.
		"""
		if request:
			logging.info("PUT received on actuator resource. Payload: %s", str(request.payload))

			if not self.dataMsgListener:
				logging.warning("No data message listener set. Can't process actuation command.")
				response.code = defines.Codes.SERVICE_UNAVAILABLE.number

				return self, response

			try:
				# CoAPthon decodes the payload as UTF-8; bytes are also accepted
				payload = request.payload

				if isinstance(payload, bytes):
					payload = payload.decode('utf-8')

				actuatorCmdData = self.dataUtil.jsonToActuatorData(payload)
			except Exception:
				logging.warning("Failed to convert actuation command. Ignoring: %s", str(request.payload))
				response.code = defines.Codes.BAD_REQUEST.number

				return self, response

			response.payload = self._createResponse(response = response, data = actuatorCmdData)
			response.max_age = self.pollCycles

		return self, response

	def render_POST_advanced(self, request, response):
		"""
		Logs a POST and answers 4.05 Method Not Allowed.

		@param request The incoming CoAP request.
		@param response The response CoAPthon has started to fill in.
		@return tuple This resource and the completed response.
		"""
		if request:
			logging.info("POST received on actuator resource. Payload: %s", str(request.payload))

			response.code = defines.Codes.METHOD_NOT_ALLOWED.number

		return self, response

	def render_DELETE_advanced(self, request, response):
		"""
		Logs a DELETE and answers 4.05 Method Not Allowed.

		@param request The incoming CoAP request.
		@param response The response CoAPthon has started to fill in.
		@return tuple This resource and the completed response.
		"""
		if request:
			logging.info("DELETE received on actuator resource. Payload: %s", str(request.payload))

			response.code = defines.Codes.METHOD_NOT_ALLOWED.number

		return self, response

	def _createResponse(self, response = None, data: ActuatorData = None) -> tuple:
		"""
		Runs the actuation command and builds the JSON response payload.

		When the actuator manager returns nothing, a copy of the command is
		sent back with status code -1 and the response flag set, and the
		CoAP code is 4.12 Precondition Failed. Otherwise the code is 2.04
		Changed.

		@param response The CoAP response whose code this method sets.
		@param data The ActuatorData command parsed from the PUT payload.
		@return tuple The (content type, JSON) pair stored on response.payload.
		"""
		actuatorResponseData = self.dataMsgListener.handleActuatorCommandMessage(data)

		# DeviceDataManager returns ActuatorData. The default test listener
		# returns True, which is not a response payload, so only an
		# ActuatorData instance counts as success.
		if not isinstance(actuatorResponseData, ActuatorData):
			actuatorResponseData = ActuatorData()
			actuatorResponseData.updateData(data)
			actuatorResponseData.setAsResponse()
			actuatorResponseData.setStatusCode(-1)

			response.code = defines.Codes.PRECONDITION_FAILED.number
		else:
			response.code = defines.Codes.CHANGED.number

		jsonData = self.dataUtil.actuatorDataToJson(actuatorResponseData)

		return (defines.Content_types["application/json"], jsonData)
