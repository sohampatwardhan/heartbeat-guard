# Programming the IoT: Constrained Device App (Python)

[![CI](https://github.com/sohampatwardhan/cda-python-components/actions/workflows/ci.yml/badge.svg)](https://github.com/sohampatwardhan/cda-python-components/actions/workflows/ci.yml)
[![Python 3.14](https://img.shields.io/badge/python-3.14-3776AB?logo=python&logoColor=white)](https://www.python.org/)
[![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)

A Python edge application that senses, decides, and acts, then exposes that data to a gateway over MQTT and CoAP. This repository is the **Constrained Device Application (CDA)** from Andrew D. King's *Programming the Internet of Things*: the device-side tier of a three-tier IoT system. I built it for TELE 6530 Connected Devices at Northeastern University. The gateway (Java) and the cloud functions live in other repositories.

The CDA is Python 3. It uses **paho-mqtt 2.x** for MQTT, **CoAPthon3** for a CoAP server and a CoAP client, JSON for the message bodies, optional **TLS** to the MQTT broker, and **GitHub Actions** for CI. TLS is implemented and left off in the committed configuration. The cloud tier is reached from the gateway, not from this process.

## Overview

| Tier | Where it runs | This repo |
| --- | --- | --- |
| Constrained device (CDA) | On or next to the sensors | This repository |
| Gateway (GDA) | A nearby Java service | Separate repository. Talks to the CDA |
| Cloud (CSF) | Hosted analytics and dashboards | Separate repository. The GDA talks to it |

On this branch the CDA collects temperature, humidity, pressure, CPU, and memory; applies a small HVAC rule; exchanges MQTT with a broker, including actuator commands; can host a CoAP server; can call a CoAP server as a client; and sends new readings upstream over MQTT or CoAP. Encrypted MQTT is in the client and switched off until a broker certificate is configured. The cloud tier is still the gateway's job.

```mermaid
---
config:
    layout: elk
---
flowchart LR
    subgraph edge [Edge]
        CDA[CDA Python]
        Mqtt[MQTT client]
        CoapSrv[CoAP server]
        CoapCli[CoAP client]
    end
    Broker[MQTT broker]
    GDA[GDA Java]
    Cloud[Cloud services]

    CDA --> Mqtt
    CDA --> CoapSrv
    CDA --> CoapCli
    Mqtt <-->|MQTT, TLS optional| Broker
    Broker <-->|MQTT| GDA
    GDA -->|CoAP GET and OBSERVE| CoapSrv
    GDA -->|CoAP PUT actuator| CoapSrv
    CoapCli -->|CoAP GET, PUT, OBSERVE| GDA
    GDA -.->|not this repo| Cloud
```

The committed MQTT connection is plain TCP on port 1883. Set `enableCrypt` to use TLS on `securePort`. After CONNACK the client subscribes to `PIOT/ConstrainedDevice/ActuatorCmd` and runs the command. A CoAP PUT to this process does the same. Readings go upstream as an MQTT publish, and as a CoAP PUT when the CoAP client is enabled. That flag is false here, because the PUT waits for a server. The cloud box is the rest of the course design. Nothing in this repository calls it.

## Highlights

* Simulated sensors and actuators, with an optional Sense HAT emulator (Sense-Emu and pisense).
* A local HVAC rule: temperature outside a configured band turns the HVAC on.
* JSON containers for sensor, actuator, and system-performance data (`DataUtil`).
* An MQTT client (paho-mqtt 2.x) with connect, publish, subscribe, optional TLS, and a GitHub Actions job that checks the broker log.
* Actuator commands from MQTT (`onConnect` subscribes; the payload becomes `ActuatorData`) or from a CoAP PUT.
* Upstream delivery of sensor and system-performance JSON: MQTT publish, and a CoAP PUT when that client is on.
* A CoAP server (CoAPthon3) with observable telemetry and system-performance resources, plus a PUT resource for actuation.
* A CoAP client for GET, PUT, POST, DELETE, discovery, and OBSERVE against the gateway.
* CI on Ubuntu: unit tests, headless emulator tests, MQTT tests against Mosquitto, and a CoAP server test that needs no peer.
* No cloud client in this repository. Lab 11 is the gateway and a separate cloud function.

## Contents

- [Progress by lab module](#progress-by-lab-module)
- [Architecture](#architecture)
- [Getting started](#getting-started)
- [Running the CDA](#running-the-cda)
- [Testing](#testing)
- [Continuous integration](#continuous-integration)
- [Repository layout](#repository-layout)
- [Upstream attribution, references and license](#upstream-attribution-references-and-license)

## Progress by lab module

The lab write-ups are in [sohampatwardhan/book-exercise-docs](https://github.com/sohampatwardhan/book-exercise-docs), which is based on the course's [book-exercise-docs](https://github.com/programming-the-iot/book-exercise-docs) template.

| Lab | Topic | Status | CDA work | Write-up |
| --- | --- | --- | --- | --- |
| 01 | Setup | Done | Development environment only (fork, virtual environment, IDE) – no CDA code changes | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule01/README-CDA.md) |
| 02 | Create initial apps | Done ([#1](https://github.com/sohampatwardhan/cda-python-components/pull/1)) | `SystemPerformanceManager` with the CPU and memory tasks on an APScheduler job | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule02/README-CDA.md) |
| 03 | Data simulation | Done ([#2](https://github.com/sohampatwardhan/cda-python-components/pull/2)) | Data containers, sensor and actuator simulators, adapter managers, `DeviceDataManager` with the HVAC rule | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule03/README-CDA.md) |
| 04 | Data emulation | Done ([#4](https://github.com/sohampatwardhan/cda-python-components/pull/4), CI from [#3](https://github.com/sohampatwardhan/cda-python-components/pull/3)) | Sense-Emu sensor and actuator emulator tasks, loaded when `enableEmulator = True` | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule04/README-CDA.md) |
| 05 | Data management | Done ([#8](https://github.com/sohampatwardhan/cda-python-components/pull/8)) | `DataUtil` JSON conversion; `SystemPerformanceManager` sends `SystemPerformanceData` to the listener | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule05/README-CDA.md) |
| 06 | MQTT client (CDA) | In review | `MqttClientConnector` (paho-mqtt 2.x) connected into `DeviceDataManager`, the control packet test and the `mqtt-tests` CI job | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule06/README-CDA.md) |
| 07 | MQTT client (GDA) | Pending | GDA only | n/a |
| 08 | CoAP server | In review | `CoapServerAdapter` (CoAPthon3) with actuator, telemetry and system performance resource handlers, started from `DeviceDataManager` when `enableCoapServer` is true | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule08/README-CDA.md) |
| 09 | CoAP clients | In review | `CoapClientConnector` (CoAPthon3): GET, PUT, POST, DELETE, discovery, and OBSERVE, created when `enableCoapClient` is true | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule09/README-CDA.md) |
| 10 | Edge integration | In review | MQTT TLS, actuator commands from `onConnect`, and upstream MQTT publish / CoAP PUT of sensor and system-performance data | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule10/README-CDA.md) |
| 11 | Cloud integration | No CDA application code | The cloud client and the Lambda are the GDA and the CSF. The optional packaging card was not applied | n/a |
| 12 | Semester project | Pending | | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule12/README-CDA.md) |

`MqttClientConnector` (Lab 06) now also does TLS and actuator commands (Lab 10). `CoapServerAdapter`, its handlers, and `CoapClientConnector` are done (Labs 08 and 09). Readings are sent upstream from `DeviceDataManager`. Lab 11 adds no class: the cloud client lives in the GDA. The `embedded/` package is still the upstream shell.

## Architecture

| Package | What's in it |
| --- | --- |
| `programmingtheiot.cda.app` | `ConstrainedDeviceApp` (entry point) and `DeviceDataManager` (coordinator and `IDataMessageListener`) |
| `programmingtheiot.cda.system` | The system performance, sensor adapter and actuator adapter managers, plus the CPU and memory tasks |
| `programmingtheiot.cda.sim` | `BaseSensorSimTask`, `BaseActuatorSimTask`, the simulators and `SensorDataGenerator` |
| `programmingtheiot.cda.emulated` | The SenseHAT emulator tasks (same base classes, using pisense) |
| `programmingtheiot.cda.connection` | `MqttClientConnector` (Lab 06), `CoapServerAdapter` and its handlers (Lab 08), `CoapClientConnector` (Lab 09) |
| `programmingtheiot.data` | `BaseIotData`, `SensorData`, `ActuatorData` and `SystemPerformanceData` |
| `programmingtheiot.common` | `ConfigUtil` (singleton over `PiotConfig.props`), `ConfigConst`, `IDataMessageListener` and `ResourceNameEnum` |

Some notes on the design:

* One listener interface: every manager reports up through `IDataMessageListener`. `DeviceDataManager` implements it, registers itself with each manager and caches the latest `SensorData`, `SystemPerformanceData` and actuator response by name.
* Same base classes for the simulators and the emulators: the sensor emulators override `generateTelemetry()` to read `SenseHAT.environ`, and the actuator emulators override `_activateActuator()` and `_deactivateActuator()` to write to `SenseHAT.screen`. `updateActuator()` in the base class still checks the type ID, ignores repeat commands and creates the response.
* pisense is only imported in emulator mode: the managers load the emulator classes using `import_module()` when `enableEmulator = True`, so pisense and GTK aren't needed for the simulators.
* Scheduling: `SystemPerformanceManager` and `SensorAdapterManager` each have an APScheduler `BackgroundScheduler` that calls `handleTelemetry()` every `pollCycleSecs` seconds.
* Simulated data: `SensorDataGenerator` builds a daily data set for each sensor between the configured `*SimFloor` and `*SimCeiling`, and each simulator steps through it one entry per poll.
* Upstream transmission: `DeviceDataManager._handleUpstreamTransmission()` publishes the JSON on MQTT when the client exists, and PUTs it over CoAP when that client exists. Publish returns as soon as the message is queued, so an actuation response can be published from the MQTT network thread.

### Class diagrams

The sensing and actuation classes as of Lab 04, in three parts. The CoAP server is in the next section. `ConfigUtil` is left out of the diagrams because almost every class reads it.

**Core: app, managers and data**

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class ConstrainedDeviceApp {
        -DeviceDataManager dataMgr
        -bool isStarted
        +startApp() void
        +stopApp(code) void
        +isAppStarted() bool
    }
    class IDataMessageListener {
        <<interface>>
        +handleSensorMessage(data) bool
        +handleSystemPerformanceMessage(data) bool
        +handleActuatorCommandMessage(data) ActuatorData
        +handleActuatorCommandResponse(data) bool
        +handleIncomingMessage(resourceEnum, msg) bool
    }
    class DeviceDataManager {
        -dict sensorDataCache
        -dict actuatorResponseCache
        -dict systemPerformanceDataCache
        +startManager() void
        +stopManager() void
        -_handleSensorDataAnalysis(data) void
        -_handleUpstreamTransmission(resourceName, msg) void
    }
    class SystemPerformanceManager {
        -BackgroundScheduler scheduler
        +handleTelemetry() void
        +startManager() void
        +stopManager() void
    }
    class BaseSystemUtilTask {
        +getTelemetryValue() float
    }
    class SystemCpuUtilTask
    class SystemMemUtilTask
    class SensorAdapterManager
    class ActuatorAdapterManager
    class BaseIotData {
        -str name
        -int typeID
        -str locationID
        -str timeStamp
        -int statusCode
        +updateData(data) void
    }
    class SensorData
    class ActuatorData
    class SystemPerformanceData

    ConstrainedDeviceApp *-- DeviceDataManager
    IDataMessageListener <|.. DeviceDataManager
    DeviceDataManager *-- SystemPerformanceManager : enableSystemPerformance
    DeviceDataManager *-- SensorAdapterManager : enableSensing
    DeviceDataManager *-- ActuatorAdapterManager
    SystemPerformanceManager ..> IDataMessageListener : handleSystemPerformance<br/>Message()
    SensorAdapterManager ..> IDataMessageListener : handleSensorMessage()
    ActuatorAdapterManager ..> IDataMessageListener : handleActuatorCommand<br/>Response()
    SystemPerformanceManager *-- SystemCpuUtilTask
    SystemPerformanceManager *-- SystemMemUtilTask
    BaseSystemUtilTask <|-- SystemCpuUtilTask
    BaseSystemUtilTask <|-- SystemMemUtilTask
    SystemPerformanceManager ..> SystemPerformanceData : creates
    BaseIotData <|-- SensorData
    BaseIotData <|-- ActuatorData
    BaseIotData <|-- SystemPerformanceData
```

**Sensing: simulator and emulator tasks in `SensorAdapterManager`**

The three sensor adapters are the Lab Module 03 `*SensorSimTask` classes when `enableEmulator = False`, and the `*SensorEmulatorTask` classes when it's `True`. In simulator mode `SensorAdapterManager` also uses `SensorDataGenerator` to build their data sets.

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class IDataMessageListener {
        <<interface>>
        +handleSensorMessage(data) bool
        +handleActuatorCommandMessage(data) ActuatorData
        +handleActuatorCommandResponse(data) bool
    }
    class DeviceDataManager {
        -SensorAdapterManager sensorAdapterMgr
        -ActuatorAdapterManager actuatorAdapterMgr
        -_handleSensorDataAnalysis(data) void
    }
    class SensorAdapterManager {
        -bool useEmulator
        -BackgroundScheduler scheduler
        -IDataMessageListener dataMsgListener
        +handleTelemetry() void
        +setDataMessageListener(listener) bool
        +startManager() bool
        +stopManager() bool
        -_initEnvironmentalSensorTasks() void
    }
    class BaseSensorSimTask {
        -SensorData latestSensorData
        +generateTelemetry() SensorData
        +getTelemetryValue() float
    }
    class HumiditySensorSimTask
    class PressureSensorSimTask
    class TemperatureSensorSimTask
    class HumiditySensorEmulatorTask {
        -SenseHAT sh
        +generateTelemetry() SensorData
    }
    class PressureSensorEmulatorTask {
        -SenseHAT sh
        +generateTelemetry() SensorData
    }
    class TemperatureSensorEmulatorTask {
        -SenseHAT sh
        +generateTelemetry() SensorData
    }
    class SenseHAT {
        <<pisense>>
        +environ
        +screen
    }
    class SenseEmu {
        <<sense_emu_gui>>
    }
    class SensorData

    IDataMessageListener <|.. DeviceDataManager
    DeviceDataManager *-- SensorAdapterManager
    SensorAdapterManager ..> IDataMessageListener : handleSensorMessage()
    SensorAdapterManager "1" *-- "3" BaseSensorSimTask : humidityAdapter<br/>pressureAdapter<br/>tempAdapter
    BaseSensorSimTask <|-- HumiditySensorSimTask
    BaseSensorSimTask <|-- PressureSensorSimTask
    BaseSensorSimTask <|-- TemperatureSensorSimTask
    BaseSensorSimTask <|-- HumiditySensorEmulatorTask
    BaseSensorSimTask <|-- PressureSensorEmulatorTask
    BaseSensorSimTask <|-- TemperatureSensorEmulatorTask
    BaseSensorSimTask ..> SensorData : creates
    HumiditySensorEmulatorTask --> SenseHAT : environ.humidity
    PressureSensorEmulatorTask --> SenseHAT : environ.pressure
    TemperatureSensorEmulatorTask --> SenseHAT : environ.temperature
    SenseHAT ..> SenseEmu : emulate = True
```

**Actuation: simulator and emulator tasks in `ActuatorAdapterManager`**

The HVAC and humidifier actuators are the Lab Module 03 `*ActuatorSimTask` classes when `enableEmulator = False`. When it's `True`, they're `HvacEmulatorTask` and `HumidifierEmulatorTask`, plus `LedDisplayEmulatorTask` as `ledDisplayActuator`.

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class IDataMessageListener {
        <<interface>>
        +handleActuatorCommandMessage(data) ActuatorData
        +handleActuatorCommandResponse(data) bool
    }
    class DeviceDataManager {
        -ActuatorAdapterManager actuatorAdapterMgr
        +handleActuatorCommandMessage(data) ActuatorData
    }
    class ActuatorAdapterManager {
        -bool useEmulator
        -IDataMessageListener dataMsgListener
        +sendActuatorCommand(data) ActuatorData
        +setDataMessageListener(listener) bool
        -_initEnvironmentalActuationTasks() void
    }
    class BaseActuatorSimTask {
        -ActuatorData latestActuatorResponse
        +updateActuator(data) ActuatorData
        #_activateActuator(val, stateData) int
        #_deactivateActuator(val, stateData) int
    }
    class HvacActuatorSimTask
    class HumidifierActuatorSimTask
    class HvacEmulatorTask {
        -SenseHAT sh
        #_activateActuator(val, stateData) int
        #_deactivateActuator(val, stateData) int
    }
    class HumidifierEmulatorTask {
        -SenseHAT sh
        #_activateActuator(val, stateData) int
        #_deactivateActuator(val, stateData) int
    }
    class LedDisplayEmulatorTask {
        -SenseHAT sh
        #_activateActuator(val, stateData) int
        #_deactivateActuator(val, stateData) int
    }
    class SenseHAT {
        <<pisense>>
        +environ
        +screen
    }
    class SenseEmu {
        <<sense_emu_gui>>
    }
    class ActuatorData

    IDataMessageListener <|.. DeviceDataManager
    DeviceDataManager *-- ActuatorAdapterManager
    ActuatorAdapterManager ..> IDataMessageListener : handleActuatorCommand<br/>Response()
    ActuatorAdapterManager *-- BaseActuatorSimTask : hvacActuator<br/>humidifierActuator<br/>ledDisplayActuator
    BaseActuatorSimTask <|-- HvacActuatorSimTask
    BaseActuatorSimTask <|-- HumidifierActuatorSimTask
    BaseActuatorSimTask <|-- HvacEmulatorTask
    BaseActuatorSimTask <|-- HumidifierEmulatorTask
    BaseActuatorSimTask <|-- LedDisplayEmulatorTask
    BaseActuatorSimTask ..> ActuatorData : creates response
    HvacEmulatorTask --> SenseHAT : screen.scroll_text() / clear()
    HumidifierEmulatorTask --> SenseHAT : screen.scroll_text() / clear()
    LedDisplayEmulatorTask --> SenseHAT : screen.scroll_text() / clear()
    SenseHAT ..> SenseEmu : emulate = True
```

### Telemetry sequence

One `SensorAdapterManager` poll cycle in emulator mode. `SystemPerformanceManager` works the same way on its own scheduler – it reads the CPU and memory tasks, builds a `SystemPerformanceData` and calls `handleSystemPerformanceMessage()`.

```mermaid
sequenceDiagram
    actor User as User<br/>(Sense-Emu sliders)
    participant GUI as sense_emu_gui
    participant SHM as rpi-sense-emu-* files<br/>(/dev/shm or /tmp)
    participant Sched as Background<br/>Scheduler
    participant SAM as SensorAdapter<br/>Manager
    participant Task as TemperatureSensor<br/>EmulatorTask
    participant SH as SenseHAT<br/>(pisense, emulate = True)
    participant DDM as DeviceDataManager<br/>(IDataMessageListener)

    User->>GUI: set temperature / humidity / pressure
    GUI->>SHM: write current sensor values
    loop every pollCycleSecs (5 s)
        Sched->>SAM: handleTelemetry()
        SAM->>Task: generateTelemetry()
        Task->>SH: sh.environ.temperature
        SH->>SHM: read shared sensor file
        SHM-->>SH: latest slider value
        SH-->>Task: float
        Note over Task: new SensorData, setValue(),<br/>latestSensorData = sensorData
        Task-->>SAM: SensorData
        Note over SAM: setLocationID(locationID)
        SAM->>DDM: handleSensorMessage(sensorData)
        Note over DDM: cache latest SensorData,<br/>_handleSensorDataAnalysis(data)<br/>(HVAC command if temperature is<br/>outside floor / ceiling)
        DDM-->>SAM: True
        Note over SAM,Task: same steps for humidityAdapter and pressureAdapter
    end
```

### Actuation sequence

An actuation command going down to the Sense-Emu LED matrix. In the running CDA the only source of commands so far is the HVAC rule in `DeviceDataManager`. The humidifier and LED display are covered by the emulator integration tests.

```mermaid
sequenceDiagram
    participant Src as DeviceDataManager<br/>(or an integration test)
    participant AAM as ActuatorAdapter<br/>Manager
    participant Task as HvacEmulatorTask /<br/>HumidifierEmulatorTask /<br/>LedDisplayEmulatorTask
    participant SH as SenseHAT.screen<br/>(pisense)
    participant SHM as rpi-sense-emu-screen<br/>(/dev/shm or /tmp)
    participant GUI as sense_emu_gui<br/>(8x8 LED matrix)

    Src->>AAM: sendActuatorCommand(actuatorData)
    Note over AAM: ignore responses and other location IDs,<br/>select actuator by typeID
    AAM->>Task: updateActuator(actuatorData)
    alt same command, value and state as the last one
        Note over Task: repeat, nothing to do
        Task-->>AAM: None
        AAM-->>Src: None (no handleActuatorCommandResponse())
    else new command
        alt command is ON
            Note over Task: calls _activateActuator(val, stateData)
            Task->>SH: scroll_text(msg)
            Note over Task,SH: HVAC: "HVAC ON: 22.5C"<br/>humidifier: "HUMIDIFIER ON: 50.0%"<br/>LED display: stateData
            SH->>SHM: write each scrolled frame
        else command is OFF
            Note over Task: calls _deactivateActuator(val, stateData)
            Task->>SH: scroll_text("... OFF"), sleep(5), clear()
            Note over Task,SH: LED display only calls clear()
            SH->>SHM: write frames, then a blank frame
        end
        GUI->>SHM: read screen file, redraw LEDs
        SH-->>Task: returns when scrolling finishes
        Note over Task: response = copy of command,<br/>isResponse = True, statusCode 0 or -1
        Task-->>AAM: ActuatorData response
        AAM->>Src: handleActuatorCommandResponse(response)
        AAM-->>Src: ActuatorData response
    end
```

### CoAP server (Lab 08)

`DeviceDataManager` creates `CoapServerAdapter` when `enableCoapServer` is true. The adapter registers one handler per resource path. `ConfigUtil` is omitted; almost every class reads it.

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class DeviceDataManager {
        +handleSensorMessage(data) bool
        +handleSystemPerformanceMessage(data) bool
        +handleActuatorCommandMessage(data) ActuatorData
    }
    class CoapServerAdapter {
        +startServer() void
        +stopServer() void
        +addResource(path, name, resource) void
    }
    class GetTelemetryResourceHandler {
        +render_GET_advanced(request, response)
        +onSensorDataUpdate(data) bool
    }
    class GetSystemPerformanceResourceHandler {
        +render_GET_advanced(request, response)
        +onSystemPerformanceDataUpdate(data) bool
    }
    class UpdateActuatorResourceHandler {
        +render_PUT_advanced(request, response)
    }
    class Resource {
        <<CoAPthon3>>
    }

    DeviceDataManager --> CoapServerAdapter : enableCoapServer
    CoapServerAdapter --> GetTelemetryResourceHandler
    CoapServerAdapter --> GetSystemPerformanceResourceHandler
    CoapServerAdapter --> UpdateActuatorResourceHandler
    Resource <|-- GetTelemetryResourceHandler
    Resource <|-- GetSystemPerformanceResourceHandler
    Resource <|-- UpdateActuatorResourceHandler
    GetTelemetryResourceHandler ..> DeviceDataManager : listener
    GetSystemPerformanceResourceHandler ..> DeviceDataManager : listener
    UpdateActuatorResourceHandler ..> DeviceDataManager : PUT
```

Paths the server registers:

| Path | Handler |
| --- | --- |
| `PIOT/ConstrainedDevice/SensorMsg/TempSensor` (and Humidity, Pressure) | `GetTelemetryResourceHandler` |
| `PIOT/ConstrainedDevice/SystemPerfMsg` | `GetSystemPerformanceResourceHandler` |
| `PIOT/ConstrainedDevice/ActuatorCmd/HvacActuator` (and Humidifier) | `UpdateActuatorResourceHandler` |

#### GET and OBSERVE of telemetry

The gateway GETs a sensor resource and can stay registered as an observer. A later reading from `DeviceDataManager` calls `onSensorDataUpdate`, which stores the value and notifies observers. System performance uses the same shape.

```mermaid
---
config:
    layout: elk
---
sequenceDiagram
    participant GDA as GDA
    participant Srv as CoapServerAdapter
    participant H as GetTelemetry<br/>ResourceHandler
    participant DDM as DeviceDataManager

    GDA->>Srv: GET .../SensorMsg/TempSensor
    Srv->>H: render_GET_advanced
    H-->>GDA: 2.05 JSON SensorData
    Note over GDA,H: OBSERVE keeps that registration
    DDM->>H: onSensorDataUpdate(sensorData)
    H->>GDA: notify with the new JSON
```

#### Actuator command over CoAP PUT

A PUT body is JSON `ActuatorData`. The handler asks `DeviceDataManager` to run it and returns the actuator's response. GET, POST, and DELETE on this resource answer 4.05.

```mermaid
---
config:
    layout: elk
---
sequenceDiagram
    participant GDA as GDA
    participant H as UpdateActuator<br/>ResourceHandler
    participant DDM as DeviceDataManager
    participant Act as ActuatorAdapter<br/>Manager

    GDA->>H: PUT .../ActuatorCmd/HvacActuator
    H->>DDM: handleActuatorCommandMessage
    DDM->>Act: sendActuatorCommand
    Act-->>DDM: ActuatorData response
    DDM-->>H: response
    H-->>GDA: 2.04 JSON
```

### Actuator command over MQTT (Lab 10)

`onConnect` subscribes after the broker accepts the connection, and again after every reconnect. Messages on that topic skip the generic `onMessage` logger and go to `onActuatorCommandMessage`. The same `handleActuatorCommandMessage` path runs as for a CoAP PUT. `publishMessage` returns when paho has queued the payload, so the response publish on this thread does not wait for a QoS acknowledgement.

```mermaid
---
config:
    layout: elk
---
sequenceDiagram
    participant GDA as GDA
    participant Broker as MQTT broker
    participant Mqtt as MqttClientConnector
    participant DDM as DeviceDataManager
    participant Act as ActuatorAdapter<br/>Manager

    Mqtt->>Broker: SUBSCRIBE ActuatorCmd
    GDA->>Broker: PUBLISH ActuatorCmd JSON
    Broker->>Mqtt: onActuatorCommandMessage
    Mqtt->>DDM: handleActuatorCommandMessage
    DDM->>Act: sendActuatorCommand
    Act-->>DDM: ActuatorData response
    DDM->>Mqtt: publish ActuatorResponse
    Mqtt->>Broker: PUBLISH, queued
```

### Upstream transmission (Lab 10)

`handleSensorMessage` and `handleSystemPerformanceMessage` cache the reading, run the HVAC rule, notify a CoAP resource handler when one is registered, then call `_handleUpstreamTransmission`. An actuator response uses that method too.

```mermaid
---
config:
    layout: elk
---
sequenceDiagram
    participant Src as Sensor or<br/>system manager
    participant DDM as DeviceDataManager
    participant Mqtt as MqttClientConnector
    participant Broker as MQTT broker
    participant Coap as CoapClientConnector
    participant GDA as GDA CoAP server

    Src->>DDM: handleSensorMessage
    Note over DDM: cache, HVAC rule,<br/>CoAP handler if registered
    DDM->>Mqtt: publishMessage(SensorMsg, JSON)
    Mqtt->>Broker: PUBLISH, no wait
    opt enableCoapClient
        DDM->>Coap: sendPutRequest(SensorMsg, JSON)
        Coap->>GDA: PUT
        GDA-->>Coap: 2.04 or timeout
    end
```

The committed configuration leaves `enableCoapClient` false, so the CoAP branch does not run. A missing gateway would otherwise block each reading for the request timeout. TLS was not exercised: `enableCrypt` is false and no CA file is in the repo.

### CoAP client (Lab 09)

`CoapClientConnector` implements `IRequestResponseClient`. `DeviceDataManager` creates it when `enableCoapClient` is true and passes itself as the listener. GET, PUT, POST, DELETE, and discovery run on the caller's thread. OBSERVE keeps a callback so later notifications can arrive after `startObserver` returns.

```mermaid
---
config:
    layout: elk
---
classDiagram
    direction TB
    class IRequestResponseClient {
        <<interface>>
        +sendGetRequest() bool
        +sendPutRequest() bool
        +sendPostRequest() bool
        +sendDeleteRequest() bool
        +sendDiscoveryRequest() bool
        +startObserver() bool
        +stopObserver() bool
    }
    class CoapClientConnector {
        -HelperClient coapClient
        -dict observeRequests
        +setDataMessageListener(listener) bool
    }
    class HandleActuatorEvent {
        +handleActuatorResponse(response) void
    }
    class DeviceDataManager

    IRequestResponseClient <|.. CoapClientConnector
    DeviceDataManager --> CoapClientConnector : enableCoapClient
    CoapClientConnector --> HandleActuatorEvent : OBSERVE
    HandleActuatorEvent ..> DeviceDataManager : ActuatorData
    CoapClientConnector ..> DeviceDataManager : GET ActuatorCmd
```

The client is how the CDA asks the gateway for an actuation command. Telemetry still flows the other way: the gateway observes the CDA's server (the diagram above).

```mermaid
---
config:
    layout: elk
---
sequenceDiagram
    participant DDM as DeviceDataManager
    participant Cli as CoapClientConnector
    participant GDA as GDA CoAP server

    DDM->>Cli: sendGetRequest(ActuatorCmd)
    Cli->>GDA: GET PIOT/ConstrainedDevice/ActuatorCmd
    GDA-->>Cli: 2.05 JSON ActuatorData
    Cli->>DDM: handleActuatorCommandMessage
    Note over Cli,GDA: startObserver registers OBSERVE
    GDA--)Cli: notify, next ActuatorData
    Cli->>DDM: handleActuatorCommandMessage
```

`stopObserver` cancels the observation and stops the CoAPthon client, so a later request needs a new connector. Discovery is a GET of `.well-known/core`.

### Cloud (Lab 11)

Chapter 11 puts the cloud client in the gateway. There is no `CloudClientConnector` here, and no Ubidots or AWS token in the config. The optional card that would zip a Lambda from `src/main/python` was not applied: this tree has no `csf` package and no Maven layout, and the sample `pom.xml` on that card is not valid XML. The dashed cloud arrow in the diagram at the top is the gateway's job.

## Getting started

All commands run from the repository root. The committed configuration uses the simulators (`enableEmulator = False`). It sets `enableMqttClient = True`, so startup tries `localhost:1883` with TLS off. Sensing and the HVAC rule still run if that broker is down. `enableCoapClient` and `enableCoapServer` are both `False`: startup does not open a CoAP client and does not bind UDP 5683. Turn the client on only while the GDA's CoAP server is listening. Turn the server on only when this CDA should be the CoAP server, and leave the client off for that run.

```bash
python3 -m venv .venv-linux
source .venv-linux/bin/activate
pip install -r requirements.txt
export PYTHONPATH=.:tests
python programmingtheiot/cda/app/ConstrainedDeviceApp.py
```

CI runs on Python 3.14. A local 3.12 environment is enough for the unit tests and the CoAP server test. The Sense-Emu steps below are only for emulator mode.

### 1. Virtual environment and dependencies

The VS Code settings in [`.vscode/`](.vscode) expect one virtual environment per OS in the repository root: `.venv-macos`, `.venv-linux` (Linux or WSL) and `.venv-win`. `.gitignore` excludes all of them.

```bash
python3 -m venv .venv-linux          # macOS: see step 2 first
source .venv-linux/bin/activate
pip install -r requirements.txt
```

[`requirements.txt`](requirements.txt) has the libraries for every lab module (APScheduler and psutil, numpy and matplotlib, sense-emu and pisense, paho-mqtt 2.x, CoAPthon3 and aiocoap). [`requirements_cv.txt`](requirements_cv.txt) is optional and only needed for the computer vision examples. The asyncio CoAP library is installed and unused; this branch's server is CoAPthon3.

The CDA and the tests import from the repository root and from `tests/`, so set `PYTHONPATH` in each shell (VS Code does this through `.vscode/settings.json`):

```bash
export PYTHONPATH=.:tests            # Windows: set PYTHONPATH=.;tests
```

### 2. Sense-Emu emulator (Lab 04)

This is only needed for emulator mode and the emulator integration tests – the simulators work without it. The Sense-Emu GUI (`sense_emu_gui`) needs GTK 3 and PyGObject, and `setuptools` has to stay below 81 because pisense still imports `pkg_resources`.

macOS: GTK 3, PyGObject and cairo come from Homebrew, and the virtual environment has to use Homebrew's Python – another Python (e.g. miniforge) can't load Homebrew's GLib libraries. PyGObject and pycairo are built with pip, using Homebrew's `pkg-config` files. See also the macOS notes in [PIOT-CFG-04-001](https://github.com/programming-the-iot/book-exercise-tasks/issues/50).

```bash
brew install python@3.14 gtk+3 pygobject3
/opt/homebrew/opt/python@3.14/bin/python3.14 -m venv .venv-macos
source .venv-macos/bin/activate
PKG_CONFIG_PATH=/opt/homebrew/lib/pkgconfig pip install -r requirements.txt pycairo pygobject 'setuptools<81'
```

Ubuntu / WSL 2 (the same packages the CI job uses):

```bash
sudo apt-get install -y xvfb pkg-config libcairo2-dev libgirepository-2.0-dev gir1.2-gtk-3.0
pip install -r requirements.txt pycairo pygobject 'setuptools<81'
```

### 3. Patch sense-emu and pisense (PIOT-CFG-04-001)

Both libraries are older than the current numpy and Pillow, so each needs a one-line fix in the virtual environment's `site-packages` ([PIOT-CFG-04-001](https://github.com/programming-the-iot/book-exercise-tasks/issues/50), step 6):

| File | Change | Why |
| --- | --- | --- |
| `sense_emu/gui.py` | `rgb_array.tostring()` → `rgb_array.tobytes()` | numpy removed `tostring()` |
| `pisense/anim.py` | `draw.textsize(...)` → `draw.textbbox((0, 0), ...)` | Pillow removed `textsize()` |

This is the same script the CI job runs. Run it with the virtual environment active – it stops with an error if a line isn't found exactly once (e.g. if it's already been patched).

```bash
python - <<'PY'
import sysconfig
from pathlib import Path

site = Path(sysconfig.get_paths()['purelib'])
patches = [
    (site / 'sense_emu' / 'gui.py',
     'rgb_array.tostring()', 'rgb_array.tobytes()'),
    (site / 'pisense' / 'anim.py',
     'width, height = draw.textsize(text, f, spacing=1)',
     'left, top, width, height = draw.textbbox((0, 0), text, f, spacing=1)'),
]
for path, old, new in patches:
    src = path.read_text()
    assert src.count(old) == 1, f'{path}: patch target not found'
    path.write_text(src.replace(old, new))
    print(f'patched {path}')
PY
```

### 4. Start the emulator and turn it on

Start the GUI in its own terminal and leave it running:

```bash
sense_emu_gui
```

Then set `enableEmulator = True` in the `[ConstrainedDevice]` section of [`config/PiotConfig.props`](config/PiotConfig.props). The committed value is `False`, so the simulators stay the default.

## Running the CDA

```bash
export PYTHONPATH=.:tests
python programmingtheiot/cda/app/ConstrainedDeviceApp.py              # uses ./config/PiotConfig.props
python programmingtheiot/cda/app/ConstrainedDeviceApp.py -c my.props  # custom configuration file
```

The CDA starts its managers and polls every `pollCycleSecs` seconds. It stops after about 65 seconds unless `runForever = True`, and Ctrl+C also stops it. In VS Code, use the **Programming the IoT - CDA Implementation** launch configuration.

These `[ConstrainedDevice]` settings in [`config/PiotConfig.props`](config/PiotConfig.props) are the ones the running app reads:

| Key | Default | Effect |
| --- | --- | --- |
| `enableEmulator` | `False` | `True` uses the Sense-Emu emulator tasks, `False` the simulators |
| `enableSystemPerformance` | `True` | Creates `SystemPerformanceManager` |
| `enableSensing` | `True` | Creates `SensorAdapterManager` |
| `pollCycleSecs` | `5` | Poll interval for both schedulers (60 if missing or not positive) |
| `deviceLocationID` | `constraineddevice001` | Set on all data – `ActuatorAdapterManager` ignores commands for other IDs |
| `handleTempChangeOnDevice` | `True` | Turns on the HVAC rule in `DeviceDataManager` |
| `triggerHvacTempFloor`, `triggerHvacTempCeiling` | `18.0`, `20.0` | Below the floor or above the ceiling sends HVAC ON, in range sends HVAC OFF |
| `humiditySimFloor` / `Ceiling`, `pressureSimFloor` / `Ceiling`, `tempSimFloor` / `Ceiling` | 35 to 45, 990 to 1010, 15 to 25 | Ranges for the simulated data sets |
| `runForever` | `False` | Keeps the CDA running until it's stopped |
| `enableMqttClient` | `True` | Creates `MqttClientConnector`, connects to `[Mqtt.GatewayService]`, and subscribes to `ActuatorCmd` after CONNACK |
| `enableCoapServer` | `False` | `True` starts `CoapServerAdapter` on the CoAP host and port (committed host `127.0.0.1`, port `5683`) |
| `enableCoapClient` | `False` | `True` creates `CoapClientConnector` and PUTs each new reading to the gateway. The PUT waits for a response, so leave this off unless that server is up |
| `enableCrypt` | `False` | In `[Mqtt.GatewayService]`. `True` loads `certFile` as the broker CA and connects on `securePort` (8883). A failed TLS setup stays on port 1883 |
| `enableInsecureTLS` | absent | Add under `[Mqtt.GatewayService]` only to debug a certificate mismatch. The socket stays encrypted, and the server certificate is not checked |

`enableSimulator` and `enableSenseHAT` are unused. Actuation is always on. Do not commit a CA file, a private key, or a cloud token.

## Testing

The tests are under [`tests/`](tests) and follow the source packages:

* Unit tests (`tests/unit`): `ConfigUtil`, the data containers, the simulators and the CPU and memory tasks. They don't need any other services.
* Integration tests (`tests/integration`): the managers and the app end to end. Some also need Sense-Emu, an MQTT broker, a CoAP peer or the GDA.

Each test module has to run in its own process. `test_ConfigUtilCustom` reloads the `ConfigUtil` singleton with a different configuration file, so any test after it in the same process gets the wrong settings (e.g. `test_BaseIotData` fails). Run the modules one at a time instead of using `unittest discover` on the whole tree:

```bash
export PYTHONPATH=.:tests

# one module
python -m unittest -v tests.unit.data.test_SensorData

# every unit test module, one process each
for f in $(find tests/unit -name 'test_*.py' | sort); do
  python -m unittest "$(echo "${f%.py}" | tr / .)" || echo "FAILED: $f"
done
```

`test_DataIntegration` fails unless the GDA's `DataIntegrationTest` has written its files to `/tmp/gda-data` first. All the other unit tests pass.

What needs another process:

| Needs | What was run |
| --- | --- |
| Nothing (unit tests, one module per process) | All of `tests/unit` except `test_DataIntegration`, which waits for files the GDA writes under `/tmp/gda-data`. That module stays in `PENDING_TESTS` |
| UDP 5683 free, no peer | `test_CoapServerAdapter` (about 16 seconds). It starts its own server. `testConnectAndDiscover` logged the link format. `testConnectAndGetCon` sent three confirmable GETs and got 2.05 JSON. The JSON value is the default reading on the handler registered at startup, because the test's second registration of that path is ignored |
| Mosquitto on `localhost:1883`, TLS off | `testConnectAndDisconnect`, `testNewActuatorCmdPubSub` (the connector received its own actuator command), and `MqttClientControlPacketTest.testPubSub` (QoS 1 and QoS 2). The keep-alive tests (`testServerPing`, `testConnectAndCDAManagementStatusPubSub`) and `test_DeviceDataManagerWithMqttClientOnly` were not run this pass. The CI job still runs the MQTT modules against Mosquitto |
| `sense_emu_gui` | The nine modules in `tests.integration.emulated` (`test_SenseHatEmulatorQuick`, humidity, pressure, temperature, humidifier, HVAC, LED, and the two manager tests). Each scrolls the LED matrix. These passed in Lab 04 and were not re-run for Lab 10 |
| Simulators only | `test_ConstrainedDeviceApp`, `test_DeviceDataManagerNoComms`, and the three `tests.integration.system` manager tests. They passed in earlier labs. With `enableMqttClient = True` they also try the broker. Not re-run for Lab 10 |
| The GDA | `test_CoapClientConnector` (still skipped), the five-minute `testDeviceDataMgrTimedIntegration` (also wants Sense-Emu), and any CoAP upstream check. Not run. POST and DELETE to the GDA are expected to come back 4.05 |
| A TLS broker and a CA file | Not run. `enableCrypt` stays false. PIOT-INT-10-004 was not run |
| Files from the GDA | `test_DataIntegration`, still listed in `PENDING_TESTS`. Not run |

## Continuous integration

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on pushes to `default` and `labmodule*`, on pull requests to `default` and on manual dispatch. The jobs use Ubuntu and Python 3.14, with `PYTHONPATH` set to the repository root and `tests/`.

* `unit-tests`: installs `requirements.txt` and runs each `tests/unit` module in its own process. Modules in `PENDING_TESTS` (`test_DataIntegration` for now, which needs the GDA's files) are skipped with a notice – remove an entry when its lab is done so the test starts blocking merges.
* `emulator-tests`: runs the Lab 04 emulator tests without a display.
  1. Install: Xvfb and the GTK 3 / GObject packages, then `requirements.txt`, `pycairo`, `pygobject` and `setuptools<81`.
  2. Patch: the PIOT-CFG-04-001 fixes from [Setup](#3-patch-sense-emu-and-pisense-piot-cfg-04-001).
  3. Start: `Xvfb :99` and `sense_emu_gui` in the background, then wait until Sense-Emu's shared files show up in `/dev/shm`.
  4. Configure: `enableEmulator = True` in `PiotConfig.props`, on the runner only.
  5. Test: the nine `tests.integration.emulated` modules one at a time (300-second timeout each), then print the Sense-Emu and Xvfb logs.
* `mqtt-tests`: runs the Lab 06 MQTT tests against Mosquitto.
  1. Install and start: `mosquitto` from apt (with the packaged service stopped), then `mosquitto -v` in the background, logging to `mosquitto.log`.
  2. Test: the three MQTT modules one at a time. A module fails the job if it fails, logs a `Traceback` or `Exception in thread` (paho-mqtt callback errors don't fail a test on their own), or if `testConnectAndDisconnect` or `testConnectAndCDAManagementStatusPubSub` is skipped.
  3. Check: most of these tests have no assertions, so the job also greps the broker log for all 14 control packet types from `MqttClientControlPacketTest`, the management status round trip and the actuator command delivered to `DeviceDataManager`'s client.
* `coap-server-tests`: runs `tests.integration.connection.test_CoapServerAdapter`. The test starts its own server. The enabled cases discover that server and GET a sensor resource. The job does not install a broker or the GDA. A traceback in the log fails the job. `PENDING_TESTS` is unchanged: `test_DataIntegration` still needs the GDA's files, and `test_CoapClientConnector` needs the GDA so it is not part of this job.

## Repository layout

```text
.
├── .github/workflows/ci.yml   # CI: unit-tests, emulator-tests, mqtt-tests and coap-server-tests
├── .vscode/                   # launch.json and settings.json (per-OS venvs, PYTHONPATH)
├── config/PiotConfig.props    # CDA configuration, read through ConfigUtil
├── programmingtheiot/
│   ├── cda/
│   │   ├── app/               # ConstrainedDeviceApp, DeviceDataManager
│   │   ├── system/            # SystemPerformanceManager, Sensor/ActuatorAdapterManager, CPU/memory tasks
│   │   ├── sim/               # Base*SimTask, simulators, SensorDataGenerator
│   │   ├── emulated/          # Sense-Emu sensor and actuator tasks (Lab 04)
│   │   ├── connection/        # MqttClientConnector (Lab 06); CoapServerAdapter (Lab 08); CoapClientConnector (Lab 09)
│   │   └── embedded/          # I2C sensor tasks for real hardware (upstream shells)
│   ├── common/                # ConfigUtil, ConfigConst, IDataMessageListener, ResourceNameEnum, ...
│   └── data/                  # BaseIotData, SensorData, ActuatorData, SystemPerformanceData, DataUtil
├── simTestData/               # Sample simulated data (upstream)
├── tests/
│   ├── unit/                  # common, data, sim, system
│   └── integration/           # app, system, emulated, connection, embedded
├── requirements.txt           # Core dependencies, all lab modules
├── requirements_cv.txt        # Optional computer vision dependencies
└── .project, .pydevproject    # Eclipse / PyDev project files (upstream)
```

## Upstream attribution, references and license

The project structure, interfaces, configuration logic, constants, and test cases come from Andrew D. King's [cda-python-components](https://github.com/programming-the-iot/cda-python-components), written for *Programming the Internet of Things* and the Connected Devices course. The code follows his conventions: CapWords module names, camelCase functions and variables, and empty `I*` classes as interfaces so they match the Java gateway. The license is MIT; see [LICENSE](LICENSE). Each library below has its own license.

**Upstream (kept as provided):** `BaseIotData`, `ConfigUtil`, `ConfigConst` except the `enableInsecureTLS` key added for Lab 10, `SensorDataGenerator`, the `I*` interfaces, `ResourceNameEnum`, the test modules, the IDE files, and `embedded/`.

**My work:** `cda/app`, `cda/system`, `cda/emulated`, `cda/sim` except `SensorDataGenerator`, `SensorData`, `ActuatorData`, `SystemPerformanceData`, `DataUtil`, `MqttClientConnector` (including TLS and `onActuatorCommandMessage`), `CoapServerAdapter`, `CoapClientConnector`, `HandleActuatorEvent`, the three CoAP resource handlers, `test_MqttClientControlPacket`, `RecordingDataMessageListener` in `test_MqttClientConnector`, the CI workflow, and small edits to `PiotConfig.props` plus two simulator tests and the skip annotations in `test_MqttClientConnector`.

Course and book resources:

- [Programming the IoT exercises (Kanban board)](https://github.com/orgs/programming-the-iot/projects/1)
- [Errata and clarifications](https://labbenchstudios.com/programming-the-iot-book/programming-the-iot-1st-edition/)
- [FAQ](https://github.com/programming-the-iot/book-exercise-tasks/blob/default/FAQ.md)

### Library references

- [aiocoap](http://github.com/chrysn/aiocoap/): Amsüss, Christian and Wasilak, Maciej. aiocoap: Python CoAP Library. Energy Harvesting Solutions, 2013–.
- [APScheduler](https://github.com/agronholm/apscheduler): A. Grönholm. APScheduler. (2020). https://pypi.org/project/APScheduler/
- [psutil](https://github.com/giampaolo/psutil): G. Rodola. Psutil. (2009–2020). https://psutil.readthedocs.io/en/latest/
- [NumPy](https://numpy.org/): NumPy. (2020). https://numpy.org/
- [Matplotlib](https://matplotlib.org/): J. D. Hunter, "Matplotlib: A 2D Graphics Environment", *Computing in Science & Engineering*, vol. 9, no. 3, pp. 90–95, 2007. DOI: https://doi.org/10.5281/zenodo.592536
- [Sense-Emu](https://sense-emu.readthedocs.io/en/v1.1/): The Raspberry Pi Foundation. Sense HAT Emulator. (2016).
- [pisense](https://pisense.readthedocs.io/en/release-0.2/): D. Jones. Pisense. (2016–2018).
- [paho-mqtt](https://www.eclipse.org/paho/): Eclipse Foundation, Inc. Eclipse Paho MQTT Python Client. (2020). https://github.com/eclipse/paho.mqtt.python
- [CoAPthon3](https://github.com/Tanganelli/CoAPthon3): G. Tanganelli, C. Vallati, E. Mingozzi, "CoAPthon: Easy Development of CoAP-based IoT Applications with Python", IEEE World Forum on Internet of Things (WF-IoT 2015).
- Optional computer vision libraries: [imutils](https://pypi.org/project/imutils/) (A. Rosebrock), [opencv-python](https://pypi.org/project/opencv-python/), [opencv-python-headless](https://pypi.org/project/opencv-python-headless/), and [opencv-contrib-python](https://pypi.org/project/opencv-contrib-python/) (O. Heinisuo), and [rtsp](https://pypi.org/project/rtsp/) (M. Stewart).

### License

See [LICENSE](LICENSE). Each referenced library has its own license. If any code or other technology in this work is subject to open source licenses or the intellectual property rights of others, you are responsible for making sure your use complies with them.
