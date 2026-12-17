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

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.net.ssl.SSLSocketFactory;

import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.IMqttMessageListener;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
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
import programmingtheiot.common.SimpleCertManagementUtil;
import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.DataUtil;
import programmingtheiot.data.SensorData;
import programmingtheiot.data.SystemPerformanceData;

/**
 * This class is a wrapper around the Eclipse Paho MQTT client,
 * and provides a simple interface for connecting to an MQTT broker,
 * publishing messages, and subscribing to topics.
 * <p>
 * It also implements {@link MqttCallbackExtended}, so the Paho client
 * calls back into it when the connection completes or is lost, when a
 * message is delivered and when a message arrives.
 * <p>
 * The constructor chooses the synchronous {@link MqttClient} or the
 * asynchronous {@link MqttAsyncClient}. Incoming CDA messages are handled
 * by a listener per topic. Those listeners hand the payload to a single
 * background thread before calling {@link IDataMessageListener}. The
 * synchronous client's {@code publish} waits until Paho's callback thread
 * records the delivery, so publishing from that thread deadlocks the
 * client. TLS is used when the configuration section sets
 * {@code enableCrypt}; the certificate file is loaded and is not stored
 * in this repository.
 *
 */
public class MqttClientConnector implements IPubSubClient, MqttCallbackExtended
{
	// static

	private static final Logger _Logger =
		Logger.getLogger(MqttClientConnector.class.getName());

	// params

	private boolean useAsyncClient = false;
	
	// used by Lab Module 11 to load the cloud section instead of the local broker
	private boolean useCloudGatewayConfig = false;
	
	private String  pemFileName = null;
	private boolean enableEncryption = false;
	
	// set when a cloud section asks for TLS and TLS can't be set up; the
	// client then refuses to connect rather than send credentials in the clear
	private boolean tlsSetupFailed = false;
	private boolean useCleanSession = false;
	private boolean enableAutoReconnect = true;

	private MqttAsyncClient      mqttAsyncClient = null;
	private MqttClient           mqttSyncClient = null;
	private IMqttActionListener  asyncActionListener = new AsyncActionListener();
	private MqttConnectOptions   connOpts = null;
	private MemoryPersistence    persistence = null;
	private IDataMessageListener dataMsgListener = null;
	private IConnectionListener  connListener = null;
	private boolean isCloudClientIDConfigured = false;
	
	// One thread, in order, so a listener can publish without blocking Paho.
	private final ExecutorService callbackExecutor =
		Executors.newSingleThreadExecutor(new ThreadFactory()
		{
			/**
			 * Creates the daemon thread that runs the MQTT callback tasks.
			 * 
			 * @param runnable The work for the thread.
			 * @return Thread The new daemon thread.
			 */
			@Override
			public Thread newThread(Runnable runnable)
			{
				Thread thread = new Thread(runnable, "MqttCallbackExecutor");
				thread.setDaemon(true);
				return thread;
			}
		});

	private String  clientID = null;
	private String  brokerAddr = null;
	private String  host = ConfigConst.DEFAULT_HOST;
	private String  protocol = ConfigConst.DEFAULT_MQTT_PROTOCOL;
	private int     port = ConfigConst.DEFAULT_MQTT_PORT;
	private int     brokerKeepAlive = ConfigConst.DEFAULT_KEEP_ALIVE;


	// constructors

	/**
	 * Default. Loads {@code [Mqtt.GatewayService]} and reads
	 * {@code useAsyncClient} from that section. It does not connect.
	 */
	public MqttClientConnector()
	{
		this((String) null);
	}
	
	/**
	 * As in the book: true loads {@code [Cloud.GatewayService]}, false the
	 * local broker section. {@code useAsyncClient} is read from that section.
	 * 
	 * @param useCloudGatewayConfig True to load the cloud section.
	 */
	public MqttClientConnector(boolean useCloudGatewayConfig)
	{
		this(useCloudGatewayConfig ? ConfigConst.CLOUD_GATEWAY_SERVICE : null);
	}
	
