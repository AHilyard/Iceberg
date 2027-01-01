package com.anthonyhilyard.iceberg.mixin;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor
{
	@Invoker("getHoveredSlot")
	SlotWidget iceberg$getHoveredSlot();

	@Invoker("getFocusedSlotWidget")
	SlotWidget iceberg$getFocusedSlotWidget();
}
