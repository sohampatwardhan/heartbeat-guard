#####
# 
# This class is part of the Programming the Internet of Things
# project, and is available via the MIT License, which can be
# found in the LICENSE file at the top level of this repository.
# 
# You may find it more helpful to your design to adjust the
# functionality, constants and interfaces (if there are any)
# provided within in order to meet the needs of your specific
# Programming the Internet of Things project.
# 

import logging

from threading import Thread
from time import sleep

from coapthon.server.coap import CoAP
from coapthon.resources.resource import Resource

import programmingtheiot.common.ConfigConst as ConfigConst

from programmingtheiot.common.ConfigUtil import ConfigUtil
from programmingtheiot.common.ResourceNameEnum import ResourceNameEnum

from programmingtheiot.common.IDataMessageListener import IDataMessageListener
from programmingtheiot.cda.connection.handlers.GetTelemetryResourceHandler import GetTelemetryResourceHandler
from programmingtheiot.cda.connection.handlers.UpdateActuatorResourceHandler import UpdateActuatorResourceHandler
from programmingtheiot.cda.connection.handlers.GetSystemPerformanceResourceHandler import GetSystemPerformanceResourceHandler

class CoapServerAdapter():
	"""
	Definition for a CoAP communications server, with embedded test functions.
	
	"""
	
	def __init__(self, dataMsgListener = None):
		"""
		Constructor for CoapServerAdapter. Not implemented: the CoAP
		server runs on the GDA (Lab Module 08), so this stays a shell.
		
		@param dataMsgListener The listener for incoming data (not used).
		"""
		pass
		
	def addResource(self, resourcePath: ResourceNameEnum = None, endName: str = None, resource = None):
		"""
		Adds a resource handler to the server. Not implemented.
		
		@param resourcePath The resource path to register.
		@param endName An optional name appended to the resource path.
		@param resource The resource handler to register.
		"""
		pass
				
	def startServer(self):
		"""
		Starts the CoAP server. Not implemented.
		"""
		pass
	
	def stopServer(self):
		"""
		Stops the CoAP server. Not implemented.
		"""
		pass
	
	def setDataMessageListener(self, listener: IDataMessageListener = None) -> bool:
		"""
		Sets the listener for incoming data. Not implemented.
		
		@param listener The IDataMessageListener to use.
		@return bool True on success (always None here, as it is a shell).
		"""
		pass
