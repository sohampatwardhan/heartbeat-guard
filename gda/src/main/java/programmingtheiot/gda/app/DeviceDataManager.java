/**
 * This class is part of the Programming the Internet of Things
 * project, and is available via the MIT License, which can be
 * found in the LICENSE file at the top level of this repository.
 * 
 * You may find it more helpful to your design to adjust the
 * functionality, constants and interfaces (if there are any)
 * provided within in order to meet the needs of your specific
 * Programming the Internet of Things project.
 */

package programmingtheiot.gda.app;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.time.temporal.ChronoUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IActuatorDataListener;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;

import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.BaseIotData;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SensorData;
import programmingtheiot.data.SystemPerformanceData;
import programmingtheiot.data.SystemStateData;

import programmingtheiot.gda.connection.CloudClientConnector;
import programmingtheiot.gda.connection.ICloudClient;
import programmingtheiot.gda.connection.CoapServerGateway;
import programmingtheiot.gda.connection.IPersistenceClient;
import programmingtheiot.gda.connection.IPubSubClient;
import programmingtheiot.gda.connection.IRequestResponseClient;
import programmingtheiot.gda.connection.MqttClientConnector;
import programmingtheiot.gda.connection.RedisPersistenceAdapter;
import programmingtheiot.gda.connection.SmtpClientConnector;

import programmingtheiot.gda.system.SystemPerformanceManager;

/**
 * Central data hub for the GDA. Owns the SystemPerformanceManager, the
 * MQTT client (MqttClientConnector), the CoAP server (CoapServerGateway)
 * and the cloud client (CloudClientConnector).
 * <p>
 * Implements IDataMessageListener – each manager and connection sends its
 * data here, and this class decides what to do with it. Humidity readings
 * from the CDA go through the Lab 10 humidifier rule, which can send an
 * ActuatorData command back to the CDA. Sensor and system performance
 * data are passed on to the cloud client when it is enabled (Lab 11).
 */
