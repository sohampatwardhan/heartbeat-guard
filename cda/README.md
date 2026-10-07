# Programming the IoT: Constrained Device App (Python)

This is Soham Patwardhan's implementation of the **Constrained Device Application (CDA)** for
TELE 6530 Connected Devices at Northeastern University. The course follows Andrew King's book
[Programming the Internet of Things](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401/)
(O'Reilly, 2021). The repository is a fork of the instructor's
[cda-python-components](https://github.com/programming-the-iot/cda-python-components) shell
project, and is filled in one lab module at a time.

The implementation currently covers **Lab Modules 01 through 04**: system performance monitoring,
simulated sensors and actuators, and SenseHAT emulation through Sense-Emu and pisense.

## Contents

- [Overview](#overview)
- [Progress by lab module](#progress-by-lab-module)
- [Architecture](#architecture)
  - [Class diagram](#class-diagram)
  - [Telemetry sequence](#telemetry-sequence)
  - [Actuation sequence](#actuation-sequence)
- [Setup](#setup)
- [Running the CDA](#running-the-cda)
- [Testing](#testing)
- [Continuous integration](#continuous-integration)
- [Repository layout](#repository-layout)
- [Upstream attribution, references, and license](#upstream-attribution-references-and-license)

## Overview

The Programming the IoT architecture has three tiers:

- **Constrained Device Application (CDA, this repository, Python):** runs on or near the device. It
  collects telemetry (sensor readings and its own CPU and memory use), applies simple local
  analytics, and drives actuators.
- **Gateway Device Application (GDA, Java):** aggregates and analyzes CDA data and sends commands back
  down. It connects to the CDA over MQTT and CoAP in later lab modules.
- **Cloud Service Functions (CSF):** storage, analytics, and visualization in the cloud.

Through Lab 04 the CDA runs standalone. `ConstrainedDeviceApp` starts a `DeviceDataManager`, which owns three managers:

- `SystemPerformanceManager` polls CPU and memory utilization with `psutil`.
- `SensorAdapterManager` polls humidity, pressure, and temperature sensor tasks.
- `ActuatorAdapterManager` dispatches actuation commands to the HVAC, humidifier, and (in emulator
  mode) LED display tasks.

Each sensor and actuator task is either a **simulator** (Lab 03) or a **SenseHAT emulator**
task backed by the Sense-Emu GUI (Lab 04). The `enableEmulator` flag in
[`config/PiotConfig.props`](config/PiotConfig.props) chooses between them. The one piece of local
analytics so far is a thermostat rule: a temperature reading outside
`[triggerHvacTempFloor, triggerHvacTempCeiling]` turns the HVAC on, and a reading inside that
range turns it off.

## Progress by lab module

Lab write-ups are kept in
[sohampatwardhan/book-exercise-docs](https://github.com/sohampatwardhan/book-exercise-docs), which
is based on the course's
[book-exercise-docs](https://github.com/programming-the-iot/book-exercise-docs) template.

| Lab | Topic | Status | CDA work | Write-up |
| --- | --- | --- | --- | --- |
| 01 | Setup | Done | Development environment: fork, Python virtual environment, IDE (no CDA code changes) | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule01/README-CDA.md) |
| 02 | Create initial apps | Done ([#1](https://github.com/sohampatwardhan/cda-python-components/pull/1)) | `SystemPerformanceManager` with CPU and memory utilization tasks on an APScheduler job | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule02/README-CDA.md) |
| 03 | Data simulation | Done ([#2](https://github.com/sohampatwardhan/cda-python-components/pull/2)) | Data containers, sensor and actuator simulators, adapter managers, `DeviceDataManager` with the HVAC trigger | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule03/README-CDA.md) |
| 04 | Data emulation | Done ([#4](https://github.com/sohampatwardhan/cda-python-components/pull/4), CI from [#3](https://github.com/sohampatwardhan/cda-python-components/pull/3)) | Sense-Emu sensor and actuator emulator tasks, loaded dynamically when `enableEmulator = True` | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule04/README-CDA.md) |
| 05 | Data management | Pending | `DataUtil` JSON conversion (its unit tests are currently skipped in CI) | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule05/README-CDA.md) |
| 06 | MQTT client (CDA) | Pending | `MqttClientConnector` | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule06/README-CDA.md) |
| 07 | MQTT client (GDA) | Pending | GDA only | n/a |
| 08 | CoAP server | Pending | `CoapServerAdapter` and resource handlers | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule08/README-CDA.md) |
| 09 | CoAP clients | Pending | `CoapClientConnector` | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule09/README-CDA.md) |
| 10 | Edge integration | Pending | | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule10/README-CDA.md) |
| 11 | Cloud integration | Pending | GDA and CSF only | n/a |
| 12 | Semester project | Pending | | [README-CDA](https://github.com/sohampatwardhan/book-exercise-docs/blob/default/labmodule12/README-CDA.md) |

The `connection/` and `embedded/` packages and `DataUtil` are still the upstream shells. They are
imported but not wired in yet.

## Architecture

| Package | Role |
| --- | --- |
| `programmingtheiot.cda.app` | `ConstrainedDeviceApp` (entry point) and `DeviceDataManager` (coordinator and `IDataMessageListener`) |
| `programmingtheiot.cda.system` | The system performance, sensor adapter, and actuator adapter managers, plus the CPU and memory utilization tasks |
| `programmingtheiot.cda.sim` | `BaseSensorSimTask` and `BaseActuatorSimTask`, their simulator subclasses, and `SensorDataGenerator` |
| `programmingtheiot.cda.emulated` | SenseHAT emulator tasks, which subclass the same two base classes and use pisense |
| `programmingtheiot.data` | `BaseIotData`, `SensorData`, `ActuatorData`, and `SystemPerformanceData` |
| `programmingtheiot.common` | `ConfigUtil` (singleton over `PiotConfig.props`), `ConfigConst`, `IDataMessageListener`, and `ResourceNameEnum` |

Some design points worth knowing:

- **One listener interface.** Every manager reports upward through `IDataMessageListener`.
  `DeviceDataManager` implements it, registers itself with each manager it creates, and caches the
  latest `SensorData`, `SystemPerformanceData`, and actuator response by name.
- **Simulator or emulator, same base classes.** The emulator tasks subclass `BaseSensorSimTask`
  and `BaseActuatorSimTask`. Sensor emulators override `generateTelemetry()` to read
  `SenseHAT.environ`. Actuator emulators override `_activateActuator()` and
  `_deactivateActuator()` to drive `SenseHAT.screen`. The base class still handles type checks,
  filters out repeated commands, and builds the response.
- **pisense is imported only in emulator mode.** When `enableEmulator = True`,
  `SensorAdapterManager` and `ActuatorAdapterManager` load the emulator classes with
  `importlib.import_module()`. In simulator mode, pisense and GTK are never imported.
- **Scheduling.** `SystemPerformanceManager` and `SensorAdapterManager` each own an APScheduler
  `BackgroundScheduler` that calls `handleTelemetry()` every `pollCycleSecs` seconds.
- **Simulated data.** In simulator mode, `SensorAdapterManager` uses `SensorDataGenerator` to build
  a daily sine-wave data set for each sensor between the configured `*SimFloor` and
  `*SimCeiling`. Each simulator steps through its data set one entry per poll.
- **Upstream transmission is a stub.** `DeviceDataManager._handleUpstreamTransmission()` only logs
  for now. MQTT and CoAP arrive in Labs 06 to 09.

### Class diagram

The CDA as of Lab 04. Packages are shown as namespaces. `IActuatorSimTask` and `ISensorSimTask`
also exist in `sim/` as optional upstream interfaces, but the base classes don't extend them, so
they're left out.

```mermaid
classDiagram
    direction TB

    namespace app {
        class ConstrainedDeviceApp {
            -dataMgr : DeviceDataManager
            -isStarted : bool
            +startApp()
            +stopApp(code)
            +isAppStarted() bool
        }
        class DeviceDataManager {
            -sensorDataCache : dict
            -actuatorResponseCache : dict
            -systemPerformanceDataCache : dict
            -handleTempChangeOnDevice : bool
            -triggerHvacTempFloor : float
            -triggerHvacTempCeiling : float
            +startManager()
            +stopManager()
            -_handleSensorDataAnalysis(data)
            -_handleUpstreamTransmission(resourceName, msg)
        }
    }

    namespace common {
        class IDataMessageListener {
            <<interface>>
            +handleSensorMessage(data) bool
            +handleSystemPerformanceMessage(data) bool
            +handleActuatorCommandMessage(data) ActuatorData
            +handleActuatorCommandResponse(data) bool
            +handleIncomingMessage(resourceEnum, msg) bool
            +getLatestSensorDataFromCache(name) SensorData
        }
        class ConfigUtil {
            <<Singleton>>
            +getProperty(section, key, defaultVal) str
            +getBoolean(section, key) bool
            +getInteger(section, key, defaultVal) int
            +getFloat(section, key, defaultVal) float
        }
    }

    namespace system {
        class SystemPerformanceManager {
            -scheduler : BackgroundScheduler
            -pollRate : int
            +handleTelemetry()
            +setDataMessageListener(listener) bool
            +startManager()
            +stopManager()
        }
        class BaseSystemUtilTask {
            +getName() str
            +getTypeID() int
            +getTelemetryValue() float
        }
        class SystemCpuUtilTask {
            +getTelemetryValue() float
        }
        class SystemMemUtilTask {
            +getTelemetryValue() float
        }
        class SensorAdapterManager {
            -scheduler : BackgroundScheduler
            -pollRate : int
            -useEmulator : bool
            -locationID : str
            +handleTelemetry()
            +setDataMessageListener(listener) bool
            +startManager() bool
            +stopManager() bool
        }
        class ActuatorAdapterManager {
            -useEmulator : bool
            -locationID : str
            +sendActuatorCommand(data) ActuatorData
            +setDataMessageListener(listener) bool
        }
    }

    namespace sim {
        class SensorDataGenerator {
            +generateDailyEnvironmentHumidityDataSet() SensorDataSet
            +generateDailyEnvironmentPressureDataSet() SensorDataSet
            +generateDailyIndoorTemperatureDataSet() SensorDataSet
        }
        class BaseSensorSimTask {
            -dataSet : SensorDataSet
            -useRandomizer : bool
            -latestSensorData : SensorData
            +generateTelemetry() SensorData
            +getTelemetryValue() float
            +getLatestTelemetry() SensorData
        }
        class HumiditySensorSimTask
        class PressureSensorSimTask
        class TemperatureSensorSimTask
        class BaseActuatorSimTask {
            -lastKnownCommand : int
            -lastKnownValue : float
            -lastKnownState : str
            +updateActuator(data) ActuatorData
            #_activateActuator(val, stateData) int
            #_deactivateActuator(val, stateData) int
        }
        class HvacActuatorSimTask
        class HumidifierActuatorSimTask
    }

    namespace emulated {
        class HumiditySensorEmulatorTask {
            +generateTelemetry() SensorData
        }
        class PressureSensorEmulatorTask {
            +generateTelemetry() SensorData
        }
        class TemperatureSensorEmulatorTask {
            +generateTelemetry() SensorData
        }
        class HvacEmulatorTask {
            #_activateActuator(val, stateData) int
            #_deactivateActuator(val, stateData) int
        }
        class HumidifierEmulatorTask {
            #_activateActuator(val, stateData) int
            #_deactivateActuator(val, stateData) int
        }
        class LedDisplayEmulatorTask {
            #_activateActuator(val, stateData) int
            #_deactivateActuator(val, stateData) int
        }
        class SenseHAT {
            <<pisense>>
            +environ
            +screen
        }
    }

    namespace data {
        class BaseIotData {
            -name : str
            -typeID : int
            -locationID : str
            -timeStamp : str
            -statusCode : int
            +updateData(data)
            #_handleUpdateData(data)
        }
        class SensorData {
            -value : float
            +getValue() float
            +setValue(newVal)
        }
        class ActuatorData {
            -command : int
            -value : float
            -stateData : str
            -isResponse : bool
            +setCommand(command)
            +setAsResponse()
            +isResponseFlagEnabled() bool
        }
        class SystemPerformanceData {
            -cpuUtil : float
            -memUtil : float
            -diskUtil : float
            +setCpuUtilization(cpuUtil)
            +setMemoryUtilization(memUtil)
        }
    }

    ConstrainedDeviceApp *-- DeviceDataManager
    IDataMessageListener <|.. DeviceDataManager
    DeviceDataManager *-- SystemPerformanceManager : enableSystemPerformance
    DeviceDataManager *-- SensorAdapterManager : enableSensing
    DeviceDataManager *-- ActuatorAdapterManager

    SystemPerformanceManager --> IDataMessageListener : dataMsgListener
    SensorAdapterManager --> IDataMessageListener : dataMsgListener
    ActuatorAdapterManager --> IDataMessageListener : dataMsgListener

    SystemPerformanceManager *-- SystemCpuUtilTask
    SystemPerformanceManager *-- SystemMemUtilTask
    BaseSystemUtilTask <|-- SystemCpuUtilTask
    BaseSystemUtilTask <|-- SystemMemUtilTask
    SystemPerformanceManager ..> SystemPerformanceData : creates

    SensorAdapterManager o-- "3" BaseSensorSimTask : humidity, pressure, temp
    SensorAdapterManager ..> SensorDataGenerator : simulator mode
    BaseSensorSimTask <|-- HumiditySensorSimTask
    BaseSensorSimTask <|-- PressureSensorSimTask
    BaseSensorSimTask <|-- TemperatureSensorSimTask
    BaseSensorSimTask <|-- HumiditySensorEmulatorTask
    BaseSensorSimTask <|-- PressureSensorEmulatorTask
    BaseSensorSimTask <|-- TemperatureSensorEmulatorTask
    BaseSensorSimTask ..> SensorData : creates

    ActuatorAdapterManager o-- "2..3" BaseActuatorSimTask : humidifier, hvac, led display
    BaseActuatorSimTask <|-- HvacActuatorSimTask
    BaseActuatorSimTask <|-- HumidifierActuatorSimTask
    BaseActuatorSimTask <|-- HvacEmulatorTask
    BaseActuatorSimTask <|-- HumidifierEmulatorTask
    BaseActuatorSimTask <|-- LedDisplayEmulatorTask
    BaseActuatorSimTask ..> ActuatorData : creates response

    HumiditySensorEmulatorTask --> SenseHAT : environ.humidity
    PressureSensorEmulatorTask --> SenseHAT : environ.pressure
    TemperatureSensorEmulatorTask --> SenseHAT : environ.temperature
    HvacEmulatorTask --> SenseHAT : screen
    HumidifierEmulatorTask --> SenseHAT : screen
    LedDisplayEmulatorTask --> SenseHAT : screen

    BaseIotData <|-- SensorData
    BaseIotData <|-- ActuatorData
    BaseIotData <|-- SystemPerformanceData

    DeviceDataManager ..> ConfigUtil : PiotConfig.props
    note for ConfigUtil "Also read by every manager, the emulator tasks (enableEmulator), and BaseIotData (deviceLocationID)"
```

### Telemetry sequence

One `SensorAdapterManager` poll cycle. `SystemPerformanceManager` follows the same pattern on its
own scheduler: it reads `SystemCpuUtilTask` and `SystemMemUtilTask`, builds a
`SystemPerformanceData`, and calls `handleSystemPerformanceMessage()`.

```mermaid
sequenceDiagram
    autonumber
    participant SCH as BackgroundScheduler<br/>(APScheduler)
    participant SAM as SensorAdapterManager
    participant TASK as Sensor task<br/>(BaseSensorSimTask subclass)
    participant SRC as SensorDataSet or<br/>pisense SenseHAT
    participant DDM as DeviceDataManager<br/>(IDataMessageListener)
    participant AAM as ActuatorAdapterManager

    Note over SCH,SAM: startManager() starts the scheduler.<br/>handleTelemetry() runs every pollCycleSecs (5 s in PiotConfig.props).
    SCH->>SAM: handleTelemetry()
    loop for each of humidityAdapter, pressureAdapter, tempAdapter
        SAM->>TASK: generateTelemetry()
        alt enableEmulator = False (simulator task)
            TASK->>SRC: dataSet.getDataEntry(dataSetIndex)
            SRC-->>TASK: value (index wraps at end of set)
        else enableEmulator = True (emulator task)
            TASK->>SRC: sh.environ.humidity / pressure / temperature
            SRC-->>TASK: value read from Sense-Emu
        end
        TASK->>TASK: new SensorData(name, typeID), setValue(value)
        TASK-->>SAM: SensorData
        SAM->>SAM: sensorData.setLocationID(locationID)
        SAM->>DDM: handleSensorMessage(sensorData)
        DDM->>DDM: sensorDataCache[name] = sensorData
        DDM->>DDM: _handleSensorDataAnalysis(sensorData)
        opt handleTempChangeOnDevice and typeID == TEMP_SENSOR_TYPE
            alt value > triggerHvacTempCeiling
                DDM->>DDM: ActuatorData(HVAC), command ON, value = ceiling
            else value < triggerHvacTempFloor
                DDM->>DDM: ActuatorData(HVAC), command ON, value = floor
            else within range
                DDM->>DDM: ActuatorData(HVAC), command OFF
            end
            DDM->>DDM: handleActuatorCommandMessage(ad)
            DDM->>AAM: sendActuatorCommand(ad)
            Note right of AAM: Continues in the<br/>actuation sequence diagram
        end
        DDM-->>SAM: True
    end
```

### Actuation sequence

An actuation command travelling down to the Sense-Emu LED matrix. In the running CDA the only
source of commands so far is the temperature rule above, which always targets the HVAC. The
humidifier and LED display paths are exercised by the emulator integration tests.

```mermaid
sequenceDiagram
    autonumber
    participant SRC as Command source<br/>(in the CDA: DDM<br/>temperature analytics)
    participant DDM as DeviceDataManager<br/>(IDataMessageListener)
    participant AAM as ActuatorAdapterManager
    participant TASK as Emulator task<br/>(HvacEmulatorTask, HumidifierEmulatorTask,<br/>or LedDisplayEmulatorTask)
    participant SH as pisense SenseHAT<br/>(emulate = True)
    participant GUI as sense_emu_gui<br/>LED matrix

    Note over AAM,TASK: enableEmulator = True. With the simulators,<br/>HvacActuatorSimTask / HumidifierActuatorSimTask<br/>log an ON / OFF banner instead and there is no LED display task.
    SRC->>DDM: handleActuatorCommandMessage(ad)
    DDM->>AAM: sendActuatorCommand(ad)
    Note right of AAM: test_ActuatorEmulatorManager enters here directly,<br/>with DefaultDataMessageListener as the listener
    alt ad is a response, or ad.locationID != deviceLocationID, or no actuator for ad.typeID
        AAM-->>DDM: None (logged and ignored)
    else valid command
        AAM->>TASK: updateActuator(ad), chosen by typeID<br/>(HVAC 1001, humidifier 1002, LED display 2001)
        alt command, value, and stateData repeat the last command
            TASK-->>AAM: None (ignored)
            AAM-->>DDM: None
        else new command
            alt command == ON
                TASK->>TASK: _activateActuator(value, stateData)
                TASK->>SH: screen.scroll_text("HVAC ON: 20.0C" / "HUMIDIFIER ON: 40.0%" / stateData)
            else command == OFF
                TASK->>TASK: _deactivateActuator(value, stateData)
                TASK->>SH: HVAC / humidifier: scroll_text("... OFF"), sleep(5), clear()<br/>LED display: clear()
            end
            SH->>GUI: write frames to the shared screen file<br/>(rpi-sense-emu-screen in /dev/shm or /tmp)
            GUI-->>GUI: render the 8x8 LED matrix
            SH-->>TASK: returns when scrolling finishes
            TASK->>TASK: response = copy of ad,<br/>setStatusCode(0, or -1 on failure), setAsResponse()
            TASK-->>AAM: response
            AAM->>DDM: handleActuatorCommandResponse(response)
            DDM->>DDM: actuatorResponseCache[name] = response
            DDM->>DDM: _handleUpstreamTransmission(CDA_ACTUATOR_RESPONSE_RESOURCE, msg)
            Note right of DDM: Logs only for now: MQTT / CoAP arrive in Labs 06+,<br/>and DataUtil JSON conversion is still a Lab 05 shell.
            DDM-->>AAM: True
            AAM-->>DDM: response
        end
    end
    DDM-->>SRC: response (or None)
```

## Setup

All commands run from the repository root.

### 1. Virtual environment and dependencies

The upstream VS Code settings and launch configuration in [`.vscode/`](.vscode) expect one virtual
environment per OS in the repository root: `.venv-macos`, `.venv-linux` (Linux or WSL), and
`.venv-win`. All of these are ignored by `.gitignore`.

```bash
python3 -m venv .venv-macos          # or .venv-linux
source .venv-macos/bin/activate
pip install -r requirements.txt
```

[`requirements.txt`](requirements.txt) holds the libraries for every lab module (APScheduler and
psutil from Chapter 2; numpy, matplotlib, sense-emu, and pisense from Chapter 3; paho-mqtt below
2.0 from Chapter 6; CoAPthon3 and aiocoap from Chapter 9).
[`requirements_cv.txt`](requirements_cv.txt) is optional and only needed for the computer vision
examples.

Both the CDA and the tests import from the repository root and from `tests/`, so set
`PYTHONPATH` in each shell (VS Code does this through `.vscode/settings.json`):

```bash
export PYTHONPATH=.:tests            # Windows: set PYTHONPATH=.;tests
```

### 2. Sense-Emu emulator (Lab 04)

You only need this to run in emulator mode or to run the emulator integration tests. The
simulators work without it.

Sense-Emu's GUI (`sense_emu_gui`) needs GTK 3 and PyGObject. pisense 0.2 still imports
`pkg_resources`, which setuptools 81 removed, so pin `setuptools<81`.

**macOS (Homebrew, Python 3.14).** See the macOS notes in
[PIOT-CFG-04-001](https://github.com/programming-the-iot/book-exercise-tasks/issues/50) and the
[Sense-Emu alternate-platform instructions](https://sense-emu.readthedocs.io/en/v1.1/install.html).

```bash
brew install python@3.14 gtk+3 pygobject3
python3.14 -m venv .venv-macos
source .venv-macos/bin/activate
pip install -r requirements.txt pycairo pygobject 'setuptools<81'
```

**Ubuntu / WSL 2.** The CI job uses these same packages:

```bash
sudo apt-get install -y xvfb pkg-config libcairo2-dev libgirepository-2.0-dev gir1.2-gtk-3.0
pip install -r requirements.txt pycairo pygobject 'setuptools<81'
```

### 3. Patch sense-emu and pisense (PIOT-CFG-04-001)

sense-emu 1.2.1 and pisense 0.2 predate current numpy and Pillow, so both need a one-line patch
in the virtual environment's `site-packages`
([PIOT-CFG-04-001](https://github.com/programming-the-iot/book-exercise-tasks/issues/50), step 6):

| File | Change | Why |
| --- | --- | --- |
| `sense_emu/gui.py` | `rgb_array.tostring()` becomes `rgb_array.tobytes()` | numpy removed `tostring()` |
| `pisense/anim.py` | `draw.textsize(...)` becomes `draw.textbbox((0, 0), ...)` | Pillow removed `ImageDraw.textsize()` |

This is the same script the CI workflow runs. Run it with the virtual environment active. It
fails loudly if a target line isn't found exactly once, for example if it has already been
applied.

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

### 4. Start the emulator and enable it

Start the GUI in its own terminal and leave it running:

```bash
sense_emu_gui
```

Then set `enableEmulator = True` in the `[ConstrainedDevice]` section of
[`config/PiotConfig.props`](config/PiotConfig.props). The committed value is `False`, so the
simulators remain the default and nothing needs GTK unless you opt in.

## Running the CDA

```bash
export PYTHONPATH=.:tests
python programmingtheiot/cda/app/ConstrainedDeviceApp.py              # uses ./config/PiotConfig.props
python programmingtheiot/cda/app/ConstrainedDeviceApp.py -c my.props  # custom configuration file
```

The CDA starts its managers and polls every `pollCycleSecs` seconds. It stops after about 65 seconds
unless `runForever = True`. Ctrl+C also stops it cleanly. In VS Code, use the
**Programming the IoT - CDA Implementation** launch configuration.

These `[ConstrainedDevice]` keys in `PiotConfig.props` control behavior through Lab 04:

| Key | Default | Effect |
| --- | --- | --- |
| `enableEmulator` | `False` | `True` uses the Sense-Emu emulator tasks; `False` uses the simulators |
| `enableSystemPerformance` | `True` | Creates `SystemPerformanceManager` |
| `enableSensing` | `True` | Creates `SensorAdapterManager` |
| `pollCycleSecs` | `5` | Poll interval for both schedulers (60 if missing or not positive) |
| `deviceLocationID` | `constraineddevice001` | Stamped on all data. `ActuatorAdapterManager` ignores commands for other IDs |
| `handleTempChangeOnDevice` | `True` | Enables the HVAC thermostat rule in `DeviceDataManager` |
| `triggerHvacTempFloor`, `triggerHvacTempCeiling` | `18.0`, `20.0` | Below the floor or above the ceiling sends HVAC ON; in range sends HVAC OFF |
| `humiditySimFloor` / `Ceiling`, `pressureSimFloor` / `Ceiling`, `tempSimFloor` / `Ceiling` | 35 to 45, 990 to 1010, 15 to 25 | Ranges for the simulated daily data sets |
| `runForever` | `False` | Keeps the CDA running until interrupted |

`enableSimulator`, `enableSenseHAT`, and the MQTT and CoAP flags are present but don't change
behavior yet. Actuation is always enabled.

## Testing

Tests live under [`tests/`](tests) and mirror the source packages:

- **Unit tests** (`tests/unit`) cover `ConfigUtil`, the data containers, the sensor and actuator
  simulators, and the CPU and memory tasks. They need no external services.
- **Integration tests** (`tests/integration`) exercise the managers and the app end to end.
  Some also need Sense-Emu, an MQTT broker, a CoAP peer, or the GDA.

**Run each test module in its own process.** `test_ConfigUtilCustom` reloads the `ConfigUtil`
singleton with a different configuration file. Any test that runs after it in the same process
sees the wrong config. For example, `test_BaseIotData` fails if run after it. So avoid
`unittest discover` across the whole tree and run modules one at a time:

```bash
export PYTHONPATH=.:tests

# one module
python -m unittest -v tests.unit.data.test_SensorData

# every unit test module, one process each
for f in $(find tests/unit -name 'test_*.py' | sort); do
  python -m unittest "$(echo "${f%.py}" | tr / .)" || echo "FAILED: $f"
done
```

`tests.unit.data.test_DataUtil` and `tests.unit.data.test_DataIntegration` fail until Lab 05
implements `DataUtil`. Every other unit test passes.

Integration tests that pass through Lab 04:

| Mode | Modules |
| --- | --- |
| Simulators (`enableEmulator = False`) | `tests.integration.app.test_ConstrainedDeviceApp`, `tests.integration.app.test_DeviceDataManagerNoComms`, `tests.integration.system.test_SystemPerformanceManager`, `tests.integration.system.test_SensorAdapterManager`, `tests.integration.system.test_ActuatorAdapterManager` |
| Emulator (`sense_emu_gui` running, `enableEmulator = True`) | All nine modules in `tests.integration.emulated`: `test_SenseHatEmulatorQuick`, `test_HumidityEmulatorTask`, `test_PressureEmulatorTask`, `test_TemperatureEmulatorTask`, `test_HumidifierEmulatorTask`, `test_HvacEmulatorTask`, `test_LedDisplayEmulatorTask`, `test_SensorEmulatorManager`, `test_ActuatorEmulatorManager` |

The emulator tests scroll text on the Sense-Emu LED matrix, so each one takes tens of seconds.
The tests under `tests/integration/connection` and the remaining `DeviceDataManager*` tests target
later lab modules.

## Continuous integration

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on pushes to `default` and
`labmodule*`, on pull requests to `default`, and on manual dispatch. Both jobs use Ubuntu and
Python 3.14 with `PYTHONPATH` set to the workspace root and `tests/`.

- **`unit-tests`** installs `requirements.txt` and runs every `tests/unit` module in its own
  process. It skips the modules listed in `PENDING_TESTS` (currently `test_DataUtil` and
  `test_DataIntegration`) with a notice. Remove an entry when its lab lands so the test starts
  gating merges.
- **`emulator-tests`** runs the Lab 04 emulator integration tests headless:
  1. Installs Xvfb and the GTK 3 / GObject introspection packages, then `requirements.txt`,
     `pycairo`, `pygobject`, and `setuptools<81`.
  2. Applies the PIOT-CFG-04-001 patches shown in [Setup](#3-patch-sense-emu-and-pisense-piot-cfg-04-001).
  3. Starts `Xvfb :99` and `sense_emu_gui` as detached background processes, then waits until
     Sense-Emu's shared files appear in `/dev/shm`.
  4. Sets `enableEmulator = True` in `PiotConfig.props` on the runner only.
  5. Runs the nine `tests.integration.emulated` modules one at a time, each with a 300-second
     timeout, then prints the Sense-Emu and Xvfb logs.

## Repository layout

```text
.
├── .github/workflows/ci.yml   # CI: unit-tests and emulator-tests jobs
├── .vscode/                   # launch.json and settings.json (per-OS venvs, PYTHONPATH)
├── config/PiotConfig.props    # CDA configuration, read through ConfigUtil
├── programmingtheiot/
│   ├── cda/
│   │   ├── app/               # ConstrainedDeviceApp, DeviceDataManager
│   │   ├── system/            # SystemPerformanceManager, Sensor/ActuatorAdapterManager, CPU/memory tasks
│   │   ├── sim/               # Base*SimTask, simulators, SensorDataGenerator
│   │   ├── emulated/          # Sense-Emu sensor and actuator tasks (Lab 04)
│   │   ├── connection/        # MQTT / CoAP clients and server (upstream shells, Labs 06-09)
│   │   └── embedded/          # I2C sensor adapters for real hardware (upstream shells)
│   ├── common/                # ConfigUtil, ConfigConst, IDataMessageListener, ResourceNameEnum, ...
│   └── data/                  # BaseIotData, SensorData, ActuatorData, SystemPerformanceData, DataUtil
├── simTestData/               # Sample simulated data from the instructor's Lab 05 solution
├── tests/
│   ├── unit/                  # common, data, sim, system
│   └── integration/           # app, system, emulated, connection, embedded
├── requirements.txt           # Core dependencies, all lab modules
├── requirements_cv.txt        # Optional computer vision dependencies
└── .project, .pydevproject    # Eclipse / PyDev project files from upstream
```

## Upstream attribution, references, and license

The project structure, interfaces, configuration logic, constants, and test cases come from Andrew
D. King's [cda-python-components](https://github.com/programming-the-iot/cda-python-components),
written for *Programming the Internet of Things* and the Connected Devices course. That includes
`BaseIotData`, `ConfigUtil`, `SensorDataGenerator`, the `I*` interfaces, the `connection/` and
`embedded/` shells, the tests, and the IDE configuration. Soham's lab work is everything under
`cda/app`, `cda/system`, `cda/emulated`, and `cda/sim` (except `SensorDataGenerator`), plus
`SensorData`, `ActuatorData`, `SystemPerformanceData`, the CI workflow, and small changes to
`PiotConfig.props` and two simulator tests. The code follows King's conventions: CapWords module
names, camelCase functions and variables, and empty `I*` classes standing in for interfaces to keep
parity with the Java GDA.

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

See [LICENSE](LICENSE). Each referenced library has its own license. If any code or other
technology in this work is subject to open source licenses or the intellectual property rights
of others, you are responsible for making sure your use complies with them.
