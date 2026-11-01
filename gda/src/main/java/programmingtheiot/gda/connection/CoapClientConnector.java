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

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.eclipse.californium.core.CoapClient;
import org.eclipse.californium.core.CoapHandler;
import org.eclipse.californium.core.CoapObserveRelation;
import org.eclipse.californium.core.CoapResponse;
import org.eclipse.californium.core.WebLink;
import org.eclipse.californium.core.coap.MediaTypeRegistry;
import org.eclipse.californium.core.config.CoapConfig;
import org.eclipse.californium.elements.config.Configuration;
import org.eclipse.californium.elements.config.UdpConfig;
import org.eclipse.californium.elements.exception.ConnectorException;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.DataUtil;
import programmingtheiot.gda.connection.handlers.CoapClientObserverHandler;
import programmingtheiot.gda.connection.handlers.SystemPerformanceObserverHandler;
import programmingtheiot.gda.connection.handlers.TelemetryObserverHandler;

/**
 * CoAP client for the GDA. It implements {@link IRequestResponseClient}
 * on top of Californium's {@link CoapClient}.
 * <p>
 * Requests are synchronous: the method waits for the response (or the
 * timeout) and returns whether the response code was a success. A GET
 * that carries a known data type is converted and passed to the
 * {@link IDataMessageListener}. PUT, POST, and DELETE responses are
 * acknowledgements, not new sensor readings, so they are only logged.
 * <p>
 * The no-argument constructor reads {@code [Coap.GatewayService]}. The
 * three-argument constructor is for a test that talks to a server on
 * another host, such as the CDA.
 */
public class CoapClientConnector implements IRequestResponseClient
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(CoapClientConnector.class.getName());
	
	// params
	
	private String  protocol;
	private String  host;
	private int     port;
	private String  serverAddr;
	private boolean enableConfirmedMsgs = true;
	
	private CoapClient clientConn;
	private IDataMessageListener dataMsgListener;
	
	private Map<String, CoapObserveRelation> observeRelations = new HashMap<>();
	
	
	// constructors
	
	/**
	 * Builds the client from {@code [Coap.GatewayService]}. Encryption
	 * stays off unless {@code enableCrypt} is set; DTLS is not configured
	 * for this client, so a {@code coaps} address will not connect.
	 */
	public CoapClientConnector()
	{
		ConfigUtil config = ConfigUtil.getInstance();
		
		this.host =
			config.getProperty(
				ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.HOST_KEY, ConfigConst.DEFAULT_HOST);
		this.enableConfirmedMsgs =
			config.getBoolean(ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.ENABLE_CON_MSGS_KEY);
		
		if (config.getBoolean(ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.ENABLE_CRYPT_KEY)) {
			this.protocol = ConfigConst.DEFAULT_COAP_SECURE_PROTOCOL;
			this.port =
				config.getInteger(
					ConfigConst.COAP_GATEWAY_SERVICE,
					ConfigConst.SECURE_PORT_KEY,
					ConfigConst.DEFAULT_COAP_SECURE_PORT);
		} else {
			this.protocol = ConfigConst.DEFAULT_COAP_PROTOCOL;
			this.port =
				config.getInteger(
					ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.PORT_KEY, ConfigConst.DEFAULT_COAP_PORT);
		}
		
		initServerAddress();
	}
	
	/**
	 * Builds a client for a specific server. Used when the peer is not
	 * the host in {@code [Coap.GatewayService]}, for example the CDA.
	 * 
	 * @param host The server host.
	 * @param isSecure True to use {@code coaps} and the secure port.
	 * @param enableConfirmedMsgs True to send CON requests by default.
	 */
	public CoapClientConnector(String host, boolean isSecure, boolean enableConfirmedMsgs)
	{
		ConfigUtil config = ConfigUtil.getInstance();
		
		this.host = (host != null && ! host.isBlank()) ? host : ConfigConst.DEFAULT_HOST;
		this.enableConfirmedMsgs = enableConfirmedMsgs;
		
		if (isSecure) {
			this.protocol = ConfigConst.DEFAULT_COAP_SECURE_PROTOCOL;
			this.port =
				config.getInteger(
					ConfigConst.COAP_GATEWAY_SERVICE,
					ConfigConst.SECURE_PORT_KEY,
					ConfigConst.DEFAULT_COAP_SECURE_PORT);
		} else {
			this.protocol = ConfigConst.DEFAULT_COAP_PROTOCOL;
			this.port =
				config.getInteger(
					ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.PORT_KEY, ConfigConst.DEFAULT_COAP_PORT);
		}
		
		initServerAddress();
	}
	
	
	// public methods
	
	/**
	 * Points the client back at the server root, with no resource path.
	 */
	@Override
	public void clearEndpointPath()
	{
		if (this.clientConn != null) {
			this.clientConn.setURI(this.serverAddr);
		}
	}
	
	/**
	 * Issues a discovery request ({@code /.well-known/core}) and logs
	 * each returned link.
	 * 
	 * @param timeout Seconds to wait. Zero or less leaves the client default.
	 * @return True when the server returns a link set, including an empty one.
	 */
	@Override
	public boolean sendDiscoveryRequest(int timeout)
	{
		if (this.clientConn == null) {
			_Logger.warning("CoAP client is not initialized. Cannot discover.");
			return false;
		}
		
		_Logger.info("Issuing discover...");
		applyTimeout(timeout);
		
		try {
			Set<WebLink> wlSet = this.clientConn.discover();
			
			if (wlSet != null) {
				for (WebLink wl : wlSet) {
					_Logger.info(" --> URI: " + wl.getURI() + ". Attributes: " + wl.getAttributes());
				}
				
				return true;
			}
		} catch (ConnectorException | IOException e) {
			_Logger.warning("Discovery failed. Message: " + e.getMessage());
		}
		
		return false;
	}
	
	/**
	 * Sends a DELETE for the resource. There is no payload.
	 * 
	 * @param resource The resource path.
	 * @param name Optional extra path segment. Null or blank is ignored.
	 * @param enableCON True for a confirmed message.
	 * @param timeout Seconds to wait for the response.
	 * @return True when the response is a success code.
	 */
	@Override
	public boolean sendDeleteRequest(ResourceNameEnum resource, String name, boolean enableCON, int timeout)
	{
		return sendSyncRequest("DELETE", resource, name, enableCON, timeout, null);
	}
	
	/**
	 * Sends a GET for the resource. A successful payload that matches a
	 * known data resource is passed to the listener.
	 * 
	 * @param resource The resource path.
	 * @param name Optional extra path segment. Null or blank is ignored.
	 * @param enableCON True for a confirmed message.
	 * @param timeout Seconds to wait for the response.
	 * @return True when the response is a success code.
	 */
	@Override
	public boolean sendGetRequest(ResourceNameEnum resource, String name, boolean enableCON, int timeout)
	{
		return sendSyncRequest("GET", resource, name, enableCON, timeout, null);
	}
	
	/**
	 * Sends a POST of {@code payload}. The content format is JSON.
	 * 
	 * @param resource The resource path.
	 * @param name Optional extra path segment. Null or blank is ignored.
	 * @param enableCON True for a confirmed message.
	 * @param payload The body to send.
	 * @param timeout Seconds to wait for the response.
	 * @return True when the response is a success code.
	 */
	@Override
	public boolean sendPostRequest(
		ResourceNameEnum resource, String name, boolean enableCON, String payload, int timeout)
	{
		return sendSyncRequest("POST", resource, name, enableCON, timeout, payload);
	}
	
	/**
	 * Sends a PUT of {@code payload}. The content format is JSON.
	 * 
	 * @param resource The resource path.
	 * @param name Optional extra path segment. Null or blank is ignored.
	 * @param enableCON True for a confirmed message.
	 * @param payload The body to send.
	 * @param timeout Seconds to wait for the response.
	 * @return True when the response is a success code.
	 */
	@Override
	public boolean sendPutRequest(
		ResourceNameEnum resource, String name, boolean enableCON, String payload, int timeout)
	{
		return sendSyncRequest("PUT", resource, name, enableCON, timeout, payload);
	}
	
	/**
	 * Stores the listener that receives GET and OBSERVE payloads.
	 * A null listener is rejected.
	 * 
	 * @param listener The listener, normally DeviceDataManager.
	 * @return True when the listener was stored.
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
	 * Points the client at {@code resource}.
	 * 
	 * @param resource The resource to select. Null is ignored.
	 */
	@Override
	public void setEndpointPath(ResourceNameEnum resource)
	{
		if (this.clientConn != null && resource != null) {
			this.clientConn.setURI(createUriPath(resource, null));
		}
	}
	
	/**
	 * Registers for notifications on {@code resource}. Sensor and system
	 * performance resources get a handler that converts JSON into the
	 * matching data object. Anything else is logged and passed through
	 * as text. The relation is stored so {@link #stopObserver} can cancel it.
	 * {@code ttl} is recorded in the log; Californium keeps the observation
	 * until it is cancelled.
	 * 
	 * @param resource The resource to observe.
	 * @param name Optional extra path segment. Null or blank is ignored.
	 * @param ttl Requested lifetime in seconds. Not enforced by this client.
	 * @return True when the first notification arrives and the relation is active.
	 */
	@Override
	public boolean startObserver(ResourceNameEnum resource, String name, int ttl)
	{
		if (this.clientConn == null || resource == null) {
			_Logger.warning("Cannot observe. Client or resource is null.");
			return false;
		}
		
		String uriPath = createUriPath(resource, name);
		
		_Logger.info("Observing resource [START]: " + uriPath + " (ttl sec = " + ttl + ")");
		
		this.clientConn.setURI(uriPath);
		
		CoapHandler handler;
		
		if (resource == ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE) {
			handler = new TelemetryObserverHandler(this.dataMsgListener, resource);
		} else if (resource == ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE) {
			handler = new SystemPerformanceObserverHandler(this.dataMsgListener, resource);
		} else {
			handler = new CoapClientObserverHandler(this.dataMsgListener, resource);
		}
		
		CoapObserveRelation relation = null;
		
		try {
			relation = this.clientConn.observeAndWait(handler);
		} catch (ConnectorException | IOException e) {
			_Logger.warning("Failed to observe resource: " + uriPath + ". Message: " + e.getMessage());
		}
		
		if (relation != null && ! relation.isCanceled()) {
			this.observeRelations.put(uriPath, relation);
			return relation.getCurrent() != null;
		}
		
		return false;
	}
	
	/**
	 * Cancels the observation started for this resource and name.
	 * 
	 * @param resourceType The resource being observed.
	 * @param name Optional extra path segment, matching the one passed to start.
	 * @param timeout Unused. Californium cancels without a separate wait.
	 * @return True when an active observation was cancelled.
	 */
	@Override
	public boolean stopObserver(ResourceNameEnum resourceType, String name, int timeout)
	{
		String uriPath = createUriPath(resourceType, name);
		CoapObserveRelation relation = this.observeRelations.remove(uriPath);
		
		_Logger.info("Observing resource [STOP]: " + uriPath);
		
		if (relation != null) {
			relation.proactiveCancel();
			return true;
		}
		
		_Logger.warning("No active observation to cancel for: " + uriPath);
		return false;
	}
	
	
	// private methods
	
	private void initServerAddress()
	{
		// java.net.URL has no handler for "coap", so the address is built by hand
		this.serverAddr = this.protocol + "://" + this.host + ":" + this.port;
		
		initClient();
		
		_Logger.info("Using URL for server conn: " + this.serverAddr);
	}
	
	private void initClient()
	{
		try {
			if (Configuration.getStandard() == null) {
				Configuration config = new Configuration(
					CoapConfig.DEFINITIONS,
					UdpConfig.DEFINITIONS);
				
				Configuration.setStandard(config);
				_Logger.info("Initialized Californium configuration with standard definitions");
			}
			
			this.clientConn = new CoapClient(this.serverAddr);
			
			if (this.enableConfirmedMsgs) {
				this.clientConn.useCONs();
			} else {
				this.clientConn.useNONs();
			}
			
			_Logger.info("Created client connection to server / resource: " + this.serverAddr);
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to connect to server: " + getServerUri(), e);
		}
	}
	
	private String getServerUri()
	{
		return (this.clientConn != null ? this.clientConn.getURI() : this.serverAddr);
	}
	
	private String createUriPath(ResourceNameEnum resource, String name)
	{
		String uriPath = this.serverAddr;
		
		if (resource != null) {
			uriPath = uriPath + "/" + resource.getResourceName();
		}
		
		if (name != null && ! name.isBlank()) {
			uriPath = uriPath + "/" + name;
		}
		
		return uriPath;
	}
	
	private void applyTimeout(int timeout)
	{
		if (this.clientConn != null && timeout > 0) {
			this.clientConn.setTimeout(TimeUnit.SECONDS.toMillis(timeout));
		}
	}
	
	/**
	 * Shared path for GET, PUT, POST, and DELETE. Returns false when the
	 * call fails or the response code is an error (such as 4.04).
	 */
	private boolean sendSyncRequest(
		String method, ResourceNameEnum resource, String name, boolean enableCON, int timeout, String payload)
	{
		if (this.clientConn == null || resource == null) {
			_Logger.warning("Cannot send " + method + ". Client or resource is null.");
			return false;
		}
		
		if (enableCON) {
			this.clientConn.useCONs();
		} else {
			this.clientConn.useNONs();
		}
		
		String uriPath = createUriPath(resource, name);
		this.clientConn.setURI(uriPath);
		applyTimeout(timeout);
		
		CoapResponse response = null;
		
		try {
			if ("GET".equals(method)) {
				response = this.clientConn.get();
			} else if ("PUT".equals(method)) {
				response = this.clientConn.put(payload, MediaTypeRegistry.APPLICATION_JSON);
			} else if ("POST".equals(method)) {
				response = this.clientConn.post(payload, MediaTypeRegistry.APPLICATION_JSON);
			} else if ("DELETE".equals(method)) {
				response = this.clientConn.delete();
			}
		} catch (ConnectorException | IOException e) {
			_Logger.warning("Failed to issue " + method + " request. Message: " + e.getMessage());
		}
		
		if (response != null) {
			_Logger.info(
				"Handling " + method + ". Response: " + response.isSuccess() + " - " +
				response.getOptions() + " - " + response.getCode() + " - " + response.getResponseText());
			
			// only a GET body is the resource itself; the others are status text
			if ("GET".equals(method)) {
				deliverGetPayload(resource, response);
			} else if (this.dataMsgListener != null && response.getResponseText() != null) {
				this.dataMsgListener.handleIncomingMessage(resource, response.getResponseText());
			}
			
			return response.isSuccess();
		}
		
		_Logger.warning("Handling " + method + ". No response received for " + uriPath);
		return false;
	}
	
	/**
	 * Converts a successful GET payload when the resource is one of the
	 * known data types, and hands it to the listener.
	 */
	private void deliverGetPayload(ResourceNameEnum resource, CoapResponse response)
	{
		if (this.dataMsgListener == null || response == null || ! response.isSuccess()) {
			return;
		}
		
		String jsonData = response.getResponseText();
		
		if (jsonData == null || jsonData.isBlank()) {
			return;
		}
		
		try {
			if (resource == ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE) {
				this.dataMsgListener.handleSensorMessage(
					resource, DataUtil.getInstance().jsonToSensorData(jsonData));
			} else if (resource == ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE
				|| resource == ResourceNameEnum.GDA_SYSTEM_PERF_MSG_RESOURCE) {
				this.dataMsgListener.handleSystemPerformanceMessage(
					resource, DataUtil.getInstance().jsonToSystemPerformanceData(jsonData));
			} else if (resource == ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE
				|| resource == ResourceNameEnum.CDA_ACTUATOR_RESPONSE_RESOURCE) {
				ActuatorData data = DataUtil.getInstance().jsonToActuatorData(jsonData);
				
				if (data != null && data.isResponseFlagEnabled()) {
					this.dataMsgListener.handleActuatorCommandResponse(resource, data);
				} else {
					this.dataMsgListener.handleActuatorCommandRequest(resource, data);
				}
			} else {
				this.dataMsgListener.handleIncomingMessage(resource, jsonData);
			}
		} catch (Exception e) {
			_Logger.warning("Failed to deliver GET payload to listener. Message: " + e.getMessage());
		}
	}
	
}
