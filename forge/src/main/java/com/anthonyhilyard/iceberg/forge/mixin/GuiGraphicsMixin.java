package com.anthonyhilyard.iceberg.forge.mixin;

import com.anthonyhilyard.iceberg.events.client.RenderTooltipEvents;
import com.anthonyhilyard.iceberg.events.client.RenderTooltipEvents.ColorExtResult;
import com.anthonyhilyard.iceberg.events.client.RenderTooltipEvents.PreExtResult;
import com.anthonyhilyard.iceberg.util.INestedTooltipAccess;
import com.anthonyhilyard.iceberg.util.ITooltipAccess;
import com.anthonyhilyard.iceberg.util.Tooltips;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin implements ITooltipAccess
{

	@Shadow @Final private Minecraft minecraft;

	@Shadow private ItemStack tooltipStack;

	@Override
	public void setIcebergTooltipStack(ItemStack stack)
	{
		tooltipStack = stack != null ? stack : ItemStack.EMPTY;
	}

	@ModifyArg(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;IIZLnet/minecraft/resources/Identifier;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ZI)V"))
	private List<ClientTooltipComponent> gatherSlotComponents(Font font, List<ClientTooltipComponent> components, int x, int y, ClientTooltipPositioner positioner, Identifier resource, boolean replaceExisting, int linesBeforeExtraSpace)
	{
		if (tooltipStack.isEmpty()) return components;
		GuiGraphicsExtractor self = (GuiGraphicsExtractor)(Object)this;
		return ForgeHooksClient.gatherTooltipComponents(tooltipStack, Screen.getTooltipFromItem(minecraft, tooltipStack), tooltipStack.getTooltipImage(), x, self.guiWidth(), self.guiHeight(), font);
	}

	@ModifyVariable(method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ILnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), argsOnly = true)
	private List<ClientTooltipComponent> makeComponentsMutableForge(List<ClientTooltipComponent> components)
	{
		return new ArrayList<>(components);
	}

	@Inject(method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ILnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
	private void preRenderTooltipForge(Font font, List<ClientTooltipComponent> components, int x, int y, ClientTooltipPositioner positioner, Identifier resource, int linesBeforeExtraSpace, ItemStack itemStack, CallbackInfo info)
	{
		GuiGraphicsExtractor self = (GuiGraphicsExtractor)(Object)this;

		int width = minecraft.getWindow().getGuiScaledWidth();
		int height = minecraft.getWindow().getGuiScaledHeight();

		if (minecraft.gui.screen() != null)
		{
			width = minecraft.gui.screen().width;
			height = minecraft.gui.screen().height;
		}

		if (itemStack != null && itemStack.isEmpty())
		{
			// Possible nested item.
			itemStack = ((INestedTooltipAccess) self).getIcebergNestedTooltipStack();
		}

		if (itemStack != null && !itemStack.isEmpty())
		{
			int backgroundStart = Tooltips.DEFAULT_COLORS.backgroundColorStart().getValue();
			int backgroundEnd = Tooltips.DEFAULT_COLORS.backgroundColorEnd().getValue();
			int borderStart = Tooltips.DEFAULT_COLORS.borderColorStart().getValue();
			int borderEnd = Tooltips.DEFAULT_COLORS.borderColorEnd().getValue();

			ColorExtResult colorResult = RenderTooltipEvents.COLOREXT.invoker().onColor(itemStack, self, x, y, font, backgroundStart, backgroundEnd, borderStart, borderEnd, components, false, 0, resource, false, false);

			if (colorResult != null)
			{
				Tooltips.currentColors = new Tooltips.TooltipColors(TextColor.fromRgb(colorResult.backgroundStart()), TextColor.fromRgb(colorResult.backgroundEnd()), TextColor.fromRgb(colorResult.borderStart()), TextColor.fromRgb(colorResult.borderEnd()));
				Tooltips.gradientBackground = colorResult.gradientBackground();
				Tooltips.gradientBorder = colorResult.gradientBorder();
			}
			else
			{
				Tooltips.currentColors = Tooltips.DEFAULT_COLORS;
				Tooltips.gradientBackground = false;
				Tooltips.gradientBorder = false;
			}

			PreExtResult preResult = RenderTooltipEvents.PREEXT.invoker().onPre(itemStack, self, x, y, width, height, font, components, positioner, false, 0, linesBeforeExtraSpace > 0);
			if (preResult.result() != InteractionResult.PASS)
			{
				info.cancel();
			}
		}
		else
		{
			Tooltips.currentColors = Tooltips.DEFAULT_COLORS;
			Tooltips.gradientBackground = false;
			Tooltips.gradientBorder = false;
		}
	}

	@Inject(method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ILnet/minecraft/world/item/ItemStack;)V", at = @At("TAIL"))
	private void postRenderTooltipForge(Font font, List<ClientTooltipComponent> components, int x, int y, ClientTooltipPositioner positioner, Identifier resource, int linesBeforeExtraSpace, ItemStack itemStack, CallbackInfo info)
	{
		GuiGraphicsExtractor self = (GuiGraphicsExtractor)(Object)this;

		if (itemStack != null && itemStack.isEmpty())
		{
			// Possible nested item.
			itemStack = ((INestedTooltipAccess) self).getIcebergNestedTooltipStack();
		}

		if (itemStack != null && !itemStack.isEmpty() && !components.isEmpty())
		{
			int tooltipWidth = 0;
			int tooltipHeight = components.size() == 1 ? -2 : 0;
			for (ClientTooltipComponent c : components)
			{
				int w = c.getWidth(font);
				if (w > tooltipWidth) tooltipWidth = w;
				tooltipHeight += c.getHeight(font);
			}

			Vector2ic pos = positioner.positionTooltip(self.guiWidth(), self.guiHeight(), x, y, tooltipWidth, tooltipHeight);
			RenderTooltipEvents.POSTEXT.invoker().onPost(itemStack, self, pos.x(), pos.y(), font, tooltipWidth, tooltipHeight, components, false, 0, linesBeforeExtraSpace > 0);
		}
	}
}