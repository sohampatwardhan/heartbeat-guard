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

import org.eclipse.californium.core.CoapHandler;
import org.eclipse.californium.core.CoapResponse;

import programmingtheiot.common.IDataMessageListener;
import programmingtheiot.common.ResourceNameEnum;

/**
 * Handles OBSERVE notifications whose payload is not a known data type.
 * The text is logged and passed to {@link IDataMessageListener#handleIncomingMessage}.
 */
public class CoapClientObserverHandler implements CoapHandler
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(CoapClientObserverHandler.class.getName());
	
	// params
	
	private IDataMessageListener dataMsgListener = null;
	private ResourceNameEnum resourceType = null;
	
	
	// constructors
	
	/**
	 * @param dataMsgListener The listener that receives each notification.
	 * @param resourceType The resource the observation was registered on.
	 */
	public CoapClientObserverHandler(IDataMessageListener dataMsgListener, ResourceNameEnum resourceType)
	{
		super();
		
		this.dataMsgListener = dataMsgListener;
		this.resourceType = resourceType;
	}
	
	
	// public methods
	
	/**
	 * Logs an observation error. Californium calls this when the
	 * observation fails or is rejected.
	 */
	@Override
	public void onError()
	{
		_Logger.warning("Handling CoAP error for observation of " + this.resourceType);
	}
	
	/**
	 * Logs the notification and forwards the text to the listener.
	 * 
	 * @param response The notification from the server.
	 */
	@Override
	public void onLoad(CoapResponse response)
	{
		if (response != null && response.isSuccess()) {
			String payload = response.getResponseText();
			
			_Logger.info("Received CoAP observe payload: " + payload);
			
			if (this.dataMsgListener != null && payload != null) {
				this.dataMsgListener.handleIncomingMessage(this.resourceType, payload);
			}
		} else {
			_Logger.warning(
				"Response received with error: " + (response == null ? "null" : response.getCode()));
		}
	}
	
}
