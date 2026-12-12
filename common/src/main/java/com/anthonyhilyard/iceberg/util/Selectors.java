package com.anthonyhilyard.iceberg.util;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class Selectors
{
	private static Map<String, Rarity> rarities = new HashMap<String, Rarity>() {{
		put("common", Rarity.COMMON);
		put("uncommon", Rarity.UNCOMMON);
		put("rare", Rarity.RARE);
		put("epic", Rarity.EPIC);
	}};

	private static Map<String, BiPredicate<Tag, String>> nbtComparators = new HashMap<String, BiPredicate<Tag, String>>() {{
		put("=",  (tag, value) -> {
			return tag.toString().contentEquals(value);
		});

		put("!=", (tag, value) -> !tag.toString().contentEquals(value));

		put(">",  (tag, value) -> {
			try
			{
				double parsedValue = Double.valueOf(value);
				if (tag instanceof NumericTag numericTag)
				{
					return numericTag.doubleValue() > parsedValue;
				}
				else
				{
					return false;
				}
			}
			catch (Exception e)
			{
				return false;
			}
		});

		put("<",  (tag, value) -> {
			try
			{
				double parsedValue = Double.valueOf(value);
				if (tag instanceof NumericTag numericTag)
				{
					return numericTag.doubleValue() < parsedValue;
				}
				else
				{
					return false;
				}
			}
			catch (Exception e)
			{
				return false;
			}
		});
	}};

	public static record SelectorDocumentation(String name, String description, List<String> examples)
	{
		public SelectorDocumentation(String name, String description, String... examples) { this(name, description, Arrays.asList(examples)); }
	}

	public static List<SelectorDocumentation> selectorDocumentation()
	{
		return Arrays.asList(
			new SelectorDocumentation("Match all", "Specifying just an asterisk (*) will match all items.", "*"),
			new SelectorDocumentation("Item ID", "Use item ID to match single items.  Must include mod name for modded items.", "minecraft:stick", "iron_ore", "spoiledeggs:spoiled_egg"),
			new SelectorDocumentation("Tag", "$ followed by tag name to match all items with that tag.", "$forge:stone", "$planks"),
			new SelectorDocumentation("Mod name", "@ followed by mod identifier to match all items from that mod.", "@spoiledeggs"),
			new SelectorDocumentation("Rarity", "! followed by item's rarity to match all items with that rarity.  This is ONLY vanilla rarities.", "!uncommon", "!rare", "!epic"),
			new SelectorDocumentation("Item name color", "# followed by color hex code, to match all items with that exact color item name.", "#23F632"),
			new SelectorDocumentation("Display name", "% followed by any text.  Will match any item with this text (case-sensitive) in its tooltip display name.", "%Netherite", "%Uncommon"),
			new SelectorDocumentation("Tooltip text", "^ followed by any text.  Will match any item with this text (case-sensitive) anywhere in the tooltip text (besides the name).", "^Legendary"),
			new SelectorDocumentation("NBT/Item component", "& followed by tag or component name and optional comparator (=, >, <, or !=) and value, in the format <name><comparator><value> or just <name>.", "&damage>100", "&Tier>1", "&map_id!=128", "&enchantments"),
			new SelectorDocumentation("Negation", "~ followed by any selector above.  This selector will be negated, matching every item that does NOT match the selector.", "~minecraft:stick", "~!uncommon", "~@minecraft"),
			new SelectorDocumentation("Combining selectors", "Any number of selectors can be combined by separating them with a plus sign.", "minecraft:diamond_sword+&enchantments", "minecraft:stick+~!common+&damage>100")
		);
	}

	/**
	 * Returns true if this selector is syntactically valid.
	 * @param value The selector.
	 * @return True if the selector syntax is valid, false otherwise.
	 */
	public static boolean validateSelector(String value)
	{
		// First check if this is a combination of selectors.
		if (value.contains("+"))
		{
			for (String selector : value.split("\\+"))
			{
				if (!validateSelector(selector))
				{
					return false;
				}
			}
			return true;
		}

		// If this is a negation, remove the ~ and validate the rest.
		if (value.startsWith("~"))
		{
			return validateSelector(value.substring(1));
		}

		// If this is a wildcard selector, it is valid.
		if (value.contentEquals("*"))
		{
			return true;
		}

		// This is a tag, which should be a resource location.
		if (value.startsWith("$"))
		{
			return Identifier.tryParse(value.substring(1)) != null;
		}
		// Mod IDs need to conform to this regex: ^[a-z][a-z0-9_-]{1,63}$
		else if (value.startsWith("@"))
		{
			return value.substring(1).matches("^[a-z][a-z0-9_-]{1,63}$");
		}
		// If this is a rarity, make sure it's a valid one.
		else if (value.startsWith("!"))
		{
			return rarities.keySet().contains(value.substring(1).toLowerCase());
		}
		// If this is a hex color, ensure it's in a valid format.
		else if (value.startsWith("#"))
		{
			return TextColor.parseColor(value).result().orElse(null) != null;
		}
		// Text matches are always considered valid.
		else if (value.startsWith("%") || value.startsWith("^"))
		{
			return true;
		}
		// Any text is valid for NBT/component selectors.
		else if (value.startsWith("&"))
		{
			return true;
		}
		// Otherwise it's an item, so just make sure it's a value resource location.
		else
		{
			return value == null || value == "" || Identifier.tryParse(value) != null;
		}
	}

	/**
	 * An item checked against many selectors, such as every frame of a tooltip pack: what the selectors read of it
	 * (its NBT, tooltip text, display name and name color) is worked out once, when first needed, and reused.
	 * Make one per check of an item; it does not follow later changes to the stack.
	 */
	public static class MatchContext
	{
		private final ItemStack item;
		private final HolderLookup.Provider provider;
		private String identifier;
		private Tag tag;
		private String tooltipText;
		private String displayName;
		private TextColor nameColor;
		private boolean nameColorKnown;

		public MatchContext(ItemStack item, HolderLookup.Provider provider)
		{
			this.item = item;
			this.provider = provider;
		}

		public ItemStack item()
		{
			return item;
		}

		private String identifier()
		{
			if (identifier == null)
			{
				identifier = BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
			}
			return identifier;
		}

		private Tag tag()
		{
			if (tag == null)
			{
				tag = ItemStack.CODEC.encodeStart(provider.createSerializationContext(NbtOps.INSTANCE), item).getOrThrow();
			}
			return tag;
		}

		private String tooltipText()
		{
			if (tooltipText == null)
			{
				Minecraft mc = Minecraft.getInstance();
				List<Component> lines = item.getTooltipLines(TooltipContext.EMPTY, mc.player, TooltipFlag.Default.ADVANCED);
				StringBuilder text = new StringBuilder();

				// Skip title line.
				for (int n = 1; n < lines.size(); n++)
				{
					text.append(lines.get(n).getString()).append('\n');
				}
				tooltipText = text.toString();
			}
			return tooltipText;
		}

		private String displayName()
		{
			if (displayName == null)
			{
				displayName = item.getDisplayName().getString();
			}
			return displayName;
		}

		private TextColor nameColor()
		{
			if (!nameColorKnown)
			{
				nameColor = ItemColor.getColorForItem(item, TextColor.fromRgb(0xFFFFFF));
				nameColorKnown = true;
			}
			return nameColor;
		}
	}

	/**
	 * Returns true if the given item is matched by the given selector.
	 * @param item An ItemStack instance of an item to check.
	 * @param selector A selector string to check against.
	 * @return True if the item matches, false otherwise.
	 */
	public static boolean itemMatches(ItemStack item, String selector, HolderLookup.Provider provider)
	{
		return itemMatches(new MatchContext(item, provider), selector);
	}

	/**
	 * Returns true if the context's item is matched by the given selector. Checking one item against many selectors
	 * through one context works out what they read of the item only once.
	 * @param context The item to check, as a {@link MatchContext}.
	 * @param selector A selector string to check against.
	 * @return True if the item matches, false otherwise.
	 */
	@SuppressWarnings("removal")
	public static boolean itemMatches(MatchContext context, String selector)
	{
		ItemStack item = context.item();
		if (item.isEmpty())
		{
			return false;
		}

		// If this is a combination of selectors, check each one.
		if (selector.contains("+"))
		{
			for (String subSelector : selector.split("\\+"))
			{
				if (!itemMatches(context, subSelector))
				{
					return false;
				}
			}
			return true;
		}

		// If this is a negation, remove the ~ and check the rest.
		if (selector.startsWith("~"))
		{
			return !itemMatches(context, selector.substring(1));
		}
		
		// Wildcard
		if (selector.contentEquals("*"))
		{
			return true;
		}

		// Item ID
		String itemIdentifier = context.identifier();
		if (selector.equals(itemIdentifier) || selector.equals(itemIdentifier.replace("minecraft:", "")))
		{
			return true;
		}
		// Mod ID
		else if (selector.startsWith("@"))
		{
			if (itemIdentifier.startsWith(selector.substring(1) + ":"))
			{
				return true;
			}
		}
		// Item name color
		else if (selector.startsWith("#"))
		{
			TextColor entryColor = TextColor.parseColor(selector).result().orElse(null);
			if (entryColor != null && entryColor.equals(context.nameColor()))
			{
				return true;
			}
		}
		// Vanilla rarity
		else if (selector.startsWith("!"))
		{
			if (item.getRarity() == rarities.get(selector.substring(1)))
			{
				return true;
			}
		}
		// Item tag
		else if (selector.startsWith("$"))
		{
			Optional<HolderSet.Named<Item>> matchingTag = BuiltInRegistries.ITEM.getTags().filter(tagKey -> tagKey.key().location().equals(Identifier.parse(selector.substring(1)))).findFirst();
			if (matchingTag.isPresent() && item.is(matchingTag.get()))
			{
				return true;
			}
		}
		// Item display name
		else if (selector.startsWith("%"))
		{
			if (context.displayName().contains(selector.substring(1)))
			{
				return true;
			}
		}
		// Tooltip text
		else if (selector.startsWith("^"))
		{
			if (context.tooltipText().contains(selector.substring(1)))
			{
				return true;
			}
		}
		// NBT tag/item component
		else if (selector.startsWith("&"))
		{
			String name = selector.substring(1);
			String value = null;
			BiPredicate<Tag, String> valueChecker = null;

			// This implementation means tag names containing and comparator strings can't be compared.
			// Hopefully this isn't common.
			for (String comparator : nbtComparators.keySet())
			{
				if (name.contains(comparator))
				{
					valueChecker = nbtComparators.get(comparator);
					String[] components = name.split(comparator);
					name = components[0];
					if (components.length > 1)
					{
						value = components[1];
					}
					break;
				}
			}

			// Look for a tag matching the given name and value.
			Tag itemTag = context.tag();

			boolean result = findMatchingSubtag(itemTag, name, value, valueChecker);

			if (!result)
			{
				// If we didn't find any matching subtags, try adding the minecraft namespace to all keys and values that don't have one specified.
				if (!name.contains(":"))
				{
					name = "minecraft:" + name;
				}

				// For the value, there are a few different possible scenarios:
				// 1. The value is just an alphabetical string value, and the namespace can be appended directly.
				// 2. The value represents a compound tag or list tag, and any alphabetical string values in quotes can have the namespace appended.
				if (value != null)
				{
					if (!value.contains(":") && value.matches("^[a-z]+$"))
					{
						value = "minecraft:" + value;
					}
					else if (value.contains("\""))
					{
						// We need to check for the presence of quotes, and if they are present, we need to add the namespace to the value.
						String[] components = value.split("\"");
						for (int i = 0; i < components.length; i++)
						{
							if (i % 2 == 1 && !components[i].contains(":"))
							{
								components[i] = "minecraft:" + components[i];
							}
						}
						value = String.join("\"", components);
					}
				}

				// Try again with the new values.
				result = findMatchingSubtag(itemTag, name, value, valueChecker);
			}

			return result;
		}

		return false;
	}

	/**
	 * Retrieves the first inner tag with the given key, or null if there is no match.
	 */
	private static boolean findMatchingSubtag(Tag tag, String key, String value, BiPredicate<Tag, String> valueChecker)
	{
		if (tag == null)
		{
			return false;
		}

		// If this tag represents a string value, first check if that string can be serialized into a real tag.
		// The raw value, not toString() (which quotes it, so it never parsed); and only a string starting with "{" can
		// hold a compound, so any other is not parsed just to throw.
		if (tag instanceof StringTag stringTag && stringTag.value().stripLeading().startsWith("{"))
		{
			try
			{
				tag = TagParser.parseCompoundFully(stringTag.value());
			}
			catch (Exception e)
			{
				// Nope!  Keep going.
			}
		}

		if (tag.getId() == Tag.TAG_COMPOUND)
		{
			CompoundTag compoundTag = (CompoundTag)tag;

			if (compoundTag.contains(key))
			{
				// Just checking presence.
				if (value == null && valueChecker == null)
				{
					return true;
				}
				// Otherwise, we will use the provided comparator.
				else
				{
					return valueChecker.test(compoundTag.get(key), value);
				}
			}
			else
			{
				for (String innerKey : compoundTag.keySet())
				{
					Tag innerTag = compoundTag.get(innerKey);
					if (innerTag instanceof ListTag || innerTag instanceof CompoundTag)
					{
						if (findMatchingSubtag(compoundTag.get(innerKey), key, value, valueChecker))
						{
							return true;
						}
					}
					else if (innerTag instanceof StringTag)
					{
						// The check above parses the string, if it holds a tag. (This used to serialize and parse the
						// whole parent compound for every string in it, and throw the result away.)
						if (findMatchingSubtag(innerTag, key, value, valueChecker))
						{
							return true;
						}
					}
				}
				return false;
			}
		}
		else if (tag.getId() == Tag.TAG_LIST)
		{
			ListTag listTag = (ListTag)tag;
			for (Tag innerTag : listTag)
			{
				if (innerTag.getId() == Tag.TAG_LIST || innerTag.getId() == Tag.TAG_COMPOUND)
				{
					if (findMatchingSubtag(innerTag, key, value, valueChecker))
					{
						return true;
					}
				}
			}
		}
		return false;
	}
}