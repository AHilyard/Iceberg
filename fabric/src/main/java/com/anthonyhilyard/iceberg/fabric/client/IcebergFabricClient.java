package com.anthonyhilyard.iceberg.fabric.client;

import com.anthonyhilyard.iceberg.client.IcebergClient;
import com.anthonyhilyard.iceberg.events.client.ItemTooltipEvent;
import com.anthonyhilyard.iceberg.events.client.RegisterTooltipComponentFactoryEvent;
import com.anthonyhilyard.iceberg.events.common.LevelEvents;
import com.anthonyhilyard.iceberg.fabric.config.ConfigTracker;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.loader.api.FabricLoader;

public final class IcebergFabricClient implements ClientModInitializer
{
	@Override
	public void onInitializeClient()
	{
		// Common setup.
		IcebergClient.init();

		// Register all client events.
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> LevelEvents.LOAD.invoker().onLoad(level));
		ClientTooltipComponentCallback.EVENT.register(data -> RegisterTooltipComponentFactoryEvent.EVENT.invoker().getComponent(data));
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> ItemTooltipEvent.EVENT.invoker().onItemTooltip(stack, context, flag, lines));

		// Load configs.
		ConfigTracker.INSTANCE.loadConfigs(FabricLoader.getInstance().getConfigDir());
	}
}
