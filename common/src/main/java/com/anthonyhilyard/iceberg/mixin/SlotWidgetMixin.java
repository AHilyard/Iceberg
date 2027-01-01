package com.anthonyhilyard.iceberg.mixin;

import com.anthonyhilyard.iceberg.util.ITooltipAccess;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.Slot;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SlotWidget.class)
public class SlotWidgetMixin
{
	@Shadow @Final private Slot slot;

	@Inject(method = "extractTooltipForNextRenderPass", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/inventory/SlotWidget;updateTooltip()V"))
	private void captureSlotStack(GuiGraphicsExtractor graphics, CallbackInfo info)
	{
		if (graphics instanceof ITooltipAccess access)
		{
			access.setIcebergTooltipStack(slot.getItem());
		}
	}
}
