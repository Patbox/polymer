package eu.pb4.polymer.core.api.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import eu.pb4.polymer.common.api.PolymerCommonUtils;
import eu.pb4.polymer.common.impl.CommonImpl;
import eu.pb4.polymer.common.impl.EventImplUtils;
import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import eu.pb4.polymer.core.api.entity.PolymerEntityUtils;
import eu.pb4.polymer.core.api.other.PolymerComponent;
import eu.pb4.polymer.core.api.utils.PolymerSyncedObject;
import eu.pb4.polymer.core.api.utils.PolymerUtils;
import eu.pb4.polymer.core.impl.PolymerImpl;
import eu.pb4.polymer.core.impl.TransformingComponent;
import eu.pb4.polymer.core.impl.other.PacketTooltipContext;
import eu.pb4.polymer.core.mixin.CustomDataAccessor;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceSet;
import it.unimi.dsi.fastutil.objects.ReferenceSortedSets;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.UnmodifiableView;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.BiPredicate;

/**
 * General utility methods used for handling polymer items
 */
public final class PolymerItemUtils {
    public static final String POLYMER_STACK = "$polymer:stack";
    public static final String POLYMER_COUNTED = "$polymer:counted";
    public static final Style CLEAN_STYLE = Style.EMPTY.withItalic(false).withColor(ChatFormatting.WHITE);
    /**
     * Allows to force rendering of some items as polymer one (for example vanilla ones)
     */
    public static final Event<BiPredicate<ItemInstance, PacketContext>> CONTEXT_ITEM_CHECK = EventImplUtils.createBiPredicateEvent();
    /**
     * Allows to modify how virtual items looks before being sent to client (only if using build in methods!)
     * It can modify virtual version directly, as long as it's returned at the end.
     * You can also return new ItemStack, however please keep previous nbt so other modifications aren't removed if not needed!
     */
    public static final Event<ItemModificationEventHandler> ITEM_MODIFICATION_EVENT = EventFactory.createArrayBacked(ItemModificationEventHandler.class, arr ->
            (original, client, context) -> {
                for (var a : arr) {
                    client = a.modifyItem(original, client, context);
                }
                return client;
            });
    /**
     * Allows to run additional logic, making interactions work correctly server side,
     * emulating or preventing otherwise client dictated behaviour.
     *
     * See {@link PolymerItem#isPolymerItemInteraction(ServerPlayer, InteractionHand, ItemStack, ServerLevel, InteractionResult)}
     */
    public static final Event<PolymerItemInteractionListener> POLYMER_ITEM_INTERACTION_CHECK = EventFactory.createArrayBacked(PolymerItemInteractionListener.class, arr ->
            (player, hand, stack, world, actionResult) -> {
                for (var a : arr) {
                    if (a.isPolymerItemInteraction(player, hand, stack, world, actionResult)) {
                        return true;
                    }
                }
                return false;
            });
    /**
     * Changes sound logic within the item use interaction code to always play sounds to the client.
     *
     * See {@link PolymerItem#isIgnoringItemInteractionPlaySoundExceptedEntity(ServerPlayer, InteractionHand, ItemStack, ServerLevel)}
     */
    public static final Event<PolymerIgnoreSoundExceptionListener> POLYMER_IGNORE_SOUND_EXCEPTED_ENTITY = EventFactory.createArrayBacked(PolymerIgnoreSoundExceptionListener.class, arr ->
            (player, hand, stack, world) -> {
                for (var a : arr) {
                    if (a.isIgnoringItemInteractionPlaySoundExceptedEntity(player, hand, stack, world)) {
                        return true;
                    }
                }
                return false;
            });
    /**
     * Event for extending which items should be considered to be server items (have different data on the client).
     */
    public static final Event<ServerItemPredicate> IS_SERVER_ITEM_EVENT = EventFactory.createArrayBacked(ServerItemPredicate.class, arr ->
            (instance, context) -> {
                for (var a : arr) {
                    if (a.isServerItem(instance, context)) {
                        return true;
                    }
                }
                return false;
            });
    private static final Codec<Identifier> STACK_ID_CODEC = Identifier.CODEC.fieldOf("id").codec();
    private static final Codec<Map<Identifier, Tag>> COMPONENTS_CODEC = Codec.unboundedMap(Identifier.CODEC,
            Codec.PASSTHROUGH.comapFlatMap((dynamic) -> {
                var nbt = dynamic.convert(NbtOps.INSTANCE).getValue();
                return DataResult.success(nbt == dynamic.getValue() ? nbt.copy() : nbt);
            }, (nbt) -> new Dynamic<>(NbtOps.INSTANCE, nbt.copy()))).optionalFieldOf("components", Map.of()).codec();
    private static final IdentityHashMap<Item, List<DataComponentType<?>>> FORCE_SYNCED_COMPONENTS = new IdentityHashMap<>();


