package com.bmt.kaleidoscope_end.item;

import com.bmt.kaleidoscope_end.init.KEDataComponents;
import com.bmt.kaleidoscope_end.init.KEEffects;
import com.github.ysbbbbbb.kaleidoscopecookery.blockentity.decoration.FruitBasketBlockEntity;
import com.github.ysbbbbbb.kaleidoscopecookery.init.ModDataComponents;
import com.github.ysbbbbbb.kaleidoscopecookery.inventory.itemhandler.FruitBasketHandler;
import com.github.ysbbbbbb.kaleidoscopecookery.inventory.tooltip.ItemContainerTooltip;
import com.github.ysbbbbbb.kaleidoscopecookery.item.TransmutationLunchBagItem;
import com.github.ysbbbbbb.kaleidoscopecookery.util.ItemUtils;
import com.github.ysbbbbbb.kaleidoscopecookery.util.neo.ItemStackHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public class VoidLunchBagItem extends TransmutationLunchBagItem {
    private static final float KEEP_FOOD_CHANCE = 0.25F;
    private static final float SECONDS_PER_NUTRITION = 0.2F;
    private static final float SECONDS_PER_SATURATION = 0.3F;
    private static final int MAX_TOOLTIP_STACKS = 64;

    public VoidLunchBagItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    private static List<ItemStack> storedContents(ItemStack bag) {
        List<ItemStack> contents = bag.get(KEDataComponents.VOID_LUNCH_BAG_CONTENTS);
        if (contents != null) {
            return contents;
        }
        // Smithing copies the source bag's components. Existing void bags also used this component.
        ItemContainer legacy = bag.get(ModDataComponents.TRANSMUTATION_LUNCH_BAG_ITEMS);
        return legacy == null ? List.of() : legacy.items().getStacks();
    }

    public static boolean hasContents(ItemStack bag) {
        return storedContents(bag).stream().anyMatch(stack -> !stack.isEmpty());
    }

    public static List<ItemStack> readContents(ItemStack bag) {
        List<ItemStack> contents = new ArrayList<>();
        for (ItemStack stack : storedContents(bag)) {
            if (!stack.isEmpty()) {
                contents.add(stack.copy());
            }
        }
        return contents;
    }

    public static void writeContents(ItemStack bag, List<ItemStack> contents) {
        List<ItemStack> stored = contents.stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
        if (stored.isEmpty()) {
            bag.remove(KEDataComponents.VOID_LUNCH_BAG_CONTENTS);
        } else {
            bag.set(KEDataComponents.VOID_LUNCH_BAG_CONTENTS, stored);
        }
        bag.remove(ModDataComponents.TRANSMUTATION_LUNCH_BAG_ITEMS);
    }

    private static boolean canStore(ItemStack stack) {
        return !(stack.getItem() instanceof TransmutationLunchBagItem) && canAdd(stack);
    }

    private static void insertContents(List<ItemStack> contents, ItemStack stack) {
        int remaining = stack.getCount();
        int maxStackSize = stack.getMaxStackSize();
        for (ItemStack existing : contents) {
            if (remaining == 0) {
                return;
            }
            if (ItemStack.isSameItemSameComponents(existing, stack)) {
                int moved = Math.min(remaining, Math.max(0, maxStackSize - existing.getCount()));
                existing.grow(moved);
                remaining -= moved;
            }
        }
        while (remaining > 0) {
            int count = Math.min(maxStackSize, remaining);
            contents.add(stack.copyWithCount(count));
            remaining -= count;
        }
    }

    private static boolean canConsume(LivingEntity entity, ItemStack stack) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        return consumable != null && (stack.is(Items.POTION)
                || (stack.has(DataComponents.FOOD) && !(stack.getItem() instanceof TransmutationLunchBagItem)))
                && consumable.canConsume(entity, stack);
    }

    private static void consumeOne(ItemStack stored, Level level, LivingEntity entity, boolean food) {
        boolean consume = !entity.hasInfiniteMaterials() && (!food || entity.getRandom().nextFloat() >= KEEP_FOOD_CHANCE);
        ItemStack serving = stored.copyWithCount(1);
        ItemStack container = ItemUtils.getContainerStack(serving);
        ItemStack result = serving.finishUsingItem(level, entity);
        if (consume) {
            stored.shrink(1);
            ItemUtils.getItemToLivingEntity(entity, result.isEmpty() ? container : result);
        }
    }

    private static void addVoidErosion(LivingEntity entity, FoodProperties food) {
        int ticks = Math.round(20 * (food.nutrition() * SECONDS_PER_NUTRITION + food.saturation() * SECONDS_PER_SATURATION));
        MobEffectInstance current = entity.getEffect(KEEffects.VOID_EROSION);
        if (ticks <= 0 || (current != null && current.isInfiniteDuration())) {
            return;
        }
        int remaining = current == null ? 0 : current.getDuration();
        int duration = (int) Math.min(Integer.MAX_VALUE, (long) ticks + remaining);
        int amplifier = current == null ? 0 : current.getAmplifier();
        entity.addEffect(new MobEffectInstance(KEEffects.VOID_EROSION, duration, amplifier));
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null || !(level.getBlockEntity(context.getClickedPos()) instanceof FruitBasketBlockEntity basket)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        ItemStack bag = context.getItemInHand();
        List<ItemStack> contents = readContents(bag);
        ItemStackHandler slots = new ItemStackHandler(basket.getItems());
        if (!contents.isEmpty() && basket.getItems().stream().allMatch(ItemStack::isEmpty)) {
            for (ItemStack stack : contents) {
                if (FruitBasketHandler.canStore(stack.getItem())) {
                    ItemStack remaining = ItemUtils.insertItemStacked(slots, stack.copy(), false);
                    stack.setCount(remaining.getCount());
                }
            }
            playRemoveOneSound(player);
        } else {
            for (int i = 0; i < slots.getSlots(); i++) {
                ItemStack stack = slots.getStackInSlot(i);
                if (canStore(stack)) {
                    insertContents(contents, stack);
                    slots.setStackInSlot(i, ItemStack.EMPTY);
                }
            }
            playDropContentsSound(player);
        }
        writeContents(bag, contents);
        basket.refresh();
        return InteractionResult.CONSUME;
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level level, Player player, @NonNull InteractionHand hand) {
        for (ItemStack stack : storedContents(player.getItemInHand(hand))) {
            if (canConsume(player, stack)) {
                player.startUsingItem(hand);
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.FAIL;
    }

    @Override
    public @NonNull ItemStack finishUsingItem(@NonNull ItemStack bag, Level level, @NonNull LivingEntity entity) {
        if (level.isClientSide()) {
            return bag;
        }
        List<ItemStack> contents = readContents(bag);
        boolean consumed = false;
        eat:
        for (ItemStack stack : contents) {
            if (!canConsume(entity, stack)) {
                continue;
            }
            FoodProperties food = stack.get(DataComponents.FOOD);
            consumed = true;
            if (food == null) {
                consumeOne(stack, level, entity, false);
                break;
            }
            do {
                consumeOne(stack, level, entity, true);
                addVoidErosion(entity, food);
                if (food.nutrition() == 0 || !(entity instanceof Player player) || !player.getFoodData().needsFood()) {
                    break eat;
                }
            } while (!stack.isEmpty());
        }
        if (consumed) {
            writeContents(bag, contents);
        }
        return bag;
    }

    @Override
    public @NonNull ItemUseAnimation getUseAnimation(@NonNull ItemStack stack) {
        for (ItemStack stored : storedContents(stack)) {
            if (stored.is(Items.POTION)) {
                return ItemUseAnimation.DRINK;
            }
            if (stored.has(DataComponents.FOOD) && stored.has(DataComponents.CONSUMABLE)) {
                return ItemUseAnimation.EAT;
            }
        }
        return ItemUseAnimation.NONE;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack bag, @NonNull Slot slot, @NonNull ClickAction action, @NonNull Player player) {
        if (bag.getCount() != 1 || action != ClickAction.SECONDARY) {
            return false;
        }
        ItemStack clicked = slot.getItem();
        List<ItemStack> contents = readContents(bag);
        if (clicked.isEmpty() && !contents.isEmpty()) {
            ItemStack taken = contents.getFirst();
            ItemStack remaining = slot.safeInsert(taken);
            contents.set(0, remaining);
            writeContents(bag, contents);
            playRemoveOneSound(player);
        } else if (canStore(clicked)) {
            ItemStack taken = slot.safeTake(clicked.getCount(), clicked.getCount(), player);
            if (!taken.isEmpty()) {
                insertContents(contents, taken);
                writeContents(bag, contents);
                playInsertSound(player);
            }
        }
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack bag, @NonNull ItemStack other, @NonNull Slot slot,
                                            @NonNull ClickAction action, @NonNull Player player, @NonNull SlotAccess access) {
        if (bag.getCount() != 1 || action != ClickAction.SECONDARY || !slot.allowModification(player)) {
            return false;
        }
        List<ItemStack> contents = readContents(bag);
        if (other.isEmpty() && !contents.isEmpty()) {
            if (access.set(contents.getFirst())) {
                contents.removeFirst();
                writeContents(bag, contents);
                playRemoveOneSound(player);
            }
        } else if (canStore(other)) {
            insertContents(contents, other);
            other.setCount(0);
            writeContents(bag, contents);
            playInsertSound(player);
        }
        return true;
    }

    @Override
    public @NonNull Optional<TooltipComponent> getTooltipImage(@NonNull ItemStack stack) {
        List<ItemStack> shown = storedContents(stack).stream().filter(stored -> !stored.isEmpty()).limit(MAX_TOOLTIP_STACKS).toList();
        if (shown.isEmpty()) {
            return Optional.empty();
        }
        ItemStackHandler handler = new ItemStackHandler(shown.size());
        for (int i = 0; i < shown.size(); i++) {
            handler.setStackInSlot(i, shown.get(i).copy());
        }
        return Optional.of(new ItemContainerTooltip(handler));
    }

    @Override
    public void appendHoverText(@NonNull ItemStack stack, @NonNull TooltipContext context, @NonNull TooltipDisplay display,
                                @NonNull Consumer<Component> tooltip, @NonNull TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.kaleidoscope_end.void_lunch_bag.line1").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.kaleidoscope_end.void_lunch_bag.line2").withStyle(ChatFormatting.GRAY));
    }

    private static void playRemoveOneSound(Player player) {
        player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
    }

    private static void playInsertSound(Player player) {
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
    }
}
