package com.anthonyhilyard.iceberg.util;

import java.util.List;
import java.util.Optional;

import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public interface ITooltipAccess
{
	void setIcebergTooltipStack(ItemStack stack);

	/**
	 * The tooltip set next is this item's, made of these lines and this image rather than the item's own: a mod that
	 * shows its own lines for an item (a short name-and-rarity label, say) still gets the item's tooltip style.
	 * Forgotten with the stack once that tooltip is drawn.
	 */
	void setIcebergTooltipStack(ItemStack stack, List<? extends FormattedText> lines, Optional<TooltipComponent> image);
	ItemStack getIcebergTooltipStack();
}
