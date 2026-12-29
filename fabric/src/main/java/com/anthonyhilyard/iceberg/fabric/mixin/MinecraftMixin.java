package com.anthonyhilyard.iceberg.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;

import com.anthonyhilyard.iceberg.events.common.LevelEvents;

import net.minecraft.client.Minecraft;

@Mixin(Minecraft.class)
public class MinecraftMixin
{
	@Inject(method = {"setLevel", "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", "clearClientLevel"}, at = @At("HEAD"))
	private void levelUnloadBeforeChange(CallbackInfo info)
	{
		Minecraft minecraft = (Minecraft)(Object)this;
		if (minecraft.level != null)
		{
			LevelEvents.UNLOAD.invoker().onUnload(minecraft.level);
		}
	}
}