public class DeviceDataManager implements IDataMessageListener
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(DeviceDataManager.class.getName());
	
	// private var's
	
	private boolean enableMqttClient = true;
	private boolean enableCoapServer = false;
	private boolean enableCloudClient = false;
	private boolean enableSmtpClient = false;
	private boolean enablePersistenceClient = false;
	private boolean enableSystemPerf = false;
	
	private IActuatorDataListener actuatorDataListener = null;
	private IPubSubClient mqttClient = null;
	private ICloudClient cloudClient = null;
	private IPersistenceClient persistenceClient = null;
	private IRequestResponseClient smtpClient = null;
	private CoapServerGateway coapServer = null;
	private SystemPerformanceManager sysPerfMgr = null;
	
	private ActuatorData   latestHumidifierActuatorData = null;
	private ActuatorData   latestHumidifierActuatorResponse = null;
	private SensorData     latestHumiditySensorData = null;
	private OffsetDateTime latestHumiditySensorTimeStamp = null;
	
	private boolean handleHumidityChangeOnDevice = false;
	private int     lastKnownHumidifierCommand   = ConfigConst.OFF_COMMAND;
	private long    humidityMaxTimePastThreshold = 300;
	private float   nominalHumiditySetting   = 40.0f;
	private float   triggerHumidifierFloor   = 30.0f;
	private float   triggerHumidifierCeiling = 50.0f;
	
	// QoS for commands published to the CDA, from [Mqtt.GatewayService] defaultQoS
	private int     actuatorCommandQos = ConfigConst.DEFAULT_QOS;
	
	// The energy feature is opt-in so earlier labs still run with their original setup.
	private EnergyHealthMonitor energyHealth;
	private ScheduledExecutorService energyTimer;
	private Path latestDataDirectory;
	private static final String POWER_LABEL = "power-watts";

	// constructors
	
	/**
	 * Default. Reads the connection flags from the GatewayDevice section of
	 * the config file, then creates the managers and connections.
	 * 
	 */
	public DeviceDataManager()
	{
		super();
		
		ConfigUtil configUtil = ConfigUtil.getInstance();
		
		this.enableMqttClient =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_MQTT_CLIENT_KEY);
		
		this.enableCoapServer =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_COAP_SERVER_KEY);
		
		this.enableCloudClient =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_CLOUD_CLIENT_KEY);
		
		this.enableSmtpClient =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_SMTP_CLIENT_KEY);
		
		this.enablePersistenceClient =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_PERSISTENCE_CLIENT_KEY);
		
		loadHumidityRules(configUtil);
		if (configUtil.getBoolean(ConfigConst.GATEWAY_DEVICE, "enableEnergyHeartbeat")) {
			int staleSeconds = Math.max(2, configUtil.getInteger(
				ConfigConst.GATEWAY_DEVICE, "energyStaleSeconds", 90));
			this.energyHealth = new EnergyHealthMonitor(TimeUnit.SECONDS.toNanos(staleSeconds));
			this.latestDataDirectory = Path.of(configUtil.getProperty(
				ConfigConst.GATEWAY_DEVICE, "energyLatestDataDir", "var/labmodule12"));
		}
		
		initManager();
	}
	
	/**
	 * Constructor that takes the connection flags directly instead of
	 * reading them from the config file (useful for tests).
	 * 
	 * @param enableMqttClient True to use the MQTT client.
	 * @param enableCoapClient True to use the CoAP server.
	 * @param enableCloudClient True to use the cloud client.
	 * @param enableSmtpClient True to use the SMTP client.
	 * @param enablePersistenceClient True to use the persistence client.
	 */
	public DeviceDataManager(
		boolean enableMqttClient,
		boolean enableCoapClient,
		boolean enableCloudClient,
		boolean enableSmtpClient,
		boolean enablePersistenceClient)
	{
		super();
		
		this.enableMqttClient        = enableMqttClient;
		this.enableCoapServer        = enableCoapClient;
		this.enableCloudClient       = enableCloudClient;
		this.enableSmtpClient        = enableSmtpClient;
		this.enablePersistenceClient = enablePersistenceClient;
		
		loadHumidityRules(ConfigUtil.getInstance());
		
		initManager();
	}
	
	
	// public methods
	
	/**
	 * Handles an actuator command response from the CDA. Logs it and, if it's
	 * flagged as a response, warns when its error flag is set.
	 * 
	 * @param resourceName The resource the response came from.
	 * @param data The ActuatorData response.
	 * @return boolean True if data is non-null; false otherwise.
	 */
	@Override
	public boolean handleActuatorCommandResponse(ResourceNameEnum resourceName, ActuatorData data)
	{
		if (data != null) {
			_Logger.info("Handling actuator response: " + data.getName());
			
			// optional for now – publishing back to the CDA comes in Part 03
			//this.handleIncomingDataAnalysis(resourceName, data);
			
			if (data.isResponseFlagEnabled() && data.hasError()) {
				_Logger.warning("Error flag set for ActuatorData response.");
			}
			
			if (ConfigConst.HUMIDIFIER_ACTUATOR_NAME.equals(data.getName())) {
				this.latestHumidifierActuatorResponse = data;
			}
			
			return true;
		} else {
			return false;
		}
	}

	/**
	 * Handles an actuator command request (e.g. from the cloud). Not used
	 * yet – logs the request only.
	 * 
	 * @param resourceName The resource the request is for.
	 * @param data The ActuatorData command.
	 * @return boolean True if data is non-null; false otherwise.
	 */
	@Override
	public boolean handleActuatorCommandRequest(ResourceNameEnum resourceName, ActuatorData data)
	{
		if (data != null) {
			_Logger.info("Handling actuator request: " + data.getName());
			
			if (data.hasError()) {
				_Logger.warning("Error flag set for ActuatorData instance.");
			}
			
			sendActuatorCommandtoCda(resourceName, data);
			
			return true;
		} else {
			return false;
		}
	}

	/**
	 * Handles a generic incoming message – usually JSON for an ActuatorData
	 * or SystemStateData instance.
	 * 
	 * @param resourceName The resource the message came from.
	 * @param msg The message.
	 * @return boolean True if msg is non-null and not empty; false otherwise.
	 */
	@Override
	public boolean handleIncomingMessage(ResourceNameEnum resourceName, String msg)
	{
		if (resourceName != null && msg != null && ! msg.trim().isEmpty()) {
			try {
				if (resourceName == ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE) {
					_Logger.info("Handling incoming ActuatorData message: " + msg);
					
					// parse before sending, so a payload that is not ActuatorData
					// never becomes a command on the CDA
					ActuatorData ad = DataUtil.getInstance().jsonToActuatorData(msg);
					
					if (ad == null) {
						return false;
					}
					
					sendActuatorCommandtoCda(resourceName, ad);
					return true;
				}
				
				_Logger.info("Handling incoming generic message: " + msg);
				return true;
			} catch (Exception e) {
				_Logger.log(
					Level.WARNING,
					"Failed to process incoming message for resource: " + resourceName,
					e);
			}
		} else {
			_Logger.warning("Incoming message has no data. Ignoring for resource: " + resourceName);
		}
		
		return false;
	}

	/**
	 * Handles a sensor message from the CDA. Logs it, warns if its error
	 * flag is set and converts it to JSON for the upstream transmission.
	 * 
	 * @param resourceName The resource the message came from.
	 * @param data The SensorData.
	 * @return boolean True if data is non-null; false otherwise.
	 */
	@Override
	public boolean handleSensorMessage(ResourceNameEnum resourceName, SensorData data)
	{
		if (data != null) {
			_Logger.info("Handling sensor message: " + data.getName());
			
			if (data.hasError()) {
				_Logger.warning("Error flag set for SensorData instance.");
			}
			
			if (this.energyHealth != null && POWER_LABEL.equals(data.getName())) {
				EnergyHealthMonitor.Observation outcome = this.energyHealth.accept(
					data.getLocationID(), data.getHeartbeatSession(), data.getHeartbeatSequence(), System.nanoTime());
				publishEnergyHealth(data.getLocationID(), outcome);
				if (!outcome.accepted) {
					return false;
				}
			}
			String jsonData = DataUtil.getInstance().sensorDataToJson(data);
			saveLatest("sensor", data.getLocationID(), data.getName(), jsonData);
			
			_Logger.fine("SensorData JSON: " + jsonData);
			
			int qos = ConfigConst.DEFAULT_QOS;
			
			if (this.enablePersistenceClient && this.persistenceClient != null) {
				this.persistenceClient.storeData(resourceName.getResourceName(), qos, data);
			}
			
			this.handleIncomingDataAnalysis(resourceName, data);
			
			handleUpstreamTransmission(resourceName, data);
			
			return true;
		} else {
			return false;
		}
	}

	/**
	 * Handles a system performance message (from the GDA's own
	 * SystemPerformanceManager or the CDA). Logs it, warns if its error flag
	 * is set and converts it to JSON for the upstream transmission.
	 * 
	 * @param resourceName The resource the message came from.
	 * @param data The SystemPerformanceData.
	 * @return boolean True if data is non-null; false otherwise.
	 */
	@Override
	public boolean handleSystemPerformanceMessage(ResourceNameEnum resourceName, SystemPerformanceData data)
	{
		if (data != null) {
			_Logger.info("Handling system performance message: " + data.getName());
			
			if (data.hasError()) {
				_Logger.warning("Error flag set for SystemPerformanceData instance.");
			}
			
			String jsonData = DataUtil.getInstance().systemPerformanceDataToJson(data);
			saveLatest(resourceName == ResourceNameEnum.GDA_SYSTEM_PERF_MSG_RESOURCE
				? "gateway-performance" : "edge-performance", data.getLocationID(), "latest", jsonData);
			
			_Logger.fine("SystemPerformanceData JSON: " + jsonData);
			
			handleUpstreamTransmission(resourceName, data);
			
			return true;
		} else {
			return false;
		}
	}
	
	/**
	 * Sets the listener for actuator data. A null listener is ignored.
	 * 
	 * @param name The name of the listener (not used yet).
	 * @param listener The listener to set.
	 */
	@Override
	public void setActuatorDataListener(String name, IActuatorDataListener listener)
	{
		if (listener != null) {
			this.actuatorDataListener = listener;
		}
	}
	
	/**
	 * Starts the manager and everything it owns (each only if enabled). The
	 * MQTT client connects to the broker; MqttClientConnector subscribes to
	 * the CDA's actuator response, sensor and system performance topics once
	 * the connection completes. The cloud client connects next, then the
	 * SystemPerformanceManager starts. When the CoAP server is enabled it is
	 * started as well.
	 *
	 */
	public void startManager()
	{
		_Logger.info("Starting DeviceDataManager...");
		if (this.energyHealth != null && this.energyTimer == null) {
			this.energyTimer = Executors.newSingleThreadScheduledExecutor();
			this.energyTimer.scheduleAtFixedRate(() -> this.energyHealth.expire(System.nanoTime())
				.forEach(this::publishEnergyHealth), 1L, 1L, TimeUnit.SECONDS);
		}

		if (this.mqttClient != null) {
			if (this.mqttClient.connectClient()) {
				// with the async client this only means the connect was accepted
				_Logger.info("MQTT client connect request accepted.");
				
				// Subscriptions to the CDA topics are made by MqttClientConnector
				// once the connection completes, so they are not repeated here.
			} else {
				_Logger.severe("Failed to connect MQTT client to broker.");
			}
		}
		
		if (this.enableCloudClient && this.cloudClient != null) {
			if (this.cloudClient.connectClient()) {
				_Logger.info("Cloud client connecting.");
			} else {
				_Logger.severe("Failed to connect cloud client.");
			}
		}

		if (this.sysPerfMgr != null) {
			this.sysPerfMgr.startManager();
		}

		if (this.enableCoapServer && this.coapServer != null) {
			if (this.coapServer.startServer()) {
				_Logger.info("CoAP server started.");
			} else {
				_Logger.severe("Failed to start CoAP server. Check log file for details.");
			}
		}

	}
	
	/**
	 * Stops the manager and everything it owns (each only if enabled). The
	 * SystemPerformanceManager stops first, then the MQTT client unsubscribes
	 * from the CDA topics MqttClientConnector subscribed to and disconnects.
	 * When the CoAP server is enabled it is stopped as well.
	 *
	 */
	public void stopManager()
	{
		_Logger.info("Stopping DeviceDataManager...");
		if (this.energyTimer != null) {
			this.energyTimer.shutdownNow();
			this.energyTimer = null;
		}
		
		if (this.sysPerfMgr != null) {
			this.sysPerfMgr.stopManager();
		}

		if (this.mqttClient != null) {
			// these match the subscriptions MqttClientConnector makes on connect
			this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE);
			this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE);
			this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE);

			if (this.mqttClient.disconnectClient()) {
				_Logger.info("Successfully disconnected MQTT client from broker.");
			} else {
				_Logger.severe("Failed to disconnect MQTT client from broker.");
			}
		}

		if (this.enableCoapServer && this.coapServer != null) {
			if (this.coapServer.stopServer()) {
				_Logger.info("CoAP server stopped.");
			} else {
				_Logger.severe("Failed to stop CoAP server. Check log file for details.");
			}
		}

		if (this.enableCloudClient && this.cloudClient != null) {
			if (this.cloudClient.disconnectClient()) {
				_Logger.info("Cloud client disconnected.");
			} else {
				_Logger.info("Cloud client was not disconnected. It may never have connected.");
			}
		}
	}

	
	// private methods

	/** Records health and requests a simulated safe state on an alert transition. */
	private void publishEnergyHealth(String device, EnergyHealthMonitor.Observation observation)
	{
		if (!observation.changed) {
			return;
		}
		_Logger.info("Energy health " + device + " = " + observation.health + ", missed=" + observation.missed);
		SensorData health = new SensorData();
		health.setLocationID(device);
		health.setName("energy-health");
		health.setValue(observation.health.ordinal());
		saveLatest("health", device, "latest", DataUtil.getInstance().sensorDataToJson(health));
		handleUpstreamTransmission(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, health);
		if (observation.health == EnergyHealthMonitor.Health.ALERT) {
			ActuatorData safe = new ActuatorData();
			safe.setTypeID(ConfigConst.HVAC_ACTUATOR_TYPE);
			safe.setLocationID(device);
			safe.setName(ConfigConst.HVAC_ACTUATOR_NAME);
			safe.setCommand(ConfigConst.OFF_COMMAND);
			safe.setStateData("Gateway stale or missing energy samples");
			sendActuatorCommandtoCda(ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, safe);
		}
	}

	/** Saves the latest JSON record as a per-device, per-stream file. */
	private synchronized void saveLatest(String category, String device, String item, String json)
	{
		if (this.latestDataDirectory == null || device == null || item == null) {
			return;
		}
		// Use an unambiguous filesystem encoding. An MQTT identifier is not a path.
		java.util.Base64.Encoder key = java.util.Base64.getUrlEncoder().withoutPadding();
		java.nio.charset.Charset utf8 = java.nio.charset.StandardCharsets.UTF_8;
		String name = category + "." + key.encodeToString(device.getBytes(utf8))
			+ "." + key.encodeToString(item.getBytes(utf8)) + ".json";
		try {
			Files.createDirectories(this.latestDataDirectory);
			Path temp = this.latestDataDirectory.resolve(name + ".tmp");
			Files.writeString(temp, json);
			Files.move(temp, this.latestDataDirectory.resolve(name), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			_Logger.log(Level.WARNING, "Cannot save latest " + category + " data.", e);
		}
	}

	
	/**
	 * Creates the managers and connections this class will use. This does
	 * NOT start them – see {@link #startManager()} and {@link #stopManager()}.
	 * <p>
	 * The SystemPerformanceManager and the MqttClientConnector are created
	 * for now, with this class as their listener; the other connections are
	 * added in later labs. Each reads its own settings from the config file.
	 * 
	 */
	private void initManager()
	{
		ConfigUtil configUtil = ConfigUtil.getInstance();
		
		this.enableSystemPerf =
			configUtil.getBoolean(ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_SYSTEM_PERF_KEY);
		
		if (this.enableSystemPerf) {
			this.sysPerfMgr = new SystemPerformanceManager();
			this.sysPerfMgr.setDataMessageListener(this);
		}
		
		if (this.enableMqttClient) {
			this.mqttClient = new MqttClientConnector();

			// the connector passes incoming CDA messages on to this manager
			this.mqttClient.setDataMessageListener(this);
		}
		
		if (this.enableCoapServer) {
			this.coapServer = new CoapServerGateway(this);
		}
		
		if (this.enableCloudClient) {
			this.cloudClient = new CloudClientConnector();
			this.cloudClient.setDataMessageListener(this);
		}
		
		if (this.enablePersistenceClient) {
			// TODO: implement this as an optional exercise in Lab Module 5
		}
	}
	
	/**
	 * Placeholder for actuator analysis. Sending a command to the CDA is
	 * done by {@link #sendActuatorCommandtoCda(ResourceNameEnum, ActuatorData)},
	 * which the humidity check calls.
	 * 
	 * @param resourceName The resource the data came from.
	 * @param data The ActuatorData.
	 */
	private void handleIncomingDataAnalysis(ResourceNameEnum resourceName, ActuatorData data)
	{
		_Logger.fine("Analyzing incoming actuator data: " + data);
	}
	
	/**
	 * Runs the local humidity rule when the reading is a humidity sensor
	 * and the rule is enabled in the config file.
	 * 
	 * @param resource The resource the reading came from.
	 * @param data The sensor reading.
	 */
	private void handleIncomingDataAnalysis(ResourceNameEnum resource, SensorData data)
	{
		if (data != null
			&& data.getTypeID() == ConfigConst.HUMIDITY_SENSOR_TYPE
			&& this.handleHumidityChangeOnDevice) {
			handleHumiditySensorAnalysis(resource, data);
		}
	}
	
	/**
	 * Analyzes a system state command. Empty for now – the GDA handles
	 * these internally.
	 * 
	 * @param resourceName The resource the data came from.
	 * @param data The SystemStateData.
	 */
	private void handleIncomingDataAnalysis(ResourceNameEnum resourceName, SystemStateData data)
	{
		_Logger.fine("Analyzing incoming system state data: " + data);
	}
	
	/**
	 * Reads the humidifier floor, ceiling, nominal value, and the time a
	 * reading must stay out of range before a command is sent.
	 * 
	 * @param configUtil The shared configuration.
	 */
	private void loadHumidityRules(ConfigUtil configUtil)
	{
		this.handleHumidityChangeOnDevice =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.HANDLE_HUMIDITY_CHANGE_ON_DEVICE_KEY);
		
		this.humidityMaxTimePastThreshold =
			configUtil.getInteger(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.HUMIDITY_MAX_TIME_PAST_THRESHOLD_KEY, 300);
		
		this.nominalHumiditySetting =
			configUtil.getFloat(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.NOMINAL_HUMIDITY_SETTING_KEY, 40.0f);
		
		this.triggerHumidifierFloor =
			configUtil.getFloat(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.TRIGGER_HUMIDIFIER_FLOOR_KEY, 30.0f);
		
		this.triggerHumidifierCeiling =
			configUtil.getFloat(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.TRIGGER_HUMIDIFIER_CEILING_KEY, 50.0f);
		
		if (this.humidityMaxTimePastThreshold < 10 || this.humidityMaxTimePastThreshold > 7200) {
			this.humidityMaxTimePastThreshold = 300;
		}
		
		if (this.triggerHumidifierFloor >= this.nominalHumiditySetting
			|| this.nominalHumiditySetting >= this.triggerHumidifierCeiling) {
			_Logger.warning(
				"Humidity rule needs floor < nominal < ceiling. Using 30 / 40 / 50 instead of " +
				this.triggerHumidifierFloor + " / " + this.nominalHumiditySetting + " / " +
				this.triggerHumidifierCeiling);
			
			this.triggerHumidifierFloor   = 30.0f;
			this.nominalHumiditySetting   = 40.0f;
			this.triggerHumidifierCeiling = 50.0f;
		}
		
		this.actuatorCommandQos =
			configUtil.getInteger(
				ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.DEFAULT_QOS_KEY, ConfigConst.DEFAULT_QOS);
		
		if (this.actuatorCommandQos < 0 || this.actuatorCommandQos > 2) {
			this.actuatorCommandQos = ConfigConst.DEFAULT_QOS;
		}
	}
	
	/**
	 * Sends an ON or OFF humidifier command when humidity stays outside
	 * the configured floor or ceiling for {@code humidityMaxTimePastThreshold}
	 * seconds. The timer starts with the first reading outside the range.
	 * It restarts when a reading comes back inside the range or crosses to
	 * the other side (floor to ceiling, or the reverse), so only a reading
	 * that stays on one side for the whole window sends a command.
	 * While the humidifier is ON, a reading at or above nominal (which
	 * includes one above the ceiling) sends OFF straight away.
	 * Synchronized because MQTT and CoAP threads can both deliver readings.
	 * This is the exercise's basic check, not a full controller.
	 * 
	 * @param resource The resource the reading came from.
	 * @param data The humidity reading.
	 */
	private synchronized void handleHumiditySensorAnalysis(ResourceNameEnum resource, SensorData data)
	{
		_Logger.fine(
			"Analyzing humidity data from CDA: " + data.getLocationID() + ". Value: " + data.getValue());
		
		float   value  = data.getValue();
		boolean isLow  = value < this.triggerHumidifierFloor;
		boolean isHigh = value > this.triggerHumidifierCeiling;
		
		// PIOT-GDA-10-003: turn the humidifier off once the reading itself
		// is back at nominal. Above the ceiling is past nominal too.
		if (this.lastKnownHumidifierCommand == ConfigConst.ON_COMMAND
			&& value >= this.nominalHumiditySetting) {
			_Logger.info("Humidity nominal value reached. Sending OFF actuation event to CDA.");
			
			sendHumidifierCommand(data, ConfigConst.OFF_COMMAND);
			resetHumidityTimer();
			
			return;
		}
		
		if (! isLow && ! isHigh) {
			if (this.latestHumiditySensorData != null) {
				_Logger.fine("Humidity back inside the floor and ceiling. Timer reset.");
			}
			
			resetHumidityTimer();
			
			return;
		}
		
		_Logger.fine("Humidity data from CDA exceeds nominal range.");
		
		boolean timerWasLow =
			this.latestHumiditySensorData != null
			&& this.latestHumiditySensorData.getValue() < this.triggerHumidifierFloor;
		
		if (this.latestHumiditySensorData == null || timerWasLow != isLow) {
			this.latestHumiditySensorData = data;
			this.latestHumiditySensorTimeStamp = getDateTimeFromData(data);
			
			_Logger.fine(
				"Starting humidity nominal exception timer. Waiting for seconds: " +
				this.humidityMaxTimePastThreshold);
			
			return;
		}
		
		long diffSeconds =
			ChronoUnit.SECONDS.between(this.latestHumiditySensorTimeStamp, getDateTimeFromData(data));
		
		_Logger.fine("Checking Humidity value exception time delta: " + diffSeconds);
		
		if (diffSeconds >= this.humidityMaxTimePastThreshold) {
			_Logger.info("Humidity exceptional value reached. Sending actuation event to CDA.");
			
			sendHumidifierCommand(data, isLow ? ConfigConst.ON_COMMAND : ConfigConst.OFF_COMMAND);
			resetHumidityTimer();
		}
	}
	
	/**
	 * Builds a new humidifier command for the reading's location and
	 * sends it to the CDA. The value is the nominal setpoint.
	 * 
	 * @param data The reading that caused the command.
	 * @param command ON or OFF.
	 */
	private void sendHumidifierCommand(SensorData data, int command)
	{
		ActuatorData ad = new ActuatorData();
		ad.setName(ConfigConst.HUMIDIFIER_ACTUATOR_NAME);
		ad.setLocationID(data.getLocationID());
		ad.setTypeID(ConfigConst.HUMIDIFIER_ACTUATOR_TYPE);
		ad.setValue(this.nominalHumiditySetting);
		ad.setCommand(command);
		
		this.lastKnownHumidifierCommand = command;
		this.latestHumidifierActuatorData = ad;
		
		sendActuatorCommandtoCda(ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, ad);
	}
	
	/**
	 * Clears the out-of-range timer.
	 */
	private void resetHumidityTimer()
	{
		this.latestHumiditySensorData = null;
		this.latestHumiditySensorTimeStamp = null;
	}
	
	/**
	 * Delivers an actuation command to the CDA. When the GDA is the CoAP
	 * server, the registered listener (the actuator resource) notifies
	 * observers. The same command is also published on MQTT when that
	 * client is enabled.
	 * 
	 * @param resource The CDA actuator-command resource.
	 * @param data The command to send.
	 */
	private void sendActuatorCommandtoCda(ResourceNameEnum resource, ActuatorData data)
	{
		if (data == null) {
			return;
		}
		
		if (this.actuatorDataListener != null) {
			this.actuatorDataListener.onActuatorDataUpdate(data);
		}
		
		if (this.enableMqttClient && this.mqttClient != null) {
			String jsonData = DataUtil.getInstance().actuatorDataToJson(data);
			
			if (this.mqttClient.publishMessage(resource, data.getLocationID(), jsonData, this.actuatorCommandQos)) {
				_Logger.info("Published ActuatorData command from GDA to CDA: " + data.getCommand());
			} else {
				_Logger.warning(
					"Failed to publish ActuatorData command from GDA to CDA: " + data.getCommand());
			}
		}
	}
	
	/**
	 * Parses the ISO-8601 timestamp on {@code data}. If that fails, uses
	 * the current time so the threshold window can still be measured.
	 * 
	 * @param data The reading whose timestamp is needed.
	 * @return The parsed time, or now.
	 */
	private OffsetDateTime getDateTimeFromData(BaseIotData data)
	{
		try {
			return OffsetDateTime.parse(data.getTimeStamp());
		} catch (Exception e) {
			_Logger.warning(
				"Failed to extract ISO 8601 timestamp from IoT data. Using local current time.");
			
			return OffsetDateTime.now();
		}
	}
	
	/**
	 * Sends a sensor reading to the cloud client when one is configured.
	 * 
	 * @param resource The resource the reading belongs to.
	 * @param data The reading.
	 * @return True when the cloud client accepted the publish.
	 */
	private boolean handleUpstreamTransmission(ResourceNameEnum resource, SensorData data)
	{
		_Logger.fine("Sending sensor data to cloud service: " + resource);
		
		if (this.cloudClient != null) {
			return this.cloudClient.sendEdgeDataToCloud(resource, data);
		}
		
		return false;
	}
	
	/**
	 * Sends a system-performance reading to the cloud client when one
	 * is configured. The connector splits it into CPU and memory points.
	 * 
	 * @param resource The resource the reading belongs to.
	 * @param data The reading.
	 * @return True when the cloud client accepted both publishes.
	 */
	private boolean handleUpstreamTransmission(ResourceNameEnum resource, SystemPerformanceData data)
	{
		_Logger.fine("Sending system performance data to cloud service: " + resource);
		
		if (this.cloudClient != null) {
			return this.cloudClient.sendEdgeDataToCloud(resource, data);
		}
		
		return false;
	}
	
}
