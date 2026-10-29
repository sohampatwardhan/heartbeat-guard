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

package programmingtheiot.gda.connection;

import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;

/**
 * This class is a wrapper around the Eclipse Paho MQTT client,
 * and provides a simple interface for connecting to an MQTT broker,
 * publishing messages, and subscribing to topics.
 * <p>
 * It also implements {@link MqttCallbackExtended}, so the Paho client
 * calls back into it when the connection completes or is lost, when a
 * message is delivered and when a message arrives. Only the synchronous
 * {@link MqttClient} is used for now.
 *
 */
public class MqttClientConnector implements IPubSubClient, MqttCallbackExtended
{
	// static

	private static final Logger _Logger =
		Logger.getLogger(MqttClientConnector.class.getName());

	// params

	private boolean useAsyncClient = false;

	private MqttClient           mqttClient = null;
	private MqttConnectOptions   connOpts = null;
	private MemoryPersistence    persistence = null;
	private IDataMessageListener dataMsgListener = null;

	private String  clientID = null;
	private String  brokerAddr = null;
	private String  host = ConfigConst.DEFAULT_HOST;
	private String  protocol = ConfigConst.DEFAULT_MQTT_PROTOCOL;
	private int     port = ConfigConst.DEFAULT_MQTT_PORT;
	private int     brokerKeepAlive = ConfigConst.DEFAULT_KEEP_ALIVE;


	// constructors

	/**
	 * Default. Reads the broker host, port and keep-alive from the
	 * Mqtt.GatewayService section of the config file, and sets up the
	 * client ID and connection options. It does not connect – see
	 * {@link #connectClient()}.
	 *
	 */
	public MqttClientConnector()
	{
		super();

		initClientParameters(ConfigConst.MQTT_GATEWAY_SERVICE);
	}


	// public methods

	/**
	 * Connects the MQTT client to the broker. The Paho client is created
	 * the first time this is called, with this class as its callback.
	 *
	 * @return true if the client connected; false if it was already
	 * connected or the connection failed.
	 * @see programmingtheiot.gda.connection.IPubSubClient#connectClient()
	 */
	@Override
	public boolean connectClient()
	{
		try {
			if (this.mqttClient == null) {
				this.mqttClient = new MqttClient(this.brokerAddr, this.clientID, this.persistence);
				this.mqttClient.setCallback(this);
			}

			if (! this.mqttClient.isConnected()) {
				_Logger.info("MQTT client connecting to broker: " + this.brokerAddr);
				this.mqttClient.connect(this.connOpts);
				return true;
			} else {
				_Logger.warning("MQTT client already connected to broker: " + this.brokerAddr);
			}
		} catch (MqttException e) {
			_Logger.log(Level.SEVERE, "Failed to connect MQTT client to broker: " + this.brokerAddr, e);
		}

		return false;
	}

	/**
	 * Disconnects the MQTT client from the broker.
	 *
	 * @return true if the client disconnected; false if it was not
	 * connected or the disconnect failed.
	 * @see programmingtheiot.gda.connection.IPubSubClient#disconnectClient()
	 */
	@Override
	public boolean disconnectClient()
	{
		try {
			if (this.mqttClient != null) {
				if (this.mqttClient.isConnected()) {
					_Logger.info("Disconnecting MQTT client from broker: " + this.brokerAddr);
					this.mqttClient.disconnect();
					return true;
				} else {
					_Logger.warning("MQTT client not connected to broker: " + this.brokerAddr);
				}
			}
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to disconnect MQTT client from broker: " + this.brokerAddr, e);
		}

		return false;
	}

	/**
	 * Checks if the MQTT client is currently connected to the broker.
	 * 
	 * @return true if the client is connected, false otherwise.
	 */
	public boolean isConnected()
	{
		// NOTE: only valid for the synchronous MqttClient
		return (this.mqttClient != null && this.mqttClient.isConnected());
	}

	/**
	 * Publishes a message to the specified topic, encoded as UTF-8. A null
	 * topic or a null or empty message is rejected, and a QoS outside 0 to 2
	 * falls back to ConfigConst.DEFAULT_QOS.
	 *
	 * @param topicName The resource whose name is the topic to publish to.
	 * @param msg The message to publish.
	 * @param qos The quality of service for the message.
	 * @return true if the publish call succeeded (at QoS 0 this does not
	 * guarantee delivery), false otherwise.
	 * @see programmingtheiot.gda.connection.IPubSubClient#publishMessage(programmingtheiot.common.ResourceNameEnum, java.lang.String, int)
	 */
	@Override
	public boolean publishMessage(ResourceNameEnum topicName, String msg, int qos)
	{
		if (topicName == null) {
			_Logger.warning("Resource is null. Unable to publish message: " + this.brokerAddr);
			return false;
		}

		if (msg == null || msg.length() == 0) {
			_Logger.warning("Message is null or empty. Unable to publish message: " + this.brokerAddr);
			return false;
		}

		if (qos < 0 || qos > 2) {
			qos = ConfigConst.DEFAULT_QOS;
		}

		try {
			// UTF-8 matches the CDA's decoding
			byte[] payload = msg.getBytes(StandardCharsets.UTF_8);
			MqttMessage mqttMsg = new MqttMessage(payload);
			mqttMsg.setQos(qos);

			this.mqttClient.publish(topicName.getResourceName(), mqttMsg);

			return true;
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to publish message to topic: " + topicName, e);
		}

		return false;
	}

