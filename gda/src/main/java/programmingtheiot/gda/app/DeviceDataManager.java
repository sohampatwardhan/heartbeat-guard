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
import java.util.logging.Level;
import java.util.logging.Logger;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IActuatorDataListener;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;

import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SensorData;
import programmingtheiot.data.SystemPerformanceData;
import programmingtheiot.data.SystemStateData;

import programmingtheiot.gda.connection.CloudClientConnector;
import programmingtheiot.gda.connection.CoapClientConnector;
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
 * MQTT client (MqttClientConnector), the CoAP server
 * (CoapServerGateway), and the CoAP client (CoapClientConnector).
 * Later labs add the cloud and persistence connections.
 * <p>
 * Implements IDataMessageListener – each manager and connection sends its
 * data here, and this class decides what to do with it. For now each
 * message is logged and (for sensor and system performance data)
 * converted to JSON for the future upstream transmission.
 */
public class DeviceDataManager implements IDataMessageListener
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(DeviceDataManager.class.getName());
	
	// private var's
	
	private boolean enableMqttClient = true;
	private boolean enableCoapServer = false;
	private boolean enableCoapClient = false;
	private boolean enableCloudClient = false;
	private boolean enableSmtpClient = false;
	private boolean enablePersistenceClient = false;
	private boolean enableSystemPerf = false;
	
	private IActuatorDataListener actuatorDataListener = null;
	private IPubSubClient mqttClient = null;
	private IPubSubClient cloudClient = null;
	private IPersistenceClient persistenceClient = null;
	private IRequestResponseClient smtpClient = null;
	private CoapServerGateway coapServer = null;
	private CoapClientConnector coapClient = null;
	private SystemPerformanceManager sysPerfMgr = null;
	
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
		
		this.enableCoapClient =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_COAP_CLIENT_KEY);
		
		this.enableCloudClient =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_CLOUD_CLIENT_KEY);
		
		this.enableSmtpClient =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_SMTP_CLIENT_KEY);
		
		this.enablePersistenceClient =
			configUtil.getBoolean(
				ConfigConst.GATEWAY_DEVICE, ConfigConst.ENABLE_PERSISTENCE_CLIENT_KEY);
		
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
		if (msg != null && ! msg.trim().isEmpty()) {
			_Logger.info("Handling incoming generic message: " + msg);
			
			return true;
		} else {
			return false;
		}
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
			
			String jsonData = DataUtil.getInstance().sensorDataToJson(data);
			
			_Logger.fine("SensorData JSON: " + jsonData);
			
			handleUpstreamTransmission(resourceName, jsonData, 0);
			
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
			
			_Logger.fine("SystemPerformanceData JSON: " + jsonData);
			
			handleUpstreamTransmission(resourceName, jsonData, 0);
			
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
	 * MQTT client connects to the broker and subscribes to the GDA management
	 * status topic and the CDA's actuator response, sensor and system
	 * performance topics, then the SystemPerformanceManager starts. When
	 * the CoAP server is enabled it is started as well.
	 *
	 */
	public void startManager()
	{
		_Logger.info("Starting DeviceDataManager...");

		if (this.mqttClient != null) {
			if (this.mqttClient.connectClient()) {
				_Logger.info("Successfully connected MQTT client to broker.");

				int qos = ConfigConst.DEFAULT_QOS;

				// these move to MqttClientConnector.connectComplete() in Lab Module 10
				this.mqttClient.subscribeToTopic(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE, qos);
				this.mqttClient.subscribeToTopic(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE, qos);
				this.mqttClient.subscribeToTopic(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, qos);
				this.mqttClient.subscribeToTopic(ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, qos);
			} else {
				_Logger.severe("Failed to connect MQTT client to broker.");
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

		// TODO: connect the cloud client (Lab Module 11)
	}
	
	/**
	 * Stops the manager and everything it owns (each only if enabled). The
	 * SystemPerformanceManager stops first, then the MQTT client unsubscribes
	 * from the topics subscribed to in {@link #startManager()} and disconnects.
	 * When the CoAP server is enabled it is stopped as well.
	 *
	 */
	public void stopManager()
	{
		_Logger.info("Stopping DeviceDataManager...");
		
		if (this.sysPerfMgr != null) {
			this.sysPerfMgr.stopManager();
		}

		if (this.mqttClient != null) {
			// these match the subscriptions in startManager()
			this.mqttClient.unsubscribeFromTopic(ResourceNameEnum.GDA_MGMT_STATUS_MSG_RESOURCE);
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

		// TODO: disconnect the cloud client (Lab Module 11)
	}

	
	// private methods
	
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

			// not used until Lab Module 10, when incoming messages are passed on
			this.mqttClient.setDataMessageListener(this);
		}
		
		if (this.enableCoapServer) {
			this.coapServer = new CoapServerGateway(this);
		}
		
		if (this.enableCoapClient) {
			this.coapClient = new CoapClientConnector();
			this.coapClient.setDataMessageListener(this);
		}
		
		if (this.enableCloudClient) {
			// TODO: implement this in Lab Module 10
		}
		
		if (this.enablePersistenceClient) {
			// TODO: implement this as an optional exercise in Lab Module 5
		}
	}
	
	/**
	 * Passes an actuation command to the registered
	 * {@link IActuatorDataListener}, which is the CoAP resource the CDA
	 * observes. A response (the CDA reporting the result) is not pushed
	 * back out. Lab Module 10 adds the analysis that decides when to call
	 * this.
	 * 
	 * @param resourceName The resource the data came from.
	 * @param data The ActuatorData. A command has the response flag clear.
	 */
	private void handleIncomingDataAnalysis(ResourceNameEnum resourceName, ActuatorData data)
	{
		if (data == null) {
			return;
		}
		
		_Logger.info("Analyzing incoming actuator data: " + data.getName());
		
		if (data.isResponseFlagEnabled()) {
			// the CDA is reporting a result; nothing to push back out
		} else {
			if (this.actuatorDataListener != null) {
				this.actuatorDataListener.onActuatorDataUpdate(data);
			}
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
	 * Sends JSON to the cloud service. Empty for now – added in Part 03.
	 * 
	 * @param resourceName The resource the data is for.
	 * @param jsonData The JSON to send.
	 * @param qos The MQTT QoS level (not used yet).
	 * @return boolean False until the cloud connection is implemented.
	 */
	private boolean handleUpstreamTransmission(ResourceNameEnum resourceName, String jsonData, int qos)
	{
		_Logger.fine("Upstream transmission not implemented yet: " + resourceName);
		
		return false;
	}
	
}
