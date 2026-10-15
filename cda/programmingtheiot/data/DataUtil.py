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

import json
import logging

from decimal import Decimal
from json import JSONEncoder

from programmingtheiot.data.ActuatorData import ActuatorData
from programmingtheiot.data.SensorData import SensorData
from programmingtheiot.data.SystemPerformanceData import SystemPerformanceData

class DataUtil():
	"""
	Converts ActuatorData, SensorData and SystemPerformanceData to and
	from JSON. JSON property names are the attribute names – these match
	the GDA's Java fields, so each app can read the other's data.

	"""

	def __init__(self, encodeToUtf8 = False):
		"""
		Constructor.

		@param encodeToUtf8 If True, the *ToJson() methods return compact
		UTF-8 bytes instead of an indented JSON string.
		"""
		self.encodeToUtf8 = encodeToUtf8

		logging.info("Created DataUtil instance.")

	def actuatorDataToJson(self, data: ActuatorData = None, useDecForFloat: bool = False):
		"""
		Converts an ActuatorData instance to JSON.

		@param data The ActuatorData to convert.
		@param useDecForFloat Not used on encode (Decimal is written as a number).
		@return The JSON string (or UTF-8 bytes), or an empty string if data is None.
		"""
		if not data:
			logging.debug("ActuatorData is null. Returning empty string.")
			return ""

		logging.debug("Encoding ActuatorData to JSON [pre]  --> %s", str(data))

		jsonData = self._generateJsonData(obj = data, useDecForFloat = useDecForFloat)

		logging.debug("Encoding ActuatorData to JSON [post] --> %s", str(jsonData))

		return jsonData

	def sensorDataToJson(self, data: SensorData = None, useDecForFloat: bool = False):
		"""
		Converts a SensorData instance to JSON.

		@param data The SensorData to convert.
		@param useDecForFloat Not used on encode (Decimal is written as a number).
		@return The JSON string (or UTF-8 bytes), or an empty string if data is None.
		"""
		if not data:
			logging.debug("SensorData is null. Returning empty string.")
			return ""

		logging.debug("Encoding SensorData to JSON [pre]  --> %s", str(data))

		jsonData = self._generateJsonData(obj = data, useDecForFloat = useDecForFloat)

		logging.debug("Encoding SensorData to JSON [post] --> %s", str(jsonData))

		return jsonData

	def systemPerformanceDataToJson(self, data: SystemPerformanceData = None, useDecForFloat: bool = False):
		"""
		Converts a SystemPerformanceData instance to JSON.

		@param data The SystemPerformanceData to convert.
		@param useDecForFloat Not used on encode (Decimal is written as a number).
		@return The JSON string (or UTF-8 bytes), or an empty string if data is None.
		"""
		if not data:
			logging.debug("SystemPerformanceData is null. Returning empty string.")
			return ""

		logging.debug("Encoding SystemPerformanceData to JSON [pre]  --> %s", str(data))

		jsonData = self._generateJsonData(obj = data, useDecForFloat = useDecForFloat)

		logging.debug("Encoding SystemPerformanceData to JSON [post] --> %s", str(jsonData))

		return jsonData

	def jsonToActuatorData(self, jsonData: str = None, useDecForFloat: bool = False):
		"""
		Converts JSON to a new ActuatorData instance.

		@param jsonData The JSON string to convert.
		@param useDecForFloat If True, floats are parsed as Decimal.
		@return ActuatorData, or None if jsonData is None or empty.
		"""
		if not jsonData:
			logging.warning("JSON data is empty or null. Returning null.")
			return None

		logging.debug("Converting JSON to ActuatorData [pre]  --> %s", str(jsonData))

		jsonStruct = self._formatDataAndLoadDictionary(jsonData, useDecForFloat = useDecForFloat)
		ad = ActuatorData()
		self._updateIotData(jsonStruct, ad)

		logging.debug("Converted JSON to ActuatorData [post] --> %s", str(ad))

		return ad

	def jsonToSensorData(self, jsonData: str = None, useDecForFloat: bool = False):
		"""
		Converts JSON to a new SensorData instance.

		@param jsonData The JSON string to convert.
		@param useDecForFloat If True, floats are parsed as Decimal.
		@return SensorData, or None if jsonData is None or empty.
		"""
		if not jsonData:
			logging.warning("JSON data is empty or null. Returning null.")
			return None

		logging.debug("Converting JSON to SensorData [pre]  --> %s", str(jsonData))

		jsonStruct = self._formatDataAndLoadDictionary(jsonData, useDecForFloat = useDecForFloat)
		sd = SensorData()
		self._updateIotData(jsonStruct, sd)

		logging.debug("Converted JSON to SensorData [post] --> %s", str(sd))

		return sd

	def jsonToSystemPerformanceData(self, jsonData: str = None, useDecForFloat: bool = False):
		"""
		Converts JSON to a new SystemPerformanceData instance.

		@param jsonData The JSON string to convert.
		@param useDecForFloat If True, floats are parsed as Decimal.
		@return SystemPerformanceData, or None if jsonData is None or empty.
		"""
		if not jsonData:
			logging.warning("JSON data is empty or null. Returning null.")
			return None

		logging.debug("Converting JSON to SystemPerformanceData [pre]  --> %s", str(jsonData))

		jsonStruct = self._formatDataAndLoadDictionary(jsonData, useDecForFloat = useDecForFloat)
		spd = SystemPerformanceData()
		self._updateIotData(jsonStruct, spd)

		logging.debug("Converted JSON to SystemPerformanceData [post] --> %s", str(spd))

		return spd

	def _formatDataAndLoadDictionary(self, jsonData: str, useDecForFloat: bool = False) -> dict:
		"""
		Swaps Python-style quotes and booleans for JSON ones, then loads
		the string into a dict.

		@param jsonData The JSON string (or UTF-8 bytes) to load.
		@param useDecForFloat If True, floats are parsed as Decimal.
		@return dict
		"""
		if isinstance(jsonData, (bytes, bytearray)):
			jsonData = jsonData.decode('utf-8')

		# accept str(dict)-style input too, e.g. {'hasError': False}
		jsonData = jsonData.replace("\'", "\"").replace('False', 'false').replace('True', 'true')

		if useDecForFloat:
			return json.loads(jsonData, parse_float = Decimal)

		return json.loads(jsonData)

	def _generateJsonData(self, obj, useDecForFloat: bool = False):
		"""
		Encodes the object's attributes as JSON using JsonDataEncoder.

		@param obj The data container to encode.
		@param useDecForFloat Unused; JsonDataEncoder writes Decimal as a number.
		@return The indented JSON string, or compact UTF-8 bytes if
		encodeToUtf8 was set in the constructor.
		"""
		# json.dumps already writes double quotes and lower-case true / false
		# – no replace needed here (unlike the decode path)
		if self.encodeToUtf8:
			return json.dumps(obj, cls = JsonDataEncoder).encode('utf8')

		return json.dumps(obj, cls = JsonDataEncoder, indent = 4)

	def _updateIotData(self, jsonStruct, obj):
		"""
		Copies each key in jsonStruct that matches one of obj's attributes
		onto obj. Keys with no matching attribute are logged and skipped.

		@param jsonStruct The dict loaded from JSON.
		@param obj The data container to update.
		"""
		varStruct = vars(obj)

		for key in jsonStruct:
			if key in varStruct:
				setattr(obj, key, jsonStruct[key])
			else:
				logging.warning("JSON data contains key not mappable to object: %s", key)

class JsonDataEncoder(JSONEncoder):
	"""
	Convenience class to facilitate JSON encoding of an object that
	can be converted to a dict.

	"""
	def default(self, o):
		"""
		Returns o as something json.dumps can write: a float for Decimal,
		otherwise the object's attribute dict.

		@param o The object to convert.
		@return float or dict
		"""
		if isinstance(o, Decimal):
			return float(o)

		return o.__dict__
