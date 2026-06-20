package com.remoteredstone;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RemoteRedstone implements ModInitializer {
	public static final String MOD_ID = "remoteredstone";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("[Remote Redstone] Initializing");

		ModBlocks.initialize();

		// Poll the localhost control server only while a world/server is running.
		ServerLifecycleEvents.SERVER_STARTED.register(server -> RemoteState.start());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> RemoteState.stop());
	}
}