	/**
	 * Chooses the local broker section or {@code [Cloud.GatewayService]}.
	 * 
	 * @param useCloudGatewayConfig True to load the cloud section.
	 * @param useAsyncClient True to create an {@link MqttAsyncClient}.
	 */
	public MqttClientConnector(boolean useCloudGatewayConfig, boolean useAsyncClient)
	{
		this(useCloudGatewayConfig ? ConfigConst.CLOUD_GATEWAY_SERVICE : null, useAsyncClient);
	}
	
	/**
	 * Loads {@code configSectionName}, or the local broker section when
	 * the name is null or blank. {@code useAsyncClient} is read from that section.
	 * 
	 * @param cloudGatewayConfigSectionName The configuration section, or null
	 * for the local broker.
	 */
	public MqttClientConnector(String cloudGatewayConfigSectionName)
	{
		this(
			cloudGatewayConfigSectionName,
			ConfigUtil.getInstance().getBoolean(
				resolveConfigSectionName(cloudGatewayConfigSectionName),
				ConfigConst.USE_ASYNC_CLIENT_KEY));
	}
	
	/**
	 * Loads {@code configSectionName} and uses {@code useAsyncClient} as given.
	 * A cloud section never borrows the gateway's {@code deviceLocationID}
	 * as its client ID.
	 * 
	 * @param cloudGatewayConfigSectionName The configuration section, or null
	 * for the local broker.
	 * @param useAsyncClient True to create an {@link MqttAsyncClient}.
	 */
	public MqttClientConnector(String cloudGatewayConfigSectionName, boolean useAsyncClient)
	{
		super();
		
		String configSectionName = resolveConfigSectionName(cloudGatewayConfigSectionName);
		
		this.useAsyncClient = useAsyncClient;
		this.useCloudGatewayConfig = ! configSectionName.equals(ConfigConst.MQTT_GATEWAY_SERVICE);
		
		initClientParameters(configSectionName);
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
		if (this.tlsSetupFailed) {
			_Logger.severe(
				"TLS is required for this connection but could not be set up. Not connecting to: " +
				this.host);
			
			return false;
		}
		
		try {
			// created here, not in the constructor, so setClientID() still works
			if (this.mqttAsyncClient == null && this.mqttSyncClient == null) {
				if (this.useAsyncClient) {
					this.mqttAsyncClient = new MqttAsyncClient(this.brokerAddr, this.clientID, this.persistence);
					this.mqttAsyncClient.setCallback(this);
				} else {
					this.mqttSyncClient = new MqttClient(this.brokerAddr, this.clientID, this.persistence);
					this.mqttSyncClient.setCallback(this);
				}
			}

			if (this.useAsyncClient) {
				if (! this.mqttAsyncClient.isConnected()) {
					_Logger.info("MQTT async client connecting to broker: " + this.brokerAddr);
					
					IMqttToken token =
						this.mqttAsyncClient.connect(this.connOpts, null, this.asyncActionListener);
					
					// Wait (bounded) for CONNACK so the caller can subscribe or
					// publish straight away. Publishes stay asynchronous.
					// connectComplete() makes the edge subscriptions.
					token.waitForCompletion(getActionTimeoutMillis());
					
					return this.mqttAsyncClient.isConnected();
				} else {
					_Logger.warning("MQTT async client already connected to broker: " + this.brokerAddr);
				}
			} else {
				if (! this.mqttSyncClient.isConnected()) {
					_Logger.info("MQTT sync client connecting to broker: " + this.brokerAddr);
					
					this.mqttSyncClient.connect(this.connOpts);
					
					// connectComplete runs on Paho's callback thread. A blocking
					// subscribe there deadlocks the synchronous client, so the
					// first subscription is done here, after connect() returns.
					subscribeToEdgeTopics();
					
					return true;
				} else {
					_Logger.warning("MQTT sync client already connected to broker: " + this.brokerAddr);
				}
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
			if (this.useAsyncClient && this.mqttAsyncClient != null) {
				if (this.mqttAsyncClient.isConnected()) {
					_Logger.info("MQTT async client disconnecting from broker: " + this.brokerAddr);
					
					IMqttToken token = this.mqttAsyncClient.disconnect(null, this.asyncActionListener);
					
					token.waitForCompletion(getActionTimeoutMillis());
					
					return ! this.mqttAsyncClient.isConnected();
				} else {
					_Logger.warning("MQTT async client already disconnected from broker: " + this.brokerAddr);
				}
			} else if (! this.useAsyncClient && this.mqttSyncClient != null) {
				if (this.mqttSyncClient.isConnected()) {
					_Logger.info("MQTT sync client disconnecting from broker: " + this.brokerAddr);
					
					this.mqttSyncClient.disconnect();
					
					return true;
				} else {
					_Logger.warning("MQTT sync client already disconnected from broker: " + this.brokerAddr);
				}
			} else {
				_Logger.warning("MQTT client not yet initialized. Ignoring disconnect.");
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
		if (this.useAsyncClient) {
			return (this.mqttAsyncClient != null && this.mqttAsyncClient.isConnected());
		}
		
		return (this.mqttSyncClient != null && this.mqttSyncClient.isConnected());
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

		// UTF-8 matches the CDA's decoding
		return publishMessage(topicName.getResourceName(), msg.getBytes(StandardCharsets.UTF_8), qos);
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

		return subscribeToTopic(topicName.getResourceName(), qos, null);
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

		return unsubscribeFromTopic(this.useCloudGatewayConfig
			? topicName.getResourceName() : createTopicName(topicName, "+"));
	}

	/**
	 * Stores the listener notified from {@link #connectComplete} and
	 * {@link #connectionLost}. {@link CloudClientConnector} uses this
	 * to subscribe only after the cloud broker accepts the connection.
	 * A null listener is ignored.
	 *
	 * @param listener The connection listener to set.
	 * @return True when the listener was stored.
	 */
	@Override
	public boolean setConnectionListener(IConnectionListener listener)
	{
		if (listener != null) {
			_Logger.info("Setting connection listener.");
			this.connListener = listener;
			return true;
		}
		
		_Logger.warning("No connection listener specified. Ignoring.");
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

		if (this.isCloudClientIDConfigured) {
			_Logger.warning(
				"Client ID is set by the cloud configuration. Cannot change client ID to: " + clientID);
			return false;
		}
		
		// the client ID is applied when connectClient() creates the Paho client
		if (this.mqttAsyncClient != null || this.mqttSyncClient != null) {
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
		
		// The synchronous client's first connection subscribes in connectClient(),
		// after connect() returns. A reconnect, and every async connection, is
		// subscribed here. The async subscribe does not block. A sync reconnect
		// must leave this callback thread or the SUBACK can never be processed.
		if (this.useAsyncClient) {
			subscribeToEdgeTopics();
		} else if (reconnect) {
			Thread resubscribe = new Thread(this::subscribeToEdgeTopics, "mqtt-resubscribe");
			resubscribe.setDaemon(true);
			resubscribe.start();
		}
		
		if (this.connListener != null) {
			this.connListener.onConnect();
		}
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
		
		if (this.connListener != null) {
			this.connListener.onDisconnect();
		}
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
		_Logger.fine("Delivered MQTT message with ID: " + token.getMessageId());
	}

	/**
	 * Called when a message arrives and no per-topic listener claimed it.
	 * The CDA sensor, system performance, and actuator response topics are
	 * handled by their own listeners, registered in {@link #subscribeToEdgeTopics()}.
	 *
	 * @param topic The topic on which the message was received.
	 * @param msg The message that was received.
	 * @throws Exception Declared by MqttCallback; not thrown for now.
	 * @see org.eclipse.paho.client.mqttv3.MqttCallback#messageArrived(java.lang.String, org.eclipse.paho.client.mqttv3.MqttMessage)
	 */
	@Override
	public void messageArrived(String topic, MqttMessage msg) throws Exception
	{
		_Logger.info("MQTT message arrived on topic: '" + topic + "'");
	}


	// private methods

	/**
	 * How long connectClient() and disconnectClient() wait for the async
	 * client: Paho's connection timeout, in milliseconds.
	 * 
	 * @return The wait in milliseconds.
	 */
	private long getActionTimeoutMillis()
	{
		return this.connOpts.getConnectionTimeout() * 1000L;
	}

	/**
	 * Uses the local broker section when {@code configSectionName} is null or blank.
	 */
	private static String resolveConfigSectionName(String configSectionName)
	{
		if (configSectionName == null || configSectionName.isBlank()) {
			return ConfigConst.MQTT_GATEWAY_SERVICE;
		}
		
		return configSectionName.trim();
	}
	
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
		
		this.enableEncryption =
			configUtil.getBoolean(configSectionName, ConfigConst.ENABLE_CRYPT_KEY);
		this.pemFileName =
			configUtil.getProperty(configSectionName, ConfigConst.CERT_FILE_KEY);

		if (this.useCloudGatewayConfig) {
			// a cloud service may require its own client ID, such as an AWS IoT thing name
			this.clientID = configUtil.getProperty(configSectionName, ConfigConst.CLIENT_ID_KEY);
			this.isCloudClientIDConfigured =
				(this.clientID != null && ! this.clientID.isBlank());
		} else {
			// a test client running alongside the GDA can override this with setClientID()
			this.clientID =
				configUtil.getProperty(ConfigConst.GATEWAY_DEVICE, ConfigConst.DEVICE_LOCATION_ID_KEY);
		}

		// the Paho client requires a client ID
		if (this.clientID == null || this.clientID.isBlank()) {
			this.clientID = MqttClient.generateClientId();
		}

		this.persistence = new MemoryPersistence();
		this.connOpts = new MqttConnectOptions();

		this.connOpts.setKeepAliveInterval(this.brokerKeepAlive);
		
		// a persistent session lets the broker keep this client's subscriptions
		this.connOpts.setCleanSession(this.useCleanSession);
		this.connOpts.setAutomaticReconnect(this.enableAutoReconnect);
		
		if (this.enableEncryption) {
			initSecureConnectionParameters(configSectionName);
		}
		
		// enableAuth decides whether the credentials file is used at all
		if (configUtil.getBoolean(configSectionName, ConfigConst.ENABLE_AUTH_KEY)) {
			if (configUtil.hasProperty(configSectionName, ConfigConst.CRED_FILE_KEY)) {
				initCredentialConnectionParameters(configSectionName);
			} else {
				_Logger.warning("enableAuth is set but no credFile is configured: " + configSectionName);
			}
		}

		// java.net.URL has no handler for "tcp" or "ssl", so build the address by hand
		this.brokerAddr = this.protocol + "://" + this.host + ":" + this.port;
		
		_Logger.info("Using URL for broker conn: " + this.brokerAddr);
	}

	/**
	 * Called by {@link #initClientParameters(String)} to load credentials.
	 *
	 * @param configSectionName The name of the configuration section to use for
	 * the MQTT client configuration parameters.
	 */
	private void initCredentialConnectionParameters(String configSectionName)
	{
		ConfigUtil configUtil = ConfigUtil.getInstance();
		
		try {
			_Logger.info("Checking if credentials file exists and is loadable...");
			
			Properties props = configUtil.getCredentials(configSectionName);
			
			if (props != null) {
				this.connOpts.setUserName(props.getProperty(ConfigConst.USER_NAME_TOKEN_KEY, ""));
				this.connOpts.setPassword(
					props.getProperty(ConfigConst.USER_AUTH_TOKEN_KEY, "").toCharArray());
				
				_Logger.info("Credentials now set.");
			} else {
				_Logger.warning("No credentials are set.");
			}
		} catch (Exception e) {
			_Logger.log(Level.WARNING, "Credential file non-existent. Disabling auth requirement.", e);
		}
	}

	/**
	 * Called by {@link #initClientParameters(String)} to enable encryption.
	 *
	 * @param configSectionName The name of the configuration section to use for
	 * the MQTT client configuration parameters.
	 */
	private void initSecureConnectionParameters(String configSectionName)
	{
		ConfigUtil configUtil = ConfigUtil.getInstance();
		
		try {
			_Logger.info("Configuring TLS...");
			
			if (this.pemFileName == null || this.pemFileName.isBlank()
				|| ! new File(this.pemFileName).exists()) {
				handleTlsSetupFailure("PEM file invalid: " + this.pemFileName, null);
				
				return;
			}
			
			_Logger.info("PEM file valid. Using secure connection: " + this.pemFileName);
			
			// loadCertificate() returns null instead of throwing when the PEM can't be read
			SSLSocketFactory sslFactory =
				SimpleCertManagementUtil.getInstance().loadCertificate(this.pemFileName);
			
			if (sslFactory == null) {
				throw new IllegalStateException("Could not load certificate: " + this.pemFileName);
			}
			
			this.connOpts.setSocketFactory(sslFactory);
			
			this.port =
				configUtil.getInteger(
					configSectionName, ConfigConst.SECURE_PORT_KEY, ConfigConst.DEFAULT_MQTT_SECURE_PORT);
			
			this.protocol = ConfigConst.DEFAULT_MQTT_SECURE_PROTOCOL;
			
			_Logger.info("TLS enabled.");
		} catch (Exception e) {
			handleTlsSetupFailure("Failed to initialize secure MQTT connection.", e);
		}
	}
	
	/**
	 * A local broker falls back to plaintext, as in the book. A cloud
	 * section never does: its credentials would go out unencrypted, so
	 * connectClient() refuses to connect instead.
	 * 
	 * @param reason What went wrong.
	 * @param e The cause, or null.
	 */
	private void handleTlsSetupFailure(String reason, Exception e)
	{
		this.enableEncryption = false;
		
		if (this.useCloudGatewayConfig) {
			this.tlsSetupFailed = true;
			
			_Logger.log(Level.SEVERE, reason + " TLS is required for the cloud. Connection disabled.", e);
		} else {
			_Logger.log(Level.WARNING, reason + " Using insecure connection.", e);
		}
	}
	
	/**
	 * Subscribes to the three CDA topics the GDA acts on. Skipped for a
	 * client that was built for the cloud section: that client must not
	 * subscribe to local CDA topics on the cloud broker.
	 */
	private void subscribeToEdgeTopics()
	{
		if (this.useCloudGatewayConfig) {
			return;
		}
		
		int qos =
			ConfigUtil.getInstance().getInteger(
				ConfigConst.MQTT_GATEWAY_SERVICE, ConfigConst.DEFAULT_QOS_KEY, ConfigConst.DEFAULT_QOS);
		
		this.subscribeToTopic(
			createTopicName(ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE, "+"),
			qos,
			new ActuatorResponseMessageListener(
				ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE, this.dataMsgListener));
		
		this.subscribeToTopic(
			createTopicName(ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, "+"),
			qos,
			new SensorDataMessageListener(
				ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, this.dataMsgListener));
		
		this.subscribeToTopic(
			createTopicName(ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, "+"),
			qos,
			new SystemPerformanceDataMessageListener(
				ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, this.dataMsgListener));
	}
	
	/**
	 * Builds a topic for one device or an explicit subscription filter.
	 * @param resource The message resource.
	 * @param deviceID The device ID or single-level subscription wildcard.
	 * @return The MQTT topic or filter.
	 */
	protected String createTopicName(ResourceNameEnum resource, String deviceID)
	{
		return resource.getProductName() + "/" + deviceID + "/" + resource.getResourceType();
	}

	/**
	 * Publishes only to a literal device topic, never to a wildcard.
	 * @param resource The message resource.
	 * @param deviceID The configured destination.
	 * @param msg The message payload.
	 * @param qos The requested quality of service.
	 * @return Whether the publish was accepted for delivery.
	 */
	@Override
	public boolean publishMessage(ResourceNameEnum resource, String deviceID, String msg, int qos)
	{
		if (resource == null || msg == null || msg.isBlank() || deviceID == null
			|| deviceID.isBlank() || !deviceID.equals(deviceID.trim())
			|| deviceID.contains("/") || deviceID.contains("+") || deviceID.contains("#")
			|| deviceID.indexOf(0) >= 0) {
			return false;
		}
		return publishMessage(createTopicName(resource, deviceID), msg.getBytes(StandardCharsets.UTF_8), qos);
	}

	/**
	 * Publishes raw bytes. {@link CloudClientConnector} calls this so it
	 * can use a cloud-specific topic name.
	 * 
	 * @param topicName The topic.
	 * @param payload The bytes to publish.
	 * @param qos The quality of service, 0 to 2.
	 * @return True when the publish call was accepted.
	 */
	protected boolean publishMessage(String topicName, byte[] payload, int qos)
	{
		if (topicName == null || topicName.length() == 0) {
			_Logger.warning("Resource is null or empty. Unable to publish message: " + this.brokerAddr);
			return false;
		}
		
		if (payload == null || payload.length == 0) {
			_Logger.warning("Message is null or empty. Unable to publish message: " + this.brokerAddr);
			return false;
		}
		
		if (qos < 0 || qos > 2) {
			_Logger.warning("Invalid QoS. Using default. QoS requested: " + qos);
			qos = ConfigConst.DEFAULT_QOS;
		}
		
		try {
			MqttMessage mqttMsg = new MqttMessage();
			mqttMsg.setQos(qos);
			mqttMsg.setPayload(payload);
			
			if (this.useAsyncClient) {
				this.mqttAsyncClient.publish(topicName, mqttMsg, null, this.asyncActionListener);
			} else {
				this.mqttSyncClient.publish(topicName, mqttMsg);
			}
			
			return true;
		} catch (MqttException e) {
			if (e.getReasonCode() == MqttException.REASON_CODE_MAX_INFLIGHT
				|| e.getReasonCode() == MqttException.REASON_CODE_CLIENT_NOT_CONNECTED) {
				// expected back-pressure while the broker is slow or the link
				// is down; the caller decides whether to retry
				_Logger.fine("Publish not accepted (" + e.getMessage() + "): " + topicName);
			} else {
				_Logger.log(Level.SEVERE, "Failed to publish message to topic: " + topicName, e);
			}
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to publish message to topic: " + topicName, e);
		}
		
		return false;
	}
	
	/**
	 * Subscribes to a raw topic name without a per-topic listener.
	 * 
	 * @param topicName The topic.
	 * @param qos The quality of service, 0 to 2.
	 * @return True when the subscribe call was accepted.
	 */
	protected boolean subscribeToTopic(String topicName, int qos)
	{
		return subscribeToTopic(topicName, qos, null);
	}
	
	/**
	 * Subscribes to a raw topic name. {@code listener} may be null, in
	 * which case {@link #messageArrived(String, MqttMessage)} is the callback.
	 * 
	 * @param topicName The topic.
	 * @param qos The quality of service, 0 to 2.
	 * @param listener Optional per-topic callback.
	 * @return True when the subscribe call was accepted.
	 */
	protected boolean subscribeToTopic(String topicName, int qos, IMqttMessageListener listener)
	{
		if (topicName == null) {
			_Logger.warning("Resource is null. Unable to subscribe to topic: " + this.brokerAddr);
			return false;
		}
		
		if (qos < 0 || qos > 2) {
			_Logger.warning("Invalid QoS. Using default. QoS requested: " + qos);
			qos = ConfigConst.DEFAULT_QOS;
		}
		
		try {
			if (listener != null) {
				if (this.useAsyncClient) {
					this.mqttAsyncClient.subscribe(topicName, qos, null, this.asyncActionListener, listener);
				} else {
					this.mqttSyncClient.subscribe(topicName, qos, listener);
				}
				
				_Logger.info("Successfully subscribed to topic with listener: " + topicName);
			} else {
				if (this.useAsyncClient) {
					this.mqttAsyncClient.subscribe(topicName, qos, null, this.asyncActionListener);
				} else {
					this.mqttSyncClient.subscribe(topicName, qos);
				}
				
				_Logger.info("Successfully subscribed to topic: " + topicName);
			}
			
			return true;
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to subscribe to topic: " + topicName, e);
		}
		
		return false;
	}
	
	/**
	 * Unsubscribes from a raw topic name.
	 * 
	 * @param topicName The topic.
	 * @return True when the unsubscribe call was accepted.
	 */
	protected boolean unsubscribeFromTopic(String topicName)
	{
		if (topicName == null) {
			_Logger.warning("Resource is null. Unable to unsubscribe from topic: " + this.brokerAddr);
			return false;
		}
		
		try {
			if (this.useAsyncClient) {
				this.mqttAsyncClient.unsubscribe(topicName, null, this.asyncActionListener);
			} else {
				this.mqttSyncClient.unsubscribe(topicName);
			}
			
			_Logger.info("Successfully unsubscribed from topic: " + topicName);
			
			return true;
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to unsubscribe from topic: " + topicName, e);
		}
		
		return false;
	}
	
	private String getMqttTokenAsString(IMqttToken token)
	{
		if (token == null) {
			return "null token";
		}
		
		String[] topics = token.getTopics();
		
		return "msgId=" + token.getMessageId() +
			", topics=" + (topics == null ? "none" : String.join(",", topics));
	}
	
	/**
	 * Logs the result of an asynchronous connect, publish, subscribe,
	 * unsubscribe, or disconnect. The async calls return before the broker
	 * answers, so this is where a failure shows up.
	 */
	private class AsyncActionListener implements IMqttActionListener
	{
		/**
		 * Logs a successful async action.
		 * 
		 * @param asyncActionToken The token for the completed action.
		 */
		@Override
		public void onSuccess(IMqttToken asyncActionToken)
		{
			_Logger.fine("MQTT async action succeeded: " + getMqttTokenAsString(asyncActionToken));
		}
		
		/**
		 * Logs a failed async action.
		 * 
		 * @param asyncActionToken The token for the failed action.
		 * @param t The cause.
		 */
		@Override
		public void onFailure(IMqttToken asyncActionToken, Throwable t)
		{
			_Logger.log(
				Level.SEVERE,
				"MQTT async action failed: " + getMqttTokenAsString(asyncActionToken),
				t);
		}
	}
	
	/**
	 * Converts an actuator-response payload and passes it to the listener.
	 */
	private class ActuatorResponseMessageListener implements IMqttMessageListener
	{
		private ResourceNameEnum resource = null;
		private IDataMessageListener dataMsgListener = null;
		
		/**
		 * @param resource The topic this listener is registered on.
		 * @param dataMsgListener The listener that receives the converted data.
		 */
		ActuatorResponseMessageListener(ResourceNameEnum resource, IDataMessageListener dataMsgListener)
		{
			this.resource = resource;
			this.dataMsgListener = dataMsgListener;
		}
		
		/**
		 * Converts the payload to {@link ActuatorData} and forwards it.
		 * 
		 * @param topic The topic the message arrived on.
		 * @param message The MQTT message.
		 */
		@Override
		public void messageArrived(String topic, MqttMessage message) throws Exception
		{
			final byte[] payload = copyPayload(message);
			
			// Leave Paho's callback thread before any listener work. That work
			// may publish, and a synchronous publish waits on this same thread.
			dispatchFromCallback(new Runnable()
			{
				/**
				 * Converts the payload and passes it to the data message listener.
				 */
				@Override
				public void run()
				{
					try {
						ActuatorData actuatorData =
							DataUtil.getInstance().jsonToActuatorData(
								new String(payload, StandardCharsets.UTF_8));
						
						if (actuatorData == null || !matchesEdgeDevice(topic, resource, actuatorData.getLocationID())) {
							_Logger.warning("Ignoring edge payload whose device ID does not match the MQTT topic.");
							return;
						}

						_Logger.info("Received ActuatorData response: " + actuatorData.getValue());
						
						if (dataMsgListener != null) {
							dataMsgListener.handleActuatorCommandResponse(resource, actuatorData);
						}
					} catch (Exception e) {
						_Logger.warning("Failed to convert message payload to ActuatorData.");
					}
				}
			});
		}
	}
	
	/**
	 * Converts a sensor payload and passes it to the listener.
	 */
	private class SensorDataMessageListener implements IMqttMessageListener
	{
		private ResourceNameEnum resource = null;
		private IDataMessageListener dataMsgListener = null;
		
		/**
		 * @param resource The topic this listener is registered on.
		 * @param dataMsgListener The listener that receives the converted data.
		 */
		SensorDataMessageListener(ResourceNameEnum resource, IDataMessageListener dataMsgListener)
		{
			this.resource = resource;
			this.dataMsgListener = dataMsgListener;
		}
		
		/**
		 * Converts the payload to {@link SensorData} and forwards it.
		 * 
		 * @param topic The topic the message arrived on.
		 * @param message The MQTT message.
		 */
		@Override
		public void messageArrived(String topic, MqttMessage message) throws Exception
		{
			final byte[] payload = copyPayload(message);
			
			dispatchFromCallback(new Runnable()
			{
				/**
				 * Converts the payload and passes it to the data message listener.
				 */
				@Override
				public void run()
				{
					try {
						SensorData sensorData =
							DataUtil.getInstance().jsonToSensorData(
								new String(payload, StandardCharsets.UTF_8));
						
						if (sensorData == null || !matchesEdgeDevice(topic, resource, sensorData.getLocationID())) {
							_Logger.warning("Ignoring edge payload whose device ID does not match the MQTT topic.");
							return;
						}

						_Logger.info("Received SensorData: " + sensorData.getName() + " = " + sensorData.getValue());
						
						if (dataMsgListener != null) {
							dataMsgListener.handleSensorMessage(resource, sensorData);
						}
					} catch (Exception e) {
						_Logger.warning("Failed to convert message payload to SensorData.");
					}
				}
			});
		}
	}
	
	/**
	 * Converts a system-performance payload and passes it to the listener.
	 */
	private class SystemPerformanceDataMessageListener implements IMqttMessageListener
	{
		private ResourceNameEnum resource = null;
		private IDataMessageListener dataMsgListener = null;
		
		/**
		 * @param resource The topic this listener is registered on.
		 * @param dataMsgListener The listener that receives the converted data.
		 */
		SystemPerformanceDataMessageListener(ResourceNameEnum resource, IDataMessageListener dataMsgListener)
		{
			this.resource = resource;
			this.dataMsgListener = dataMsgListener;
		}
		
		/**
		 * Converts the payload to {@link SystemPerformanceData} and forwards it.
		 * 
		 * @param topic The topic the message arrived on.
		 * @param message The MQTT message.
		 */
		@Override
		public void messageArrived(String topic, MqttMessage message) throws Exception
		{
			final byte[] payload = copyPayload(message);
			
			dispatchFromCallback(new Runnable()
			{
				/**
				 * Converts the payload and passes it to the data message listener.
				 */
				@Override
				public void run()
				{
					try {
						SystemPerformanceData data =
							DataUtil.getInstance().jsonToSystemPerformanceData(
								new String(payload, StandardCharsets.UTF_8));
						
						if (data == null || !matchesEdgeDevice(topic, resource, data.getLocationID())) {
							_Logger.warning("Ignoring edge payload whose device ID does not match the MQTT topic.");
							return;
						}

						_Logger.info(
							"Received SystemPerformanceData: cpu=" + data.getCpuUtilization() +
							", mem=" + data.getMemoryUtilization());
						
						if (dataMsgListener != null) {
							dataMsgListener.handleSystemPerformanceMessage(resource, data);
						}
					} catch (Exception e) {
						_Logger.warning("Failed to convert message payload to SystemPerformanceData.");
					}
				}
			});
		}
	}
	
	/** Checks that an edge payload is received on the topic named by its device ID. */
	private boolean matchesEdgeDevice(String topic, ResourceNameEnum resource, String deviceID)
	{
		return deviceID != null && !deviceID.isBlank() && !deviceID.contains("/")
			&& !deviceID.contains("+") && !deviceID.contains("#")
			&& createTopicName(resource, deviceID).equals(topic);
	}

	/**
	 * Copies the payload before returning from Paho's callback. The library
	 * may reuse the array after {@code messageArrived} returns.
	 * 
	 * @param message The message Paho just delivered.
	 * @return A private copy of the payload, or an empty array.
	 */
	private static byte[] copyPayload(MqttMessage message)
	{
		if (message == null || message.getPayload() == null) {
			return new byte[0];
		}
		
		return message.getPayload().clone();
	}
	
	/**
	 * Runs {@code task} on {@link #callbackExecutor}, not on Paho's callback
	 * thread. Used for every per-topic listener, including the async client,
	 * so a listener that publishes cannot stall delivery of the PUBACK.
	 * 
	 * @param task The parse-and-forward work for one incoming message.
	 */
	private void dispatchFromCallback(Runnable task)
	{
		this.callbackExecutor.execute(new Runnable()
		{
			/**
			 * Runs the task and logs any exception, so one failed message
			 * doesn't stop the executor.
			 */
			@Override
			public void run()
			{
				try {
					task.run();
				} catch (Exception e) {
					_Logger.log(Level.WARNING, "MQTT callback task failed.", e);
				}
			}
		});
	}
	
}
