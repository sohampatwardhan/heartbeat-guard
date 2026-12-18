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

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.data.ActuatorData import ActuatorData

class BaseActuatorSimTask():
	"""
	Base class for simulated actuators. Applies ON / OFF commands by
	logging the activation or deactivation, ignores exact repeats of the
	last command / value / state, and returns an ActuatorData response.
	Expected to be invoked from a single thread.

	"""

	def __init__(self, name: str = ConfigConst.NOT_SET, typeID: int = ConfigConst.DEFAULT_ACTUATOR_TYPE, simpleName: str = "Actuator"):
		"""
		Constructor.

		@param name The actuator name.
		@param typeID The actuator type ID; commands with other type IDs are ignored.
		@param simpleName A short display name; the emulator tasks scroll it
		on the LED matrix (e.g. "HVAC ON: 20.0C").
		"""
		self.latestActuatorResponse = ActuatorData(typeID = typeID, name = name)
		self.latestActuatorResponse.setAsResponse()

		self.name = name
		self.typeID = typeID
		self.simpleName = simpleName
		self.lastKnownCommand = ConfigConst.DEFAULT_COMMAND
		self.lastKnownValue = ConfigConst.DEFAULT_VAL
		self.lastKnownState = ""

	def getLatestActuatorResponse(self) -> ActuatorData:
		"""
		Returns the most recent ActuatorData response.

		@return ActuatorData
		"""
		return self.latestActuatorResponse

	def getSimpleName(self) -> str:
		"""
		Returns the short display name of this actuator.

		@return str
		"""
		return self.simpleName

	def updateActuator(self, data: ActuatorData) -> ActuatorData:
		"""
		Applies the actuation command in 'data' if its type ID matches this
		actuator: ON calls _activateActuator(), OFF calls _deactivateActuator().
		A command whose command, value, and state all repeat the previous one
		is ignored.

		@param data The ActuatorData command to apply.
		@return ActuatorData The response (with status code), or None if ignored.
		"""
		if data and self.typeID == data.getTypeID():
			statusCode = ConfigConst.DEFAULT_STATUS

			curCommand = data.getCommand()
			curVal     = data.getValue()
			curState   = data.getStateData()

			# skip a command that matches the last one applied. The starting
			# values match the ActuatorData defaults (COMMAND_OFF, 0.0, ""),
			# so a first OFF command with the default value is also skipped,
			# which is fine because the actuator starts off anyway
			if curCommand == self.lastKnownCommand and curVal == self.lastKnownValue and curState == self.lastKnownState:
				logging.debug( \
					"New actuator command, value and state are repeats. Ignoring: %s %s", \
					str(curCommand), str(curVal))
			else:
				logging.debug( \
					"New actuator command and value to be applied: %s %s", \
					str(curCommand), str(curVal))

				if curCommand == ConfigConst.COMMAND_ON:
					logging.info("Activating actuator...")
					statusCode = self._activateActuator(val = curVal, stateData = curState)
				elif curCommand == ConfigConst.COMMAND_OFF:
					logging.info("Deactivating actuator...")
					statusCode = self._deactivateActuator(val = curVal, stateData = curState)
				else:
					logging.warning("ActuatorData command is unknown. Ignoring: %s", str(curCommand))
					statusCode = -1

				# saved even when the command failed or was unknown, so an
				# identical retry is skipped as a repeat
				self.lastKnownCommand = curCommand
				self.lastKnownValue = curVal
				self.lastKnownState = curState

				actuatorResponse = ActuatorData()
				actuatorResponse.updateData(data)
				actuatorResponse.setStatusCode(statusCode)
				actuatorResponse.setAsResponse()

				self.latestActuatorResponse.updateData(actuatorResponse)

				return actuatorResponse

		return None

	def _activateActuator(self, val: float = ConfigConst.DEFAULT_VAL, stateData: str = None) -> int:
		"""
		Simulates turning the actuator ON by logging the value. Sub-classes
		may override for actuator-specific behavior.

		@param val The actuation activation value to process.
		@param stateData The string state data to use in processing the command.
		@return int The status code (0 on success).
		"""
		msg = "\n*******"
		msg = msg + "\n* O N *"
		msg = msg + "\n*******"
		msg = msg + "\n" + self.name + " VALUE -> " + str(val) + "\n======="

		logging.info("Simulating %s actuator ON: %s", self.name, msg)

		return 0

	def _deactivateActuator(self, val: float = ConfigConst.DEFAULT_VAL, stateData: str = None) -> int:
		"""
		Simulates turning the actuator OFF by logging a message. Sub-classes
		may override for actuator-specific behavior.

		@param val The actuation activation value to process.
		@param stateData The string state data to use in processing the command.
		@return int The status code (0 on success).
		"""
		msg = "\n*******"
		msg = msg + "\n* OFF *"
		msg = msg + "\n*******"

		logging.info("Simulating %s actuator OFF: %s", self.name, msg)

		return 0
