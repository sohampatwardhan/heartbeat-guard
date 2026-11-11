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

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.EnumSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.eclipse.californium.core.CoapResource;
import org.eclipse.californium.core.CoapServer;
import org.eclipse.californium.core.config.CoapConfig;
import org.eclipse.californium.core.network.CoapEndpoint;
import org.eclipse.californium.core.network.Endpoint;
import org.eclipse.californium.core.network.interceptors.MessageTracer;
import org.eclipse.californium.core.server.resources.Resource;
import org.eclipse.californium.elements.config.Configuration;
import org.eclipse.californium.elements.config.UdpConfig;

import programmingtheiot.common.ConfigConst;
import programmingtheiot.common.ConfigUtil;
import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.gda.connection.handlers.GenericCoapResourceHandler;
import programmingtheiot.gda.connection.handlers.GetActuatorCommandResourceHandler;
import programmingtheiot.gda.connection.handlers.UpdateSystemPerformanceResourceHandler;
import programmingtheiot.gda.connection.handlers.UpdateTelemetryResourceHandler;

/**
 * Adapter around Californium's {@link CoapServer} for the GDA.
 * <p>
 * The server hosts the resource tree the CDA uses: sensor and system
 * performance updates arrive as PUT, and actuation commands leave as GET
 * (including OBSERVE) on the actuator-command resource. The server binds
 * one UDP endpoint to the {@code host} and {@code port} in
 * {@code [Coap.GatewayService]} (committed as {@code 127.0.0.1:5683}).
 * {@code 127.0.0.1} rather than {@code localhost}, because on macOS
 * {@code localhost} can resolve to IPv6 only and an IPv4 client is then
 * refused.
 */
public class CoapServerGateway
{
	// static
	
	static
	{
		CoapConfig.register();
		UdpConfig.register();
	}
	
	private static final Logger _Logger =
		Logger.getLogger(CoapServerGateway.class.getName());
	
	// params
	
	private CoapServer coapServer = null;
	
	private IDataMessageListener dataMsgListener = null;
	
	private boolean msgTracerAdded = false;
	
	
	// constructors
	
	/**
	 * Creates the server and its default resources. {@code dataMsgListener}
	 * is the callback the update handlers use, and the recipient of the
	 * actuator-command handler (normally {@code DeviceDataManager}).
	 * 
	 * @param dataMsgListener The listener for incoming CoAP payloads.
	 */
	public CoapServerGateway(IDataMessageListener dataMsgListener)
	{
		super();
		
		this.dataMsgListener = dataMsgListener;
		
		initServer();
	}
	
	
	// public methods
	
	/**
	 * Adds {@code resource} under the path described by {@code resourceType}.
	 * A name such as {@code PIOT/ConstrainedDevice/SystemPerfMsg} becomes
	 * three levels. Parents that already exist are reused, so several
	 * handlers can share {@code PIOT/ConstrainedDevice}. {@code endName}
	 * is accepted for a future extra path segment and is not applied yet.
	 * 
	 * @param resourceType The resource whose path names the chain.
	 * @param endName Optional extra leaf name. Not applied yet.
	 * @param resource The handler that sits at the end of the chain.
	 */
	public void addResource(ResourceNameEnum resourceType, String endName, Resource resource)
	{
		// endName is reserved for a caller that needs a deeper path than
		// ResourceNameEnum already provides; the CDA and GDA share the enum
		if (resourceType != null && resource != null) {
			createAndAddResourceChain(resourceType, resource);
		}
	}
	
	/**
	 * Returns true when a resource with this name exists anywhere under
	 * the server root.
	 * 
	 * @param name The resource name to look for.
	 * @return True if a matching resource is registered.
	 */
	public boolean hasResource(String name)
	{
		if (name == null || this.coapServer == null || this.coapServer.getRoot() == null) {
			return false;
		}
		
		return findResource(this.coapServer.getRoot(), name) != null;
	}
	
	/**
	 * Replaces the listener passed to the constructor. A null listener
	 * is ignored. Handlers already created keep the listener they were
	 * given at construction.
	 * 
	 * @param listener The listener to store.
	 */
	public void setDataMessageListener(IDataMessageListener listener)
	{
		if (listener != null) {
			this.dataMsgListener = listener;
		}
	}
	
	/**
	 * Starts the Californium server. A {@link MessageTracer} is added to
	 * each endpoint once, so a later stop and start does not stack tracers.
	 * 
	 * @return True when the server was started; false when it was not
	 * initialized or start failed.
	 */
	public boolean startServer()
	{
		try {
			if (this.coapServer != null) {
				this.coapServer.start();
				
				if (! this.msgTracerAdded) {
					for (Endpoint ep : this.coapServer.getEndpoints()) {
						ep.addInterceptor(new MessageTracer());
					}
					
					this.msgTracerAdded = true;
				}
				
				return true;
			} else {
				_Logger.warning("CoAP server START failed. Not yet initialized.");
			}
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to start CoAP server.", e);
		}
		
		return false;
	}
	
	/**
	 * Stops the server and releases its threads. {@code stop()} alone
	 * leaves Californium's executor running, so this also calls
	 * {@code destroy()} and builds a new server with the same resources.
	 * A later {@link #startServer()} can open that server again.
	 * 
	 * @return True when the server was stopped; false when it was not
	 * initialized or stop failed.
	 */
	public boolean stopServer()
	{
		try {
			if (this.coapServer != null) {
				this.coapServer.stop();
				this.coapServer.destroy();
				
				// destroy() drops the resource tree; rebuild it so startServer() works again
				this.msgTracerAdded = false;
				initServer();
				
				return true;
			} else {
				_Logger.warning("CoAP server STOP failed. Not yet initialized.");
			}
		} catch (Exception e) {
			_Logger.log(Level.SEVERE, "Failed to stop CoAP server.", e);
		}
		
		return false;
	}
	
	
	// private methods
	
	/**
	 * Walks {@code resourceType}'s name chain and attaches {@code resource}
	 * as the leaf, creating any missing parent {@link CoapResource}.
	 * 
	 * @param resourceType The enum whose resource name is the path.
	 * @param resource The handler to place at the end of the path.
	 */
	private void createAndAddResourceChain(ResourceNameEnum resourceType, Resource resource)
	{
		_Logger.info("Adding server resource handler chain: " + resourceType.getResourceName());
		
		List<String> resourceNames = resourceType.getResourceNameChain();
		Queue<String> queue = new ArrayBlockingQueue<>(resourceNames.size());
		
		queue.addAll(resourceNames);
		
		Resource parentResource = this.coapServer.getRoot();
		
		// the root should already exist; this only runs if it does not
		if (parentResource == null) {
			parentResource = new CoapResource(queue.poll());
			this.coapServer.add(parentResource);
		}
		
		while (! queue.isEmpty()) {
			String   resourceName = queue.poll();
			Resource nextResource = parentResource.getChild(resourceName);
			
			if (nextResource == null) {
				if (queue.isEmpty()) {
					nextResource = resource;
					nextResource.setName(resourceName);
				} else {
					nextResource = new CoapResource(resourceName);
				}
				
				parentResource.add(nextResource);
			}
			
			parentResource = nextResource;
		}
	}
	
	private Resource findResource(Resource parent, String name)
	{
		if (parent == null || name == null) {
			return null;
		}
		
		if (name.equals(parent.getName())) {
			return parent;
		}
		
		for (Resource child : parent.getChildren()) {
			Resource found = findResource(child, name);
			
			if (found != null) {
				return found;
			}
		}
		
		return null;
	}
	
	/**
	 * Creates the three handlers the CDA needs and registers them, then
	 * registers a {@link GenericCoapResourceHandler} for every other
	 * {@link ResourceNameEnum} entry. The actuator handler is also given to
	 * the listener so {@code DeviceDataManager} can push a command out
	 * through OBSERVE.
	 */
	private void initDefaultResources()
	{
		GetActuatorCommandResourceHandler getActuatorCmdResourceHandler =
			new GetActuatorCommandResourceHandler(
				ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE);
		
		if (this.dataMsgListener != null) {
			this.dataMsgListener.setActuatorDataListener(null, getActuatorCmdResourceHandler);
		}
		
		addResource(ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE, null, getActuatorCmdResourceHandler);
		
		UpdateTelemetryResourceHandler updateTelemetryResourceHandler =
			new UpdateTelemetryResourceHandler(
				ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE.getResourceType());
		
		updateTelemetryResourceHandler.setDataMessageListener(this.dataMsgListener);
		
		addResource(
			ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE, null, updateTelemetryResourceHandler);
		
		UpdateSystemPerformanceResourceHandler updateSystemPerformanceResourceHandler =
			new UpdateSystemPerformanceResourceHandler(
				ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE.getResourceType());
		
		updateSystemPerformanceResourceHandler.setDataMessageListener(this.dataMsgListener);
		
		addResource(
			ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE, null, updateSystemPerformanceResourceHandler);
		
		// every other ResourceNameEnum entry gets a generic handler, so the
		// whole enum shows up in discovery and answers a GET
		Set<ResourceNameEnum> dedicated = EnumSet.of(
			ResourceNameEnum.CDA_ACTUATOR_CMD_RESOURCE,
			ResourceNameEnum.CDA_SENSOR_MSG_RESOURCE,
			ResourceNameEnum.CDA_SYSTEM_PERF_MSG_RESOURCE);
		
		for (ResourceNameEnum resource : ResourceNameEnum.values()) {
			if (! dedicated.contains(resource)) {
				GenericCoapResourceHandler genericResourceHandler =
					new GenericCoapResourceHandler(resource);
				
				genericResourceHandler.setDataMessageListener(this.dataMsgListener);
				
				addResource(resource, null, genericResourceHandler);
			}
		}
	}
	
	/**
	 * Creates the Californium server with one endpoint bound to the
	 * configured host and port, then registers the resources. If the host
	 * can't be resolved, Californium's default endpoint (all interfaces,
	 * port 5683) is used instead.
	 */
	private void initServer(ResourceNameEnum ...resources)
	{
		ConfigUtil configUtil = ConfigUtil.getInstance();
		
		String host = configUtil.getProperty(
			ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.HOST_KEY, ConfigConst.DEFAULT_HOST);
		
		int port = configUtil.getInteger(
			ConfigConst.COAP_GATEWAY_SERVICE, ConfigConst.PORT_KEY, ConfigConst.DEFAULT_COAP_PORT);
		
		this.coapServer = new CoapServer();
		
		try {
			InetSocketAddress bindAddr = new InetSocketAddress(InetAddress.getByName(host), port);
			
			CoapEndpoint endpoint =
				new CoapEndpoint.Builder()
					.setInetSocketAddress(bindAddr)
					.setConfiguration(Configuration.getStandard())
					.build();
			
			this.coapServer.addEndpoint(endpoint);
			
			_Logger.info("CoAP server endpoint: " + bindAddr);
		} catch (UnknownHostException e) {
			_Logger.warning("Can't resolve CoAP host " + host + ". Using the default endpoint.");
		}
		
		initDefaultResources();
	}
	
}