	/**
	 * Subscribes to the specified topic.
	 * 
	 * @param topicName The resource whose name is the topic to subscribe to.
	 * @param qos The quality of service for the subscription.
	 * @return true if the subscription was successful, false otherwise.
	 * @see programmingtheiot.gda.connection.IPubSubClient#subscribeToTopic(programmingtheiot.common.ResourceNameEnum, int)
	 */
	@Override
	public boolean subscribeToTopic(ResourceNameEnum topicName, int qos)
	{
		if (topicName == null) {
			_Logger.warning("Resource is null. Unable to subscribe to topic: " + this.brokerAddr);
			return false;
		}

		if (qos < 0 || qos > 2) {
			qos = ConfigConst.DEFAULT_QOS;
		}

		try {
			this.mqttClient.subscribe(topicName.getResourceName(), qos);
			_Logger.info("Successfully subscribed to topic: " + topicName.getResourceName());

			return true;
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to subscribe to topic: " + topicName, e);
		}

		return false;
	}

	/**
	 * Unsubscribes from the specified topic.
	 * 
	 * @param topicName The resource whose name is the topic to unsubscribe from.
	 * @return true if the unsubscription was successful, false otherwise.
	 * @see programmingtheiot.gda.connection.IPubSubClient#unsubscribeFromTopic(programmingtheiot.common.ResourceNameEnum)
	 */
	@Override
	public boolean unsubscribeFromTopic(ResourceNameEnum topicName)
	{
		if (topicName == null) {
			_Logger.warning("Resource is null. Unable to unsubscribe from topic: " + this.brokerAddr);
			return false;
		}

		try {
			this.mqttClient.unsubscribe(topicName.getResourceName());
			_Logger.info("Successfully unsubscribed from topic: " + topicName.getResourceName());

			return true;
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to unsubscribe from topic: " + topicName, e);
		}

		return false;
	}

	/**
	 * Sets the connection listener for the MQTT client. Not implemented
	 * yet – the listener is ignored.
	 *
	 * @param listener The connection listener to set.
	 * @return Always false, since the listener is not stored yet.
	 * @see programmingtheiot.gda.connection.IPubSubClient#setConnectionListener(programmingtheiot.gda.connection.IConnectionListener)
	 */
	@Override
	public boolean setConnectionListener(IConnectionListener listener)
	{
		return false;
	}

	/**
	 * Sets the data message listener for the MQTT client. It is stored for
	 * Lab Module 10, when incoming messages are passed on to it.
	 *
	 * @param listener The data message listener to set.
	 * @return true if the listener was set, false if it was null.
	 * @see programmingtheiot.gda.connection.IPubSubClient#setDataMessageListener(programmingtheiot.common.IDataMessageListener)
	 */
	@Override
	public boolean setDataMessageListener(IDataMessageListener listener)
	{
		if (listener != null) {
			this.dataMsgListener = listener;
			return true;
		}

		return false;
	}

	/**
	 * Gets the client ID of the MQTT client.
	 * 
	 * @return The client ID.
	 */
	public String getClientID()
	{
		return this.clientID;
	}

	/**
	 * Sets the client ID of the MQTT client, e.g. so a test can run
	 * alongside the GDA without the broker disconnecting one of them. It
	 * must be called before {@link #connectClient()} creates the client.
	 *
	 * @param clientID The client ID to set.
	 * @return true if the client ID was set; false if it was null or blank,
	 * or the client already exists.
	 */
	public boolean setClientID(String clientID)
	{
		if (clientID == null || clientID.isBlank()) {
			_Logger.warning("Client ID is null or blank. Ignoring.");
			return false;
		}

		// the client ID is applied when connectClient() creates the MqttClient
		if (this.mqttClient != null) {
			_Logger.warning("MQTT client already created. Cannot change client ID to: " + clientID);
			return false;
		}

		this.clientID = clientID;

		return true;
	}

	// callbacks

	/**
	 * Called when the MQTT client is successfully connected to the broker.
	 * 
	 * @param reconnect True if the connection was a reconnection, false otherwise.
	 * @param serverURI The URI of the server to which the client is connected.
	 * @see org.eclipse.paho.client.mqttv3.MqttCallbackExtended#connectComplete(boolean, java.lang.String)
	 */
	@Override
	public void connectComplete(boolean reconnect, String serverURI)
	{
		_Logger.info("MQTT connection successful (is reconnect = " + reconnect + "). Broker: " + serverURI);
	}

	/**
	 * Called when the MQTT client loses connection to the broker.
	 * 
	 * @param t The exception that caused the connection loss.
	 * @see org.eclipse.paho.client.mqttv3.MqttCallback#connectionLost(java.lang.Throwable)
	 */
	@Override
	public void connectionLost(Throwable t)
	{
		_Logger.log(Level.WARNING, "Lost connection to MQTT broker: " + this.brokerAddr, t);
	}

	/**
	 * Called when a message has been delivered to the broker.
	 * 
	 * @param token The delivery token for the message.
	 * @see org.eclipse.paho.client.mqttv3.MqttCallback#deliveryComplete(org.eclipse.paho.client.mqttv3.IMqttDeliveryToken)
	 */
	@Override
	public void deliveryComplete(IMqttDeliveryToken token)
	{
		_Logger.info("Delivered MQTT message with ID: " + token.getMessageId());
	}

	/**
	 * Called when a message arrives on a subscribed topic. For now it only
	 * logs the topic; Lab Module 10 passes the message on to the listener.
	 *
	 * @param topic The topic on which the message was received.
	 * @param msg The message that was received.
	 * @throws Exception Declared by MqttCallback; not thrown for now.
	 * @see org.eclipse.paho.client.mqttv3.MqttCallback#messageArrived(java.lang.String, org.eclipse.paho.client.mqttv3.MqttMessage)
	 */
	@Override
	public void messageArrived(String topic, MqttMessage msg) throws Exception
	{
		// TODO: pass the message on to dataMsgListener in Lab Module 10
		_Logger.info("MQTT message arrived on topic: '" + topic + "'");
	}


	// private methods

	/**
	 * Called by the constructor to set the MQTT client parameters to be used for the connection.
	 *
	 * @param configSectionName The name of the configuration section to use for
	 * the MQTT client configuration parameters.
	 */
	private void initClientParameters(String configSectionName)
	{
		ConfigUtil configUtil = ConfigUtil.getInstance();

		this.host =
			configUtil.getProperty(
				configSectionName, ConfigConst.HOST_KEY, ConfigConst.DEFAULT_HOST);

		this.port =
			configUtil.getInteger(
				configSectionName, ConfigConst.PORT_KEY, ConfigConst.DEFAULT_MQTT_PORT);

		this.brokerKeepAlive =
			configUtil.getInteger(
				configSectionName, ConfigConst.KEEP_ALIVE_KEY, ConfigConst.DEFAULT_KEEP_ALIVE);

		// read now, but only the synchronous MqttClient is used until Lab Module 10
		this.useAsyncClient =
			configUtil.getBoolean(configSectionName, ConfigConst.USE_ASYNC_CLIENT_KEY);

		// a test client running alongside the GDA can override this with setClientID()
		this.clientID =
			configUtil.getProperty(ConfigConst.GATEWAY_DEVICE, ConfigConst.DEVICE_LOCATION_ID_KEY);

		// the Paho client requires a client ID
		if (this.clientID == null || this.clientID.isBlank()) {
			this.clientID = MqttClient.generateClientId();
		}

		this.persistence = new MemoryPersistence();
		this.connOpts = new MqttConnectOptions();

		this.connOpts.setKeepAliveInterval(this.brokerKeepAlive);

		// with a stable client ID, a persistent session lets the broker keep
		// this client's subscriptions across a reconnect
		this.connOpts.setCleanSession(false);
		this.connOpts.setAutomaticReconnect(true);

		// java.net.URL has no handler for "tcp", so build the address by hand
		this.brokerAddr = this.protocol + "://" + this.host + ":" + this.port;
	}

	/**
	 * Called by {@link #initClientParameters(String)} to load credentials.
	 *
	 * @param configSectionName The name of the configuration section to use for
	 * the MQTT client configuration parameters.
	 */
	private void initCredentialConnectionParameters(String configSectionName)
	{
		// TODO: implement this
	}

	/**
	 * Called by {@link #initClientParameters(String)} to enable encryption.
	 *
	 * @param configSectionName The name of the configuration section to use for
	 * the MQTT client configuration parameters.
	 */
	private void initSecureConnectionParameters(String configSectionName)
	{
		// TODO: implement this
	}
}