    private static final List<DataComponentType<?>> COMPONENTS_TO_COPY = new ArrayList<>(List.of(
            DataComponents.CAN_BREAK,
            DataComponents.CAN_PLACE_ON,
            DataComponents.BLOCK_ENTITY_DATA,
            DataComponents.TRIM,
            DataComponents.TOOL,
            DataComponents.MAX_STACK_SIZE,
            DataComponents.MAP_ID,
            DataComponents.MAP_DECORATIONS,
            DataComponents.MAP_POST_PROCESSING,
            DataComponents.FOOD,
            DataComponents.DAMAGE_RESISTANT,
            DataComponents.FIREWORKS,
            DataComponents.FIREWORK_EXPLOSION,
            DataComponents.DAMAGE,
            DataComponents.MAX_DAMAGE,
            DataComponents.ATTRIBUTE_MODIFIERS,
            DataComponents.BANNER_PATTERNS,
            DataComponents.BASE_COLOR,
            DataComponents.CAN_BREAK,
            DataComponents.CAN_PLACE_ON,
            DataComponents.REPAIR_COST,
            DataComponents.BUNDLE_CONTENTS,
            DataComponents.TOOLTIP_STYLE,
            DataComponents.RARITY,
            DataComponents.LODESTONE_TRACKER,
            DataComponents.ENCHANTMENTS,
            DataComponents.STORED_ENCHANTMENTS,
            DataComponents.POTION_CONTENTS,
            DataComponents.CUSTOM_NAME,
            DataComponents.JUKEBOX_PLAYABLE,
            DataComponents.WRITABLE_BOOK_CONTENT,
            DataComponents.WRITTEN_BOOK_CONTENT,
            DataComponents.CONTAINER,
            DataComponents.ENCHANTABLE,
            DataComponents.USE_COOLDOWN,
            DataComponents.CONSUMABLE,
            DataComponents.EQUIPPABLE,
            DataComponents.GLIDER,
            DataComponents.CUSTOM_MODEL_DATA,
            DataComponents.DYED_COLOR,
            DataComponents.REPAIRABLE,
            DataComponents.BLOCKS_ATTACKS,
            DataComponents.BREAK_SOUND,
            DataComponents.PROVIDES_BANNER_PATTERNS,
            DataComponents.PROVIDES_TRIM_MATERIAL,
            DataComponents.PROVIDES_POTTERY_PATTERN,
            DataComponents.CHARGED_PROJECTILES,
            DataComponents.WEAPON,
            DataComponents.TOOLTIP_DISPLAY,
            DataComponents.KINETIC_WEAPON,
            DataComponents.PIERCING_WEAPON,
            DataComponents.ATTACK_RANGE,
            DataComponents.MINIMUM_ATTACK_CHARGE,
            DataComponents.ATTACK_ANIMATION,
            DataComponents.INTERACT_ANIMATION,
            DataComponents.BLOCK_TRANSFORMER,
            DataComponents.BREWING_FUEL,
            DataComponents.COOKING_FUEL,
            DataComponents.COMPOSTABLE,
            DataComponents.MOB_VISIBILITY,
            DataComponents.VILLAGER_FOOD,
            DataComponents.USE_EFFECTS
    ));
    private static final ReferenceSet<DataComponentType<?>> FORCE_HIDE_TOOLTIP = new ReferenceOpenHashSet<>(List.of(
            DataComponents.UNBREAKABLE,
            DataComponents.ATTRIBUTE_MODIFIERS,
            DataComponents.BLOCK_ENTITY_DATA,
            DataComponents.CAN_BREAK,
            DataComponents.CAN_PLACE_ON
    ));
    private static final ReferenceSet<DataComponentType<?>> IGNORE_TOOLTIP_HIDING = ReferenceSet.of(
            DataComponents.LORE
    );
    private static boolean stonecutterFix = PolymerImpl.FIX_STONECUTER;


