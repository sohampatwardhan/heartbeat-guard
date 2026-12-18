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

from programmingtheiot.cda.sim.BaseSensorSimTask import BaseSensorSimTask
from programmingtheiot.cda.sim.SensorDataGenerator import SensorDataGenerator

class TemperatureSensorSimTask(BaseSensorSimTask):
	"""
	Simulated indoor temperature sensor. Uses the provided data set, or
	random values within the normal indoor temperature range.

	"""

	def __init__(self, dataSet = None):
		"""
		Constructor.

		@param dataSet Optional SensorDataSet of simulated temperature values.
		"""
		super( \
			TemperatureSensorSimTask, self).__init__( \
				name = ConfigConst.TEMP_SENSOR_NAME, \
				typeID = ConfigConst.TEMP_SENSOR_TYPE, \
				dataSet = dataSet, \
				minVal = SensorDataGenerator.LOW_NORMAL_INDOOR_TEMP, \
				maxVal = SensorDataGenerator.HI_NORMAL_INDOOR_TEMP)
