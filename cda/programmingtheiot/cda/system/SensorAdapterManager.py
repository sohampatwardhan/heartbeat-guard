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

from importlib import import_module

from apscheduler.schedulers.background import BackgroundScheduler

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.IDataMessageListener import IDataMessageListener

from programmingtheiot.cda.sim.SensorDataGenerator import SensorDataGenerator
from programmingtheiot.cda.sim.EnergyHeartbeatSensor import EnergyHeartbeatSensor, ScenarioSensor
from programmingtheiot.cda.sim.HumiditySensorSimTask import HumiditySensorSimTask
from programmingtheiot.cda.sim.TemperatureSensorSimTask import TemperatureSensorSimTask
from programmingtheiot.cda.sim.PressureSensorSimTask import PressureSensorSimTask

class SensorAdapterManager(object):
	"""
	Manages the CDA's sensor tasks. On each poll cycle (via APScheduler) it
	generates humidity, temperature, and pressure or power telemetry, tags each
	reading with the device location ID, and forwards it to the
	IDataMessageListener. Uses simulated sensors, or SenseHAT emulator
	sensors when enableEmulator is True.

	"""

	def __init__(self):
		"""
		Constructor. Reads the poll rate, emulator flag, and location ID from
		the ConstrainedDevice configuration section, creates the background
		scheduler, and initializes the sensor tasks.
		"""
		self.configUtil = ConfigUtil()

		self.pollRate     = \
			self.configUtil.getInteger( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.POLL_CYCLES_KEY, defaultVal = ConfigConst.DEFAULT_POLL_CYCLES)

		self.useEmulator  = \
			self.configUtil.getBoolean( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.ENABLE_EMULATOR_KEY)

		self.locationID   = \
			self.configUtil.getProperty( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.DEVICE_LOCATION_ID_KEY, defaultVal = ConfigConst.NOT_SET)

		if self.pollRate <= 0:
			self.pollRate = ConfigConst.DEFAULT_POLL_CYCLES

		# one job instance at a time; coalesce missed runs and allow a 15 s misfire grace period
		self.scheduler = BackgroundScheduler()
		self.scheduler.add_job( \
			self.handleTelemetry, 'interval', seconds = self.pollRate, max_instances = 1, coalesce = True, misfire_grace_time = 15)

		self.dataMsgListener = None
		self.dataGenerator   = None
		self.humidityAdapter = None
		self.pressureAdapter = None
		self.tempAdapter     = None

		self._initEnvironmentalSensorTasks()
		if self.configUtil.getBoolean(ConfigConst.CONSTRAINED_DEVICE, "enableEnergyHeartbeat"):
			self.pressureAdapter = EnergyHeartbeatSensor()
			if self.configUtil.getBoolean(ConfigConst.CONSTRAINED_DEVICE, "enableEnergyDemoProfile"):
				self.humidityAdapter = ScenarioSensor(ConfigConst.HUMIDITY_SENSOR_NAME,
					ConfigConst.HUMIDITY_SENSOR_TYPE, (25, 25, 25, 43, 43, 43, 43, 43))
				self.tempAdapter = ScenarioSensor(ConfigConst.TEMP_SENSOR_NAME,
					ConfigConst.TEMP_SENSOR_TYPE, (22, 23, 21, 19, 19, 17, 17, 19))

	def handleTelemetry(self):
		"""
		Generates telemetry from each sensor task, sets the location ID on
		each SensorData, and passes each one to the data message listener.
		Invoked by the scheduler every pollRate seconds.
		"""
		for adapter in (self.humidityAdapter, self.pressureAdapter, self.tempAdapter):
			if not adapter:
				continue

			sensorData = adapter.generateTelemetry()
			# BaseIotData already sets this from the config; set it again so
			# the manager's location ID is used if the two ever differ
			sensorData.setLocationID(self.locationID)

			logging.info('Generated %s data: %s', adapter.getName(), str(sensorData))

			if self.dataMsgListener:
				self.dataMsgListener.handleSensorMessage(sensorData)

	def setDataMessageListener(self, listener: IDataMessageListener) -> bool:
		"""
		Sets the listener that receives each generated SensorData.

		@param listener The IDataMessageListener instance.
		@return bool True if the listener was set; False if invalid.
		"""
		if listener:
			self.dataMsgListener = listener
			return True

		return False

	def startManager(self) -> bool:
		"""
		Starts the scheduler so telemetry is generated each poll cycle.

		@return bool True if started; False if already running.
		"""
		logging.info("Starting SensorAdapterManager...")

		if not self.scheduler.running:
			self.scheduler.start()
			logging.info("Started SensorAdapterManager.")
			return True
		else:
			logging.info("SensorAdapterManager scheduler already started. Ignoring.")
			return False

	def stopManager(self) -> bool:
		"""
		Stops the scheduler.

		@return bool True if stopped; False if it was already stopped.
		"""
		logging.info("Stopping SensorAdapterManager...")

		try:
			self.scheduler.shutdown()
			logging.info("Stopped SensorAdapterManager.")
			return True
		except:
			logging.info("SensorAdapterManager scheduler already stopped. Ignoring.")
			return False

	def _initEnvironmentalSensorTasks(self):
		"""
		Creates the humidity, pressure, and temperature sensor tasks. Reads
		the configured floor / ceiling for each sensor type. When not using
		the emulator, generates a daily data set from those limits and
		creates the simulator tasks. When using the emulator, dynamically
		loads the SenseHAT emulator tasks, so pisense is only imported in
		that mode.
		"""
		humidityFloor   = \
			self.configUtil.getFloat( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.HUMIDITY_SIM_FLOOR_KEY, defaultVal = SensorDataGenerator.LOW_NORMAL_ENV_HUMIDITY)
		humidityCeiling = \
			self.configUtil.getFloat( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.HUMIDITY_SIM_CEILING_KEY, defaultVal = SensorDataGenerator.HI_NORMAL_ENV_HUMIDITY)

		pressureFloor   = \
			self.configUtil.getFloat( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.PRESSURE_SIM_FLOOR_KEY, defaultVal = SensorDataGenerator.LOW_NORMAL_ENV_PRESSURE)
		pressureCeiling = \
			self.configUtil.getFloat( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.PRESSURE_SIM_CEILING_KEY, defaultVal = SensorDataGenerator.HI_NORMAL_ENV_PRESSURE)

		tempFloor       = \
			self.configUtil.getFloat( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.TEMP_SIM_FLOOR_KEY, defaultVal = SensorDataGenerator.LOW_NORMAL_INDOOR_TEMP)
		tempCeiling     = \
			self.configUtil.getFloat( \
				section = ConfigConst.CONSTRAINED_DEVICE, key = ConfigConst.TEMP_SIM_CEILING_KEY, defaultVal = SensorDataGenerator.HI_NORMAL_INDOOR_TEMP)

		if not self.useEmulator:
			# useSeconds = False makes one data point per minute of the day
			# (1440 entries) instead of one per second
			self.dataGenerator = SensorDataGenerator()

			humidityData = \
				self.dataGenerator.generateDailyEnvironmentHumidityDataSet( \
					minValue = humidityFloor, maxValue = humidityCeiling, useSeconds = False)
			pressureData = \
				self.dataGenerator.generateDailyEnvironmentPressureDataSet( \
					minValue = pressureFloor, maxValue = pressureCeiling, useSeconds = False)
			tempData     = \
				self.dataGenerator.generateDailyIndoorTemperatureDataSet( \
					minValue = tempFloor, maxValue = tempCeiling, useSeconds = False)

			self.humidityAdapter = HumiditySensorSimTask(dataSet = humidityData)
			self.pressureAdapter = PressureSensorSimTask(dataSet = pressureData)
			self.tempAdapter     = TemperatureSensorSimTask(dataSet = tempData)
		else:
			logging.info("SensorAdapterManager using SenseHAT emulator sensors.")

			heModule = import_module('programmingtheiot.cda.emulated.HumiditySensorEmulatorTask', 'HumiditySensorEmulatorTask')
			heClazz  = getattr(heModule, 'HumiditySensorEmulatorTask')
			self.humidityAdapter = heClazz()

			peModule = import_module('programmingtheiot.cda.emulated.PressureSensorEmulatorTask', 'PressureSensorEmulatorTask')
			peClazz  = getattr(peModule, 'PressureSensorEmulatorTask')
			self.pressureAdapter = peClazz()

			teModule = import_module('programmingtheiot.cda.emulated.TemperatureSensorEmulatorTask', 'TemperatureSensorEmulatorTask')
			teClazz  = getattr(teModule, 'TemperatureSensorEmulatorTask')
			self.tempAdapter     = teClazz()
