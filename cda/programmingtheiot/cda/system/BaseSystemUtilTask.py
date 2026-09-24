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

class BaseSystemUtilTask():
	"""
	Shell implementation representation of class for student implementation.
	
	"""
	
	def __init__(self, name = ConfigConst.NOT_SET, typeID = ConfigConst.DEFAULT_SENSOR_TYPE):
		"""
		Constructor. Stores the task name and type ID.
		"""
		self.name = name
		self.typeID = typeID

	def getName(self) -> str:
		"""
		Returns the name of this telemetry task.
		"""
		return self.name

	def getTypeID(self) -> int:
		"""
		Returns the type ID of this telemetry task.
		"""
		return self.typeID

	def getTelemetryValue(self) -> float:
		"""
		Template method - overridden by each subclass to return its telemetry value.
		"""
		pass
	