"""Generate a simulated power reading with device liveness metadata."""

from uuid import uuid4

from programmingtheiot.data.SensorData import SensorData


class EnergyHeartbeatSensor:
    """Represent a cycling simulated load in watts, with one sequence per boot."""

    NAME = "power-watts"
    _PROFILE = (105, 118, 131, 149, 167, 153, 138, 120)

    def __init__(self):
        """Start an independent sequence for this sensor instance."""
        self._session = uuid4().hex
        self._sequence = 0

    def getName(self) -> str:
        """Return the variable label used by the gateway and cloud."""
        return self.NAME

    def generateTelemetry(self) -> SensorData:
        """Return the next power sample with a session ID and sequence number."""
        index = self._sequence
        self._sequence += 1
        data = SensorData(name=self.NAME)
        data.setValue(self._PROFILE[index % len(self._PROFILE)])
        data.heartbeatSession = self._session
        data.heartbeatSequence = self._sequence
        return data


class ScenarioSensor:
    """Cycle a labeled synthetic sensor profile for the lab demonstration."""

    def __init__(self, name: str, type_id: int, values: tuple):
        """Set the sensor identity and repeating values for this run."""
        if not values:
            raise ValueError("A non-empty profile is required")
        self._name = name
        self._type_id = type_id
        self._values = values
        self._index = 0

    def getName(self) -> str:
        """Return the original course sensor name."""
        return self._name

    def generateTelemetry(self) -> SensorData:
        """Return one simulated observation and advance the profile."""
        data = SensorData(typeID=self._type_id, name=self._name)
        data.setValue(self._values[self._index % len(self._values)])
        self._index += 1
        return data
