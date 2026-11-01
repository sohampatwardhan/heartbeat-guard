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
import org.eclipse.californium.core.coap.OptionSet;

import programmingtheiot.common.IDataMessageListener;


/**
 * Callback for an asynchronous CoAP request. Californium invokes
 * {@link #onLoad(CoapResponse)} when a response arrives and
 * {@link #onError()} when the exchange fails. The payload is logged.
 * Turning it into a data object is left to a handler that knows the
 * resource, such as {@link TelemetryObserverHandler}.
 */
public class GenericCoapResponseHandler implements CoapHandler
{
	// static
	
	private static final Logger _Logger =
		Logger.getLogger(GenericCoapResponseHandler.class.getName());
	
	// params
	
	private IDataMessageListener dataMsgListener = null;
	
	
	// constructors
	
	/**
	 * Default.
	 * 
	 */
	public GenericCoapResponseHandler()
	{
		this((IDataMessageListener) null);
	}
	
	/**
	 * Constructor.
	 * 
	 */
	public GenericCoapResponseHandler(IDataMessageListener listener)
	{
		super();
		
		dataMsgListener = listener;
		
		_Logger.fine("Response handler created. IDataMessageListener is " + (listener != null ? "set" : "not set"));
	}
	
	
	// public methods
	
	
	/**
	 *
	 */
	@Override
	public void onLoad(CoapResponse response)
	{
		if (response != null) {
			OptionSet options = response.getOptions();
			
			_Logger.info("Processing CoAP response. Options: " + options);
			_Logger.info("Processing CoAP response. MID: " + response.advanced().getMID());
			_Logger.info("Processing CoAP response. Token: " + response.advanced().getTokenString());
			_Logger.info("Processing CoAP response. Code: " + response.getCode());
			_Logger.info(" --> Payload: " + response.getResponseText());
			
			// the resource this response belongs to is not known here, so the
			// payload is not converted; a typed handler does that
			if (this.dataMsgListener != null) {
				_Logger.fine("IDataMessageListener is set. Payload logged above.");
			}
		} else {
			_Logger.warning("No CoAP response to process. Response is null.");
		}
	}


	/**
	 *
	 */
	@Override
	public void onError()
	{
		// TODO: handle this
		_Logger.warning("Error processing CoAP response. Ignoring.");
	}
	
}
