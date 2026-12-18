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

class SensorData(BaseIotData):
	"""
	Data container for a single sensor reading (e.g., temperature,
	humidity, or pressure), carrying a float value in addition to the
	shared properties defined in BaseIotData.

	"""

	def __init__(self, typeID: int = ConfigConst.DEFAULT_SENSOR_TYPE, name = ConfigConst.NOT_SET, d = None):
		"""
		Constructor.

		@param typeID The sensor type ID (see ConfigConst).
		@param name The sensor name.
		@param d Optional dict used to initialize the base properties.
		"""
		super(SensorData, self).__init__(name = name, typeID = typeID, d = d)

		self.value = ConfigConst.DEFAULT_VAL

	def getSensorType(self) -> int:
		"""
		Returns the sensor type to the caller.

		@return int
		"""
		return self.getTypeID()

	def getValue(self) -> float:
		"""
		Returns the current sensor value.

		@return float
		"""
		return self.value

	def setValue(self, newVal: float):
		"""
		Sets the sensor value and updates the time stamp.

		@param newVal The new sensor value.
		"""
		self.value = newVal
		self.updateTimeStamp()

	def __str__(self):
		"""
		Returns a string representation of this instance, including its value.

		@return str
		"""
		return '{},{}={}'.format(super(SensorData, self).__str__(), ConfigConst.VALUE_PROP, self.value)

	def _handleUpdateData(self, data):
		"""
		Copies the value from another SensorData instance. Invoked by
		BaseIotData.updateData(); non-SensorData instances are ignored.

		@param data The SensorData instance to copy from.
		"""
		if data and isinstance(data, SensorData):
			self.value = data.getValue()