    private PolymerItemUtils() {
    }

    /**
     * This method creates a client side ItemStack representation
     *
     * @param itemStack Server side ItemStack
     * @param context   Networking context
     * @return Client side ItemStack
     */
    public static ItemStack getPolymerItemStack(ItemStack itemStack, PacketContext context, HolderLookup.Provider lookup) {
        return getPolymerItemStack(itemStack,
                PolymerUtils.getTooltipType(PolymerCommonUtils.getPlayer(context)), context, lookup);
    }

    /**
     * This method creates a client side ItemStack representation
     *
     * @param itemStack      Server side ItemStack
     * @param tooltipContext Tooltip Context
     * @param context        Player being sent to
     * @return Client side ItemStack
     */
    public static ItemStack getPolymerItemStack(ItemStack itemStack, TooltipFlag tooltipContext, PacketContext context, HolderLookup.Provider lookup) {
        if (getPolymerIdentifier(itemStack) != null) {
            return itemStack;
        } else if (PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, itemStack.getItem()) instanceof PolymerItem item) {
            return item.getPolymerItemStack(itemStack, tooltipContext, context, lookup);
        } else if (isPolymerServerItem(itemStack, context)) {
            return createItemStack(itemStack, tooltipContext, context, lookup);
        }

        if (CONTEXT_ITEM_CHECK.invoker().test(itemStack, context)) {
            return createItemStack(itemStack, tooltipContext, context, lookup);
        }

