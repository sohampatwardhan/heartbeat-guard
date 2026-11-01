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

package programmingtheiot.gda.connection.handlers;

import java.util.logging.Logger;

import org.eclipse.californium.core.CoapResource;
import org.eclipse.californium.core.coap.CoAP.ResponseCode;
import org.eclipse.californium.core.coap.MediaTypeRegistry;
import org.eclipse.californium.core.server.resources.CoapExchange;

import programmingtheiot.common.IActuatorDataListener;
import programmingtheiot.common.ResourceNameEnum;
import programmingtheiot.data.ActuatorData;
import programmingtheiot.data.DataUtil;

/**
 * CoAP resource the CDA reads to learn about an actuation command.
 * <p>
 * {@code DeviceDataManager} holds this handler as its
 * {@link IActuatorDataListener}. When a command is ready,
 * {@link #onActuatorDataUpdate(ActuatorData)} copies it into the stored
 * {@link ActuatorData} and calls {@link #changed()}, which notifies any
 * client that issued an OBSERVE on this resource. A GET returns the
 * current command as JSON. PUT, POST, and DELETE are left to
 * {@link CoapResource}, which replies 4.05 (Method Not Allowed).
 */
public class GetActuatorCommandResourceHandler extends CoapResource
	implements IActuatorDataListener
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(GetActuatorCommandResourceHandler.class.getName());
	
	// params
	
	private ActuatorData actuatorData = null;
	
	
	// constructors
	
	/**
	 * Creates an observable actuator-command resource from the enum.
	 * The leaf name and the observable flag both come from {@code resource}.
	 * 
	 * @param resource The actuator-command resource description.
	 */
	public GetActuatorCommandResourceHandler(ResourceNameEnum resource)
	{
		this(resource.getResourceType(), resource.isObservable());
	}
	
	/**
	 * Creates the resource, marks it visible, and marks it observable when
	 * {@code isObservable} is true. The stored {@link ActuatorData} is
	 * created here so the first update has an instance to copy into.
	 * 
	 * @param resourceName The leaf resource name.
	 * @param isObservable True when clients may OBSERVE this resource.
	 */
	public GetActuatorCommandResourceHandler(String resourceName, boolean isObservable)
	{
		super(resourceName);
		
		super.setVisible(true);
		super.setObservable(isObservable);
		
		// updates are applied to this instance, so it must exist before the first GET
		this.actuatorData = new ActuatorData();
		
		_Logger.info("Resource handler created with name: " + resourceName);
	}
	
	
	// public methods
	
	/**
	 * Replies to a GET with the current {@link ActuatorData} as JSON
	 * and a 2.05 (Content) response. The response is sent immediately
	 * so Californium can piggyback it on the ACK, which is what an
	 * observing client needs for the initial GET that starts OBSERVE.
	 * 
	 * @param context The CoAP exchange for this request.
	 */
	@Override
	public void handleGET(CoapExchange context)
	{
		String jsonData = DataUtil.getInstance().actuatorDataToJson(this.actuatorData);
		
		context.respond(ResponseCode.CONTENT, jsonData, MediaTypeRegistry.APPLICATION_JSON);
	}
	
	/**
	 * Copies {@code data} into the stored command and notifies observing
	 * clients. Returns false when {@code data} is null.
	 * 
	 * @param data The actuation command from DeviceDataManager.
	 * @return True when observers were notified; false otherwise.
	 */
	@Override
	public boolean onActuatorDataUpdate(ActuatorData data)
	{
		if (data != null && this.actuatorData != null) {
			this.actuatorData.updateData(data);
			
			// notify all connected clients
			super.changed();
			
			_Logger.fine(
				"Actuator data updated for URI: " + super.getURI() +
				": Data value = " + this.actuatorData.getValue());
			
			return true;
		}
		
		return false;
	}
	
}
