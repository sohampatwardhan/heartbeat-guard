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

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.data.BaseIotData import BaseIotData

class ActuatorData(BaseIotData):
	"""
	Data container for an actuation command or response. Carries a
	command (e.g., ON / OFF), a float value, string-based state data,
	and a flag indicating whether the instance is a response.

	"""

	def __init__(self, typeID: int = ConfigConst.DEFAULT_ACTUATOR_TYPE, name = ConfigConst.NOT_SET, d = None):
		"""
		Constructor.

		@param typeID The actuator type ID (see ConfigConst).
		@param name The actuator name.
		@param d Optional dict used to initialize the base properties.
		"""
		super(ActuatorData, self).__init__(name = name, typeID = typeID, d = d)

		self.value = ConfigConst.DEFAULT_VAL
		self.command = ConfigConst.DEFAULT_COMMAND
		self.stateData = ""
		self.isResponse = False

	def getCommand(self) -> int:
		"""
		Returns the actuation command.

		@return int
		"""
		return self.command

	def getStateData(self) -> str:
		"""
		Returns the string-based state data.

		@return str
		"""
		return self.stateData

	def getValue(self) -> float:
		"""
		Returns the actuation value.

		@return float
		"""
		return self.value

	def isResponseFlagEnabled(self) -> bool:
		"""
		Returns True if this instance is an actuation response.

		@return bool
		"""
		return self.isResponse

	def setCommand(self, command: int):
		"""
		Sets the actuation command and updates the time stamp.

		@param command The command (e.g., ConfigConst.COMMAND_ON).
		"""
		self.command = command
		self.updateTimeStamp()

	def setAsResponse(self):
		"""
		Flags this instance as an actuation response and updates the time stamp.
		"""
		self.isResponse = True
		self.updateTimeStamp()

	def setStateData(self, stateData: str):
		"""
		Sets the state data if valid and updates the time stamp.

		@param stateData The state data string.
		"""
		if stateData:
			self.stateData = stateData
			self.updateTimeStamp()

	def setValue(self, val: float):
		"""
		Sets the actuation value and updates the time stamp.

		@param val The actuation value.
		"""
		self.value = val
		self.updateTimeStamp()

	def __str__(self):
		"""
		Returns a string representation of this instance, including
		its command, value, state data, and response flag.

		@return str
		"""
		return '{},{}={},{}={},{}={},{}={}'.format(
			super(ActuatorData, self).__str__(),
			ConfigConst.COMMAND_PROP, self.command,
			ConfigConst.VALUE_PROP, self.value,
			ConfigConst.STATE_DATA_PROP, self.stateData,
			ConfigConst.IS_RESPONSE_PROP, self.isResponse)

	def _handleUpdateData(self, data):
		"""
		Copies the command, value, state data, and response flag from
		another ActuatorData instance. Invoked by BaseIotData.updateData();
		non-ActuatorData instances are ignored.

		@param data The ActuatorData instance to copy from.
		"""
		if data and isinstance(data, ActuatorData):
			self.command = data.getCommand()
			self.stateData = data.getStateData()
			self.value = data.getValue()
			self.isResponse = data.isResponseFlagEnabled()