        return itemStack;
    }

    /**
     * This method gets real ItemStack from Virtual/Client side one
     *
     * @param itemStack Client side ItemStack
     * @return Server side ItemStack
     */
    @Deprecated
    public static ItemStack getRealItemStack(ItemStack itemStack, HolderLookup.Provider lookup) {
        return getRealItemStack(itemStack, PacketContext.get(), lookup);
    }

    /**
     * This method gets real ItemStack from Virtual/Client side one
     *
     * @param clientItemStack Client side ItemStack
     * @return Server side ItemStack
     */
    public static ItemStack getRealItemStack(ItemStack clientItemStack, PacketContext context, HolderLookup.Provider lookup) {
        var custom = clientItemStack.get(DataComponents.CUSTOM_DATA);

        if (custom != null) {
            var val = ((CustomDataAccessor) (Object) custom).polymer$getNbtUnsafe();

            if (!val.contains(POLYMER_STACK)) {
                return clientItemStack;
            }

            try {
                var counted = val.getBooleanOr(POLYMER_COUNTED, false);

                var result = val.read(POLYMER_STACK, ItemStack.CODEC, lookup.createSerializationContext(NbtOps.INSTANCE)).orElseGet(clientItemStack::copy);

                if (!counted) {
                    result.setCount(clientItemStack.getCount());
                }

                // Handle legacy method!
                if (context != null && PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, result.getItem()) instanceof PolymerItem polymerItem) {
                    result = polymerItem.getDecodedItemStack(clientItemStack, result, context, lookup);
                }

                return result;
            } catch (Throwable e) {
                if (PolymerImpl.LOG_MORE_ERRORS) {
                    PolymerImpl.LOGGER.warn("Failed to decode Item Stack!", e);
                }
            }
        }

        return clientItemStack;
    }

    /**
     * Returns stored identifier of Polymer ItemStack. If it's invalid, null is returned instead.
     */
    @Nullable
    public static Identifier getPolymerIdentifier(ItemInstance itemStack) {
        return getPolymerIdentifier(itemStack.get(DataComponents.CUSTOM_DATA));
    }

    public static Identifier getPolymerIdentifier(@Nullable CustomData custom) {
        if (custom != null) {
            var val = ((CustomDataAccessor) (Object) custom).polymer$getNbtUnsafe();
            if (!val.contains(POLYMER_STACK)) {
                return null;
            }
            try {
                return val.read(POLYMER_STACK, STACK_ID_CODEC).orElse(null);
            } catch (Throwable ignored) {

            }
        }

        return null;
    }

    @Nullable
    public static Map<Identifier, Tag> getPolymerComponents(ItemStack stack) {
        return getPolymerComponents(stack.get(DataComponents.CUSTOM_DATA));
    }

    @Nullable
    public static Map<Identifier, Tag> getPolymerComponents(@Nullable CustomData nbtData) {
        if (nbtData == null || getPolymerIdentifier(nbtData) == null) {
            return null;
        }
        var nbt = ((CustomDataAccessor) (Object) nbtData).polymer$getNbtUnsafe();
        if (!nbt.contains(POLYMER_STACK)) {
            return null;
        }

        return nbt.read(POLYMER_STACK, COMPONENTS_CODEC).orElse(Map.of());
    }

    public static void registerOverlay(Item item, PolymerItem polymerItem) {
        PolymerItem.registerOverlay(item, polymerItem);
    }

    public static boolean isPolymerServerItem(ItemStack itemStack) {
        return isPolymerServerItem(itemStack, PacketContext.get());
    }

    public static boolean isPolymerServerItem(ItemInstance itemInstance, @Nullable PacketContext context) {
        if (getPolymerIdentifier(itemInstance) != null) {
            return false;
        }
        if (PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, itemInstance.typeHolder().value()) instanceof PolymerItem) {
            return true;
        }

        var patch = switch (itemInstance) {
            case ItemStack stack -> stack.getComponentsPatch();
            case ItemStackTemplate template -> template.components();
            default -> DataComponentPatch.EMPTY;
        };


        var split = patch.split();

        for (var x : split.added()) {
            if (!PolymerComponent.canSync(x.type(), x.value(), context)) {
                return true;
            } else if (x.value() instanceof TransformingComponent t && t.polymer$requireModification(context)) {
                return true;
            }
        }

        for (var x : split.removed()) {
            if (!PolymerComponent.canSync(x, null, context)) {
                return true;
            }
        }

        if (itemInstance.get(DataComponents.ENCHANTMENTS) != null && itemInstance.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).shows(DataComponents.ATTRIBUTE_MODIFIERS)) {
            for (var ench : itemInstance.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).keySet()) {
                var attributes = ench.value().getEffects(EnchantmentEffectComponents.ATTRIBUTES);
                if (attributes != null) {
                    for (var attr : attributes) {
                        if (PolymerEntityUtils.isPolymerAttribute(attr.attribute())
                                && DefaultAttributes.getSupplier(EntityTypes.PLAYER).hasAttribute(attr.attribute())) {
                            return true;
                        }
                    }
                }
            }
        }

        return CONTEXT_ITEM_CHECK.invoker().test(itemInstance, context);
    }

    /**
     * This method creates full (vanilla like) representation of ItemStack
     *
     * @param itemStack Server side ItemStack
     * @param context   Player seeing it
     * @return Client side ItemStack
     */

    public static ItemStack createItemStack(ItemStack itemStack, PacketContext context, HolderLookup.Provider lookup) {
        return createItemStack(itemStack, PolymerUtils.getTooltipType(PolymerCommonUtils.getPlayer(context)), context, lookup);
    }

    /**
     * This method creates full (vanilla like) representation of ItemStack
     *
     * @param itemStack      Server side ItemStack
     * @param tooltipContext TooltipContext
     * @param context        Player seeing it
     * @return Client side ItemStack
     */
    public static ItemStack createItemStack(ItemStack itemStack, TooltipFlag tooltipContext, PacketContext context, HolderLookup.Provider lookup) {
        Item item = itemStack.getItem();
        Identifier model = null;
        boolean storeCount;
        if (PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, itemStack.getItem()) instanceof PolymerItem virtualItem) {
            var data = PolymerItemUtils.getItemSafely(virtualItem, itemStack, context, lookup);
            item = data.item();
            storeCount = virtualItem.shouldStorePolymerItemStackCount();
            model = data.itemModel != null ? data.itemModel : item.components().get(DataComponents.ITEM_MODEL);
        } else {
            storeCount = false;
            model = itemStack.get(DataComponents.ITEM_MODEL);
        }

        ItemStack out = new ItemStack(item, itemStack.getCount());
        for (var x : out.getComponents().keySet()) {
            if (itemStack.getComponents().get(x) == null) {
                out.set(x, null);
            }
        }

        if (model != null) {
            out.set(DataComponents.ITEM_MODEL, model);
        }

        for (var key : COMPONENTS_TO_COPY) {
            var x = itemStack.get(key);

            if (x instanceof TransformingComponent t) {
                //noinspection unchecked,rawtypes
                out.set((DataComponentType) key, t.polymer$getTransformed(context));
            } else {
                //noinspection unchecked,rawtypes
                out.set((DataComponentType) key, (Object) itemStack.get(key));
            }
        }

        if (PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, itemStack.getItem()) instanceof PolymerItem polymerItem) {
            polymerItem.modifyBasePolymerItemStack(out, itemStack, context, lookup);
        }

        {
            var current = itemStack.get(DataComponents.USE_COOLDOWN);
            if (current == null) {
                out.set(DataComponents.USE_COOLDOWN, new UseCooldown(0.00001f, Optional.of(BuiltInRegistries.ITEM.getKey(itemStack.getItem()))));
            } else if (current.cooldownGroup().isEmpty()) {
                out.set(DataComponents.USE_COOLDOWN, new UseCooldown(current.seconds(), Optional.of(BuiltInRegistries.ITEM.getKey(itemStack.getItem()))));
            }
        }


        out.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, itemStack.hasFoil());


        // Set item name
        {
            var name = itemStack.getItemName();
            out.set(DataComponents.ITEM_NAME, name);

            if (!out.has(DataComponents.CUSTOM_NAME)) {
                if (
                        (item instanceof CompassItem && out.has(DataComponents.LODESTONE_TRACKER))
                                || ((item instanceof PotionItem || item instanceof TippedArrowItem) && out.has(DataComponents.POTION_CONTENTS))
                                || (item instanceof PlayerHeadItem && out.has(DataComponents.PROFILE) && Objects.requireNonNull(out.get(DataComponents.PROFILE)).name().isPresent())

                ) {
                    out.set(DataComponents.CUSTOM_NAME, Component.empty().append(name).setStyle(Style.EMPTY.withItalic(false)));
                }
            }
        }


        try {
            out.set(DataComponents.CUSTOM_DATA, PacketContext.supplyWithoutContext(() -> {
                var nbt = new CompoundTag();

                nbt.store(POLYMER_STACK, ItemStack.CODEC, lookup.createSerializationContext(NbtOps.INSTANCE), itemStack);

                if (storeCount) {
                    nbt.putBoolean(POLYMER_COUNTED, true);
                } else {
                    nbt.getCompoundOrEmpty(POLYMER_STACK).remove("count");
                }

                return CustomData.of(nbt);
            }));
        } catch (Throwable e) {
            var profile = context.get(PacketContext.GAME_PROFILE);
            CommonImpl.LOGGER.error("Failed to encode Polymer item stack data {} for {}", itemStack, profile != null ? profile.name() : "<Unknown>", e);
        }


        var display = out.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);

        for (var x : out.getComponents()) {
            if (!IGNORE_TOOLTIP_HIDING.contains(x.type()) && (x.value() instanceof TooltipProvider || FORCE_HIDE_TOOLTIP.contains(x.type()))) {
                display = display.withHidden(x.type(), true);
            }
        }
        if (out.has(DataComponents.DAMAGE) && !itemStack.has(DataComponents.DAMAGE)) {
            display = display.withHidden(DataComponents.DAMAGE, true);
        }

        display.hiddenComponents().removeIf(PolymerComponent::isPolymerComponent);
        out.set(DataComponents.TOOLTIP_DISPLAY, display);

        try {
            var tooltip = itemStack.getTooltipLines(new PacketTooltipContext(context, lookup), PolymerCommonUtils.getPlayer(context), tooltipContext);
            if (!tooltip.isEmpty()) {
                tooltip.removeFirst();

                if (PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, itemStack.getItem()) instanceof PolymerItem polymerItem) {
                    polymerItem.modifyClientTooltip(tooltip, itemStack, context);
                }
                if (!tooltip.isEmpty()) {
                    var lore = new ArrayList<Component>();
                    for (Component t : tooltip) {
                        lore.add(Component.empty().append(t).setStyle(PolymerItemUtils.CLEAN_STYLE));
                    }
                    out.set(DataComponents.LORE, new ItemLore(lore));
                }
            } else {
                out.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, true, ReferenceSortedSets.emptySet()));
            }
        } catch (Throwable e) {
            if (PolymerImpl.LOG_MORE_ERRORS) {
                PolymerImpl.LOGGER.error("Failed to get tooltip of " + itemStack, e);
            }
        }
        return ITEM_MODIFICATION_EVENT.invoker().modifyItem(itemStack, out, context);
    }

    /**
     * This method is minimal wrapper around {@link PolymerItem#getPolymerItem(ItemStack, PacketContext)} to make sure
     * It gets replaced if it represents other PolymerItem
     *
     * @param item        PolymerItem
     * @param stack       Server side ItemStack
     * @param maxDistance Maximum number of checks for nested virtual blocks
     * @return Client side ItemStack
     */
    public static ItemWithMetadata getItemSafely(PolymerItem item, ItemStack stack, PacketContext context, int maxDistance) {
        return getItemSafely(item, stack, context, maxDistance, context.orElseThrow(PacketContext.REGISTRY_ACCESS));
    }

    /**
     * This method is minimal wrapper around {@link PolymerItem#getPolymerItem(ItemStack, PacketContext)} to make sure
     * It gets replaced if it represents other PolymerItem
     *
     * @param item        PolymerItem
     * @param stack       Server side ItemStack
     * @param maxDistance Maximum number of checks for nested virtual blocks
     * @return Client side ItemStack
     */
    public static ItemWithMetadata getItemSafely(PolymerItem item, ItemStack stack, PacketContext context, int maxDistance, HolderLookup.Provider lookup) {
        Item out = item.getPolymerItem(stack, context);
        PolymerItem lastVirtual = item;

        int req = 0;
        while (PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, out) instanceof PolymerItem newItem && newItem != item && req < maxDistance) {
            out = newItem.getPolymerItem(stack, context);
            lastVirtual = newItem;
            req++;
        }
        return new ItemWithMetadata(out, lastVirtual.getPolymerItemModel(stack, context, lookup));
    }

    /**
     * This method is minimal wrapper around {@link PolymerItem#getPolymerItem(ItemStack, PacketContext)} to make sure
     * It gets replaced if it represents other PolymerItem
     *
     * @param item  PolymerItem
     * @param stack Server side ItemStack
     * @return Client side ItemStack
     */
    public static ItemWithMetadata getItemSafely(PolymerItem item, ItemStack stack, PacketContext context) {
        return getItemSafely(item, stack, context, PolymerBlockUtils.NESTED_DEFAULT_DISTANCE);
    }

    public static ItemWithMetadata getItemSafely(PolymerItem item, ItemStack stack, PacketContext context, HolderLookup.Provider lookup) {
        return getItemSafely(item, stack, context, PolymerBlockUtils.NESTED_DEFAULT_DISTANCE, lookup);
    }

    public static boolean isPolymerItemInteraction(ServerPlayer player, ItemStack stack, InteractionHand hand, ServerLevel world, InteractionResult actionResult) {
        if (PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, stack.getItem()) instanceof PolymerItem polymerItem && polymerItem.isPolymerItemInteraction(player, hand, stack, world, actionResult)) {
            return true;
        }
        return POLYMER_ITEM_INTERACTION_CHECK.invoker().isPolymerItemInteraction(player, hand, stack, world, actionResult);
    }

    public static boolean isIgnoringPlaySoundExceptedEntity(ServerPlayer player, ItemStack stack, InteractionHand hand, ServerLevel world) {
        if (PolymerSyncedObject.getSyncedObject(BuiltInRegistries.ITEM, stack.getItem()) instanceof PolymerItem polymerItem && polymerItem.isIgnoringItemInteractionPlaySoundExceptedEntity(player, hand, stack, world)) {
            return true;
        }
        return POLYMER_IGNORE_SOUND_EXCEPTED_ENTITY.invoker().isIgnoringItemInteractionPlaySoundExceptedEntity(player, hand, stack, world);
    }

    /**
     * This method allows to define Data Component Types, which need to be always synced to clients,
     * even if they have the default value for sent ItemStack.
     * This can be used with combination with Fabric's DefaultItemComponentEvents to synchronize modified components values to clients without the mod.
     *
     * @param item item this effect should apply to
     * @param types Component types that need to be always synced to client
     */
    public static void syncDefaultComponent(Item item, DataComponentType<?>... types) {
        var list = FORCE_SYNCED_COMPONENTS.computeIfAbsent(item, (i) -> new ReferenceArrayList<>());
        for (var type : types) {
            if (!list.contains(type)) {
                list.add(type);
            }
        }
    }


    public static boolean isStonecutterFixEnabled() {
        return stonecutterFix;
    }

    public static void enableStonecutterFix() {
        stonecutterFix = true;
    }

    @UnmodifiableView
    public static List<DataComponentType<?>> getSyncedDefaultComponents(Item item) {
        return FORCE_SYNCED_COMPONENTS.getOrDefault(item, List.of());
    }

    public static boolean isServerItem(ItemInstance stack, PacketContext context) {
        if (isPolymerServerItem(stack, context)) {
            return true;
        }

        var container = stack.get(DataComponents.CONTAINER);
        if (container != null) {
            for (var inner : container.nonEmptyItems()) {
                if (isServerItem(inner, context)) {
                    return true;
                }
            }
        }

        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            for (var inner : bundle.items()) {
                if (isServerItem(inner, context)) {
                    return true;
                }
            }
        }

        var remainder = stack.get(DataComponents.USE_REMAINDER);
        if (remainder != null) {
            if (isServerItem(remainder.convertInto(), context)) {
                return true;
            }
        }

        var projectile = stack.get(DataComponents.CHARGED_PROJECTILES);
        if (projectile != null) {
            for (var inner : projectile.items()) {
                if (isServerItem(inner, context)) {
                    return true;
                }
            }
        }

        return IS_SERVER_ITEM_EVENT.invoker().isServerItem(stack, context);
    }

    /**
     * Makes polymer copy specified component into polymer-created client side Item Stacks.
     * Should be used only for compatibility with non-polymer mods!
     */
    public static void addCopiedComponent(DataComponentType<?> componentType) {
        COMPONENTS_TO_COPY.add(componentType);
    }

    /**
     * Makes polymer forcefully hide component within polymer-created client side Item Stacks.
     * Should be used only for compatibility with non-polymer mods!
     */
    public static void forceHideComponentTooltip(DataComponentType<?> componentType) {
        FORCE_HIDE_TOOLTIP.add(componentType);
    }

    @FunctionalInterface
    public interface ItemModificationEventHandler {
        ItemStack modifyItem(ItemStack original, ItemStack client, PacketContext context);
    }

    @FunctionalInterface
    public interface PolymerItemInteractionListener {
        boolean isPolymerItemInteraction(ServerPlayer player, InteractionHand hand, ItemStack stack, ServerLevel world, InteractionResult actionResult);
    }

    @FunctionalInterface
    public interface PolymerIgnoreSoundExceptionListener {
        boolean isIgnoringItemInteractionPlaySoundExceptedEntity(ServerPlayer player, InteractionHand hand, ItemStack stack, ServerLevel world);
    }

    @FunctionalInterface
    public interface ServerItemPredicate {
        boolean isServerItem(ItemInstance instance, PacketContext context);
    }

    public record ItemWithMetadata(Item item, @Nullable Identifier itemModel) {
    }
}
