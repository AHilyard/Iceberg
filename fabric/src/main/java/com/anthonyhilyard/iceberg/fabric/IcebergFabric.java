package com.anthonyhilyard.iceberg.fabric;

import com.anthonyhilyard.iceberg.events.common.LevelEvents;
import com.anthonyhilyard.iceberg.events.server.PlayerLoginEvent;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public final class IcebergFabric implements ModInitializer
{
	@Override
	public void onInitialize()
	{
		// Register for both integrated and dedicated servers.
		ServerLevelEvents.LOAD.register((server, level) -> LevelEvents.LOAD.invoker().onLoad(level));
		ServerLevelEvents.UNLOAD.register((server, level) -> LevelEvents.UNLOAD.invoker().onUnload(level));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> PlayerLoginEvent.EVENT.invoker().playerLogin(handler.player, server));
	}
}
