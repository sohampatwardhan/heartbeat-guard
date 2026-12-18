# Constrained Device Application (Connected Devices)

## Lab Module 12 - Semester Project - CDA Components

Be sure to implement all the PIOT-CDA-* issues (requirements) listed at [PIOT-INF-12-001 - Lab Module 12](https://github.com/orgs/programming-the-iot/projects/1#column-10488565).

### Description

>[!NOTE]
> Include two full paragraphs describing your implementation approach by answering the questions listed below.

**What does your implementation do?**

The CDA is the simulated home-energy device in my semester project. It sends power (W), temperature and humidity readings, along with its CPU and memory use, to the GDA over MQTT with TLS. Each power reading carries a session ID and a sequence number, so the gateway can tell a new reading from a repeat, a gap, or silence. The CDA publishes and subscribes under its own device ID (`constraineddevice001`), so the gateway can tell devices apart and command each one separately. The CDA runs its own temperature rule, which switches the simulated HVAC when the temperature leaves 18–20 °C. It also applies commands the gateway sends it: the simulated humidifier (from the gateway's humidity rule), the simulated LED (from the Ubidots power event, relayed by the gateway), and HVAC OFF when the gateway raises a freshness ALERT. It reports an `ActuatorData` response for each command it applies.

**How does your implementation work?**

When `enableEnergyHeartbeat` is on, `SensorAdapterManager` puts an `EnergyHeartbeatSensor` in place of the pressure sensor. That sensor makes a random session ID (`uuid4`) when it is created, increments its sequence number on every `generateTelemetry()` call, and cycles through a fixed 105–167 W profile. The session ID and sequence number are set as `heartbeatSession` and `heartbeatSequence` on the `SensorData`. `DataUtil` writes an object's attribute dictionary to JSON, so both fields go to the gateway with no change to `SensorData`. With `enableEnergyDemoProfile`, two `ScenarioSensor` instances replace the humidity and temperature simulators with short repeating profiles, so the local, gateway and cloud thresholds are all crossed during a run. `ActuatorAdapterManager` adds a simulated LED (`BaseActuatorSimTask`) beside the humidifier and HVAC simulators. `MqttClientConnector` reads `deviceLocationID` from `[ConstrainedDevice]` and uses `createTopicName()` to build every topic as `PIOT/<deviceLocationID>/<type>`. It publishes to `SensorMsg`, `SystemPerfMsg` and `ActuatorResponse`, and subscribes only to its own `ActuatorCmd`. `_hasValidDeviceID()` blocks any publish or subscribe if the ID is blank, has spaces at either end, or contains `+`, `#`, `/` or a null character. `DeviceDataManager` is unchanged from Lab 10. `_handleSensorDataAnalysis()` applies the temperature rule (`triggerHvacTempFloor`, `triggerHvacTempCeiling`). `handleActuatorCommandMessage()` passes each incoming command to `ActuatorAdapterManager`, and `handleActuatorCommandResponse()` publishes the result back to the gateway.

### Code Repository and Branch

>[!NOTE]
> Be sure to include the branch (e.g. https://github.com/programming-the-iot/python-components/tree/alpha001).

URL: https://github.com/sohampatwardhan/cda-python-components/tree/labmodule12

### UML Design Diagram(s)

>[!NOTE]
> Include one or more UML designs representing your solution. It's expected each
> diagram you provide will look similar to, but not the same as, its counterpart in the
> book [Programming the IoT](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401/).

**Sensing: the power heartbeat and the demo profiles**

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class SensorAdapterManager {
        -humidityAdapter
        -pressureAdapter
        -tempAdapter
        +handleTelemetry() void
        +setDataMessageListener(listener) bool
    }
    class EnergyHeartbeatSensor {
        +NAME = "power-watts"
        -_PROFILE
        -_session
        -_sequence
        +getName() str
        +generateTelemetry() SensorData
    }
    class ScenarioSensor {
        -_name
        -_type_id
        -_values
        -_index
        +getName() str
        +generateTelemetry() SensorData
    }
    class SensorData {
        heartbeatSession
        heartbeatSequence
    }
    class IDataMessageListener {
        <<interface>>
        +handleSensorMessage(data) bool
    }

    SensorAdapterManager *-- EnergyHeartbeatSensor : pressureAdapter
    SensorAdapterManager *-- "0..2" ScenarioSensor : humidity and temperature
    EnergyHeartbeatSensor ..> SensorData : creates
    ScenarioSensor ..> SensorData : creates
    SensorAdapterManager --> IDataMessageListener : listener
```

**Connection and actuation: device-specific topics**

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class IDataMessageListener {
        <<interface>>
    }
    class DeviceDataManager {
        -handleTempChangeOnDevice
        -triggerHvacTempFloor
        -triggerHvacTempCeiling
        +handleActuatorCommandMessage(data) ActuatorData
        +handleActuatorCommandResponse(data) bool
        +handleSensorMessage(data) bool
        -_handleSensorDataAnalysis(data) void
    }
    class MqttClientConnector {
        -deviceLocationID
        +createTopicName(resource) str
        +publishMessage(resource, msg, qos) bool
        +subscribeToTopic(resource, callback, qos) bool
        +onConnect(client, userdata, flags, reason_code, properties) void
        -_hasValidDeviceID() bool
    }
    class ActuatorAdapterManager {
        -humidifierActuator
        -hvacActuator
        -ledDisplayActuator
        +sendActuatorCommand(data) ActuatorData
    }
    class SensorAdapterManager
    class BaseActuatorSimTask

    IDataMessageListener <|.. DeviceDataManager
    DeviceDataManager *-- SensorAdapterManager
    DeviceDataManager *-- ActuatorAdapterManager
    DeviceDataManager *-- MqttClientConnector : PIOT/constraineddevice001/...
    MqttClientConnector --> IDataMessageListener : commands in
    ActuatorAdapterManager *-- "3" BaseActuatorSimTask : HVAC, humidifier, LED
    ActuatorAdapterManager --> IDataMessageListener : responses
```

### Unit Tests Executed

>[!NOTE]
> TA's will execute your unit tests. You only need to list each test case below
> (e.g. ConfigUtilTest, DataUtilTest, etc). Be sure to include all previous tests, too,
> since you need to ensure you haven't introduced regressions.

Each module run in its own process (also run in CI):

- `ConfigUtilDefaultTest`
- `ConfigUtilCustomTest`
- `SystemCpuUtilTaskTest`
- `SystemMemUtilTaskTest`
- `BaseIotDataTest`
- `SensorDataTest`
- `ActuatorDataTest`
- `SystemPerformanceDataTest`
- `HumiditySensorSimTaskTest`
- `PressureSensorSimTaskTest`
- `TemperatureSensorSimTaskTest`
- `HumidifierActuatorSimTaskTest`
- `HvacActuatorSimTaskTest`
- `DataUtilTest`
- `PowerHeartbeatTest` and `SimulatedLedTest` in `tests/unit/test_Lab12Offline.py` (Lab Module 12)

### Integration Tests Executed

>[!NOTE]
> TA's will execute most of your integration tests using their own environment, with
> some exceptions (such as your cloud connectivity tests). In such cases, they'll review
> your code to ensure it's correct. As for the tests you execute, you only need to list each
> test case below (e.g. SensorSimAdapterManagerTest, DeviceDataManagerTest, etc.)

Lab Module 12 tests:

- Uninterrupted cloud run, December 17, 2026, 64 min 2 s (6:18:17–7:22:19 p.m. ET), CDA and GDA over MQTT with TLS. Ubidots stored 54 points each for power, temperature, humidity, CPU and memory. The CDA reported 27 local HVAC responses (14 ON, 13 OFF), 14 gateway-triggered humidifier responses (7 ON, 7 OFF) and 7 complete cloud-triggered LED ON/OFF cycles. Details: [README-PROJECT-FINAL.md](README-PROJECT-FINAL.md).
- Two-device routing check: each simulated CDA received its own commands, and the gateway consumed acknowledgments from both.
- `MqttClientConnectorTest.testDeviceSpecificActuatorCmd`, run against a local Mosquitto broker in verbose mode on December 18, 2026 (also run in CI). A command published on `PIOT/cda002/ActuatorCmd` was not delivered to the CDA, a command on `PIOT/constraineddevice001/ActuatorCmd` was, and publishing was refused when the device ID contained `+`.

Regression tests, run against a local Mosquitto broker in verbose mode on December 18, 2026 (also run in CI). The broker log showed the CDA publishing only to `PIOT/constraineddevice001/...` topics and subscribing to `PIOT/constraineddevice001/ActuatorCmd`:

- `MqttClientConnectorTest`
- `MqttClientControlPacketTest`
- `DeviceDataManagerWithMqttClientOnlyTest`
- Lab Module 04 emulator tests, run in CI (headless Sense-Emu on Linux): `SenseHatEmulatorQuickTest`, `HumidityEmulatorTaskTest`, `PressureEmulatorTaskTest`, `TemperatureEmulatorTaskTest`, `HumidifierEmulatorTaskTest`, `HvacEmulatorTaskTest`, `LedDisplayEmulatorTaskTest`, `SensorEmulatorManagerTest`, `ActuatorEmulatorManagerTest`

EOF.
