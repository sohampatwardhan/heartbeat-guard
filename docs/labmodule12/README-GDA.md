# Gateway Device Application (Connected Devices)

## Lab Module 12 - Semester Project - GDA Components

Be sure to implement all the PIOT-GDA-* issues (requirements) listed at [PIOT-INF-12-001 - Lab Module 12](https://github.com/orgs/programming-the-iot/projects/1#column-10488565).

### Description

>[!NOTE]
> Include two full paragraphs describing your implementation approach by answering the questions listed below.

**What does your implementation do?**

The GDA is the gateway for my semester project. It receives sensor, performance and actuator-response messages over MQTT with TLS from any number of CDAs, each publishing under its own device ID, and checks whether each device's power readings are still fresh. A repeated or older sequence number is rejected and does not refresh the device's last-seen time. A gap of 1–2 readings marks the device SUSPECT. A gap of 3 or more, or no accepted reading within the stale time, raises ALERT, and the gateway then sends that device's HVAC an OFF command as a safe state. The gateway also runs its own humidity rule for the simulated humidifier. It saves the latest sensor, device-performance, gateway-performance and health data to local files. It sends all of the CDA's readings, and its own CPU, memory and disk use, to Ubidots over HTTPS. When the Ubidots power event writes the LED command variable, the gateway receives the value over MQTT with TLS and sends the LED command to the device that sent the data.

**How does your implementation work?**

`EnergyHealthMonitor` keeps one `State` per device ID (up to 64): the session, the last accepted sequence number, the last accepted time (`System.nanoTime()`, which only moves forward) and a count of missed readings. `accept()` classifies each power reading and returns an `Observation`. `expire()` returns the devices that have gone stale. `DeviceDataManager` creates the monitor when `enableEnergyHeartbeat` is on, using `energyStaleSeconds`, and runs `expire()` every second on a scheduled executor. In `handleSensorMessage()`, a rejected power reading is dropped, so it is neither saved nor sent to the cloud. `publishEnergyHealth()` records each health change as an `energy-health` reading (0 = OK, 1 = SUSPECT, 2 = ALERT), saves it, sends it to Ubidots and, on ALERT, sends HVAC OFF. `saveLatest()` writes each record to a temporary file and then moves it into place, using file names built from the category, the Base64 device ID and the Base64 item name. The humidity rule (`handleHumiditySensorAnalysis()`) turns the humidifier on when humidity stays below 30% for 60 s, and off once it reaches 40%. `MqttClientConnector` subscribes with the `+` wildcard (`PIOT/+/SensorMsg`, `PIOT/+/SystemPerfMsg`, `PIOT/+/ActuatorResponse`). It drops any payload whose `locationID` doesn't match the device ID in its topic (`matchesEdgeDevice()`). The device-specific `publishMessage(resource, deviceID, msg, qos)`, which `sendActuatorCommandtoCda()` calls with the data's `locationID`, refuses a blank ID or one containing `/`, `+` or `#`. With `enableHttpsTelemetry`, `CloudClientConnector` creates `UbidotsHttpsTelemetry` with the token from the credential file. Each queued `CloudMessage` is then posted over HTTPS, one per second, to the Ubidots devices API, while `lab12-led-command` is still subscribed over MQTT with TLS on port 8883. `LedEnablementMessageListener` turns the value into an LED `ActuatorData` and passes it to `handleIncomingMessage()`. `SystemPerformanceManager` adds disk use for the volume the gateway runs on, and `CloudClientConnector` sends it as `disk-util`.

### Code Repository and Branch

>[!NOTE]
> Be sure to include the branch (e.g. https://github.com/programming-the-iot/python-components/tree/alpha001).

URL: https://github.com/sohampatwardhan/gda-java-components/tree/labmodule12

### UML Design Diagram(s)

>[!NOTE]
> Include one or more UML designs representing your solution. It's expected each
> diagram you provide will look similar to, but not the same as, its counterpart in the
> book [Programming the IoT](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401/).

**Application: freshness checks and local files**

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class IDataMessageListener {
        <<interface>>
        +handleSensorMessage(resourceName, data) boolean
        +handleSystemPerformanceMessage(resourceName, data) boolean
        +handleIncomingMessage(resourceName, msg) boolean
    }
    class DeviceDataManager {
        -EnergyHealthMonitor energyHealth
        -ScheduledExecutorService energyTimer
        -Path latestDataDirectory
        -String POWER_LABEL$
        +startManager() void
        +stopManager() void
        -publishEnergyHealth(device, observation) void
        -saveLatest(category, device, item, json) void
        -handleHumiditySensorAnalysis(resource, data) void
        -sendActuatorCommandtoCda(resource, data) void
    }
    class EnergyHealthMonitor {
        -int MAX_DEVICES$
        -Map~String, State~ states
        -long staleNanos
        ~accept(device, session, sequence, now) Observation
        ~expire(now) Map~String, Observation~
    }
    class Health {
        <<enumeration>>
        OK
        SUSPECT
        ALERT
    }
    class Observation {
        ~Health health
        ~boolean accepted
        ~boolean changed
        ~long missed
    }
    class State {
        ~String session
        ~long sequence
        ~long lastAccepted
        ~long missed
        ~Health health
    }
    class SensorData {
        -String heartbeatSession
        -long heartbeatSequence
        +getHeartbeatSession() String
        +getHeartbeatSequence() long
    }

    IDataMessageListener <|.. DeviceDataManager
    DeviceDataManager *-- "0..1" EnergyHealthMonitor : enableEnergyHeartbeat
    EnergyHealthMonitor *-- "0..64" State : one per device
    EnergyHealthMonitor ..> Observation : returns
    Observation --> Health
    State --> Health
    DeviceDataManager ..> SensorData : session and sequence
```

**Connections: device topics, HTTPS telemetry and cloud commands**

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class IPubSubClient {
        <<interface>>
        +publishMessage(resource, deviceID, msg, qos) boolean
    }
    class MqttClientConnector {
        #createTopicName(resource, deviceID) String
        +publishMessage(resource, deviceID, msg, qos) boolean
        -matchesEdgeDevice(topic, resource, deviceID) boolean
    }
    class ICloudClient {
        <<interface>>
    }
    class IConnectionListener {
        <<interface>>
    }
    class CloudClientConnector {
        -UbidotsHttpsTelemetry httpsTelemetry
        -String ledTopic
        -BlockingDeque~CloudMessage~ publishQueue
        -publishNextQueuedMessage() void
    }
    class UbidotsHttpsTelemetry {
        -String token
        -HttpClient client
        ~build(topic, payload) HttpRequest
        ~publish(topic, payload) boolean
    }
    class CloudMessage {
        -String topicName
        -String payload
        -boolean https
    }
    class LedEnablementMessageListener {
        +messageArrived(topic, message) void
    }
    class DeviceDataManager

    IPubSubClient <|.. MqttClientConnector
    ICloudClient <|.. CloudClientConnector
    IConnectionListener <|.. CloudClientConnector
    DeviceDataManager *-- "0..1" MqttClientConnector : PIOT/+/... over TLS
    DeviceDataManager *-- "0..1" ICloudClient : enableCloudClient
    CloudClientConnector *-- "0..1" UbidotsHttpsTelemetry : enableHttpsTelemetry
    CloudClientConnector *-- MqttClientConnector : lab12-led-command over TLS
    CloudClientConnector *-- "0..*" CloudMessage : publishQueue
    CloudClientConnector *-- LedEnablementMessageListener
    LedEnablementMessageListener --> DeviceDataManager : LED command
```

**Freshness ALERT: silence to safe state**

```mermaid
sequenceDiagram
    participant CDA
    participant MQTT as Mosquitto (TLS)
    participant DDM as DeviceDataManager
    participant EHM as EnergyHealthMonitor
    participant UB as Ubidots (HTTPS)

    CDA->>MQTT: PUBLISH PIOT/constraineddevice001/SensorMsg (power, session, sequence n)
    MQTT->>DDM: handleSensorMessage()
    DDM->>EHM: accept(device, session, n, now)
    EHM-->>DDM: Observation(OK, accepted)
    Note over CDA: no readings for energyStaleSeconds
    DDM->>EHM: expire(now), every second
    EHM-->>DDM: constraineddevice001 → ALERT
    DDM->>UB: energy-health = 2
    DDM->>MQTT: PUBLISH PIOT/constraineddevice001/ActuatorCmd (HVAC OFF)
    MQTT->>CDA: HVAC OFF, then ActuatorResponse
    CDA->>MQTT: next reading, sequence n + 1
    MQTT->>DDM: handleSensorMessage()
    DDM->>EHM: accept(...) → OK
```

### Unit Tests Executed

>[!NOTE]
> TA's will execute your unit tests. You only need to list each test case below
> (e.g. ConfigUtilTest, DataUtilTest, etc). Be sure to include all previous tests, too,
> since you need to ensure you haven't introduced regressions.

Run with `mvn test -Dtest="programmingtheiot.unit.**.*Test,programmingtheiot.gda.**.Lab12*Test"` (also run in CI) – 45 tests:

- `ConfigUtilDefaultTest`
- `ConfigUtilCustomTest`
- `ResourceNameTest`
- `BaseIotDataTest`
- `SensorDataTest`
- `ActuatorDataTest`
- `SystemPerformanceDataTest`
- `TimeAndValuePayloadDataTest`
- `DataUtilTest`
- `SystemCpuUtilTaskTest`
- `SystemMemUtilTaskTest`
- `DeviceDataManagerHumidityTest` (Lab Module 10)
- `LedEnablementMessageListenerTest` (Lab Module 11)
- `Lab12FreshnessOfflineTest` (Lab Module 12)
- `Lab12TransportOfflineTest` (Lab Module 12)

### Integration Tests Executed

>[!NOTE]
> TA's will execute most of your integration tests using their own environment, with
> some exceptions (such as your cloud connectivity tests). In such cases, they'll review
> your code to ensure it's correct. As for the tests you execute, you only need to list each
> test case below (e.g. SensorSimAdapterManagerTest, DeviceDataManagerTest, etc.)

Lab Module 12 tests:

- Uninterrupted cloud run, December 17, 2026, 64 min 2 s (6:18:17–7:22:19 p.m. ET). The GDA received the CDA's data over MQTT with TLS, sent telemetry to Ubidots over HTTPS and received cloud commands over MQTT with TLS. Ubidots stored 55 points each for gateway CPU, memory and disk. The gateway logged 436 accepted HTTPS posts and no failed posts or MQTT reconnections. Its humidity rule triggered 14 humidifier commands (7 ON, 7 OFF), and it forwarded 7 complete LED ON/OFF cycles from the Ubidots power event. Details: [README-PROJECT-FINAL.md](README-PROJECT-FINAL.md).
- Two-device routing check: each simulated CDA received its own commands, and the gateway consumed acknowledgments from both.
- `MqttClientConnectorTest.testDeviceSpecificActuatorResponse`, run against a local Mosquitto broker in verbose mode on December 18, 2026 (also run in CI). A response published on `PIOT/constraineddevice001/ActuatorResponse` reached the GDA's listener through its `PIOT/+/ActuatorResponse` subscription, and publishing with `+` as the device ID was refused.
- `MqttClientConnectorTest.testMismatchedResponseLocationIsIgnored`, run against a local Mosquitto broker in verbose mode on December 18, 2026 (also run in CI). A response published on `PIOT/mismatchdevice001/ActuatorResponse` whose payload named `mismatchdevice002` never reached the GDA's listener, and a matching response sent after it on the same topic did.

Regression tests, run against a local Mosquitto broker in verbose mode on December 18, 2026 (also run in CI), with every broker log check found:

- `MqttClientConnectorTest`, including `testIncomingMessageCanPublishWithoutDeadlock`, which now sends its reading on a device topic
- `MqttClientControlPacketTest`
- `DeviceDataManagerNoCommsTest`

EOF.
