package com.bmt.kaleidoscope_end.item;

import com.bmt.kaleidoscope_end.init.KEEffects;
import com.bmt.kaleidoscope_end.init.KEItem;
import com.github.ysbbbbbb.kaleidoscopecookery.item.TransmutationLunchBagItem;
import com.github.ysbbbbbb.kaleidoscopecookery.util.neo.ItemStackHandler;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class ItemGameTests {
    @GameTest
    public void sickleSweepsVegetationAndConnectedCrops(GameTestHelper helper) {
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        CropBlock carrots = (CropBlock) Blocks.CARROTS;
        for (int x = 1; x <= 4; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), Blocks.FARMLAND);
        }
        helper.setBlock(new BlockPos(1, 2, 2), wheat.getStateForAge(wheat.getMaxAge()));
        helper.setBlock(new BlockPos(2, 2, 2), wheat.getStateForAge(3));
        helper.setBlock(new BlockPos(3, 2, 2), carrots.getStateForAge(carrots.getMaxAge()));
        helper.setBlock(new BlockPos(4, 2, 2), wheat.getStateForAge(wheat.getMaxAge()));
        helper.setBlock(new BlockPos(5, 1, 2), Blocks.SOUL_SAND);
        helper.setBlock(new BlockPos(5, 2, 2), Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
        helper.setBlock(new BlockPos(1, 1, 3), Blocks.DIRT);
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.SHORT_GRASS);
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 1, 5), Blocks.FARMLAND);
        helper.setBlock(new BlockPos(4, 2, 5), wheat.getStateForAge(wheat.getMaxAge()));

        ServerPlayer player = makeSurvivalPlayer(helper);
        ItemStack sickle = sweep(helper, player, new BlockPos(1, 1, 2));

        helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, 2, 3));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(1, 2, 1));
        helper.assertBlockState(new BlockPos(1, 2, 2), wheat.getStateForAge(0));
        helper.assertBlockState(new BlockPos(2, 2, 2), wheat.getStateForAge(3));
        helper.assertBlockState(new BlockPos(3, 2, 2), carrots.getStateForAge(0));
        helper.assertBlockState(new BlockPos(4, 2, 2), wheat.getStateForAge(0));
        helper.assertBlockState(new BlockPos(5, 2, 2), Blocks.NETHER_WART.defaultBlockState());
        helper.assertBlockState(new BlockPos(4, 2, 5), wheat.getStateForAge(wheat.getMaxAge()));
        helper.assertTrue(sickle.getDamageValue() == 1, "A sweep should charge the offhand sickle once");
        helper.assertItemEntityPresent(Items.WHEAT, new BlockPos(3, 2, 2), 5);
        helper.succeed();
    }

    @GameTest
    public void sickleGrantsBonusDropsForSingleItemHarvests(GameTestHelper helper) {
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.FARMLAND);
                helper.setBlock(new BlockPos(x, 2, z), wheat.getStateForAge(wheat.getMaxAge()));
            }
        }
        ServerPlayer player = makeSurvivalPlayer(helper);
        helper.getLevel().getRandom().setSeed(90);
        sweep(helper, player, new BlockPos(1, 1, 1));

        var area = new AABB(helper.absolutePos(new BlockPos(0, 2, 0))).expandTowards(7, 1, 7);
        int harvested = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area,
                entity -> entity.getItem().is(Items.WHEAT)).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
        helper.assertTrue(harvested >= 68 && harvested <= 94,
                "64 mature wheat should yield about 80 wheat with the bonus, got " + harvested);
        helper.succeed();
    }

    @GameTest
    public void lunchBagKeepsMoreThanTwentyFourStacksAfterSavingAndSyncing(GameTestHelper helper) {
        ServerPlayer player = makeSurvivalPlayer(helper);
        ItemStack bag = new ItemStack(KEItem.VOID_LUNCH_BAG);
        ItemStackHandler oldContents = new ItemStackHandler(24);
        oldContents.setStackInSlot(0, new ItemStack(Items.BAKED_POTATO));
        TransmutationLunchBagItem.setItems(bag, oldContents);

        SimpleContainer inventory = new SimpleContainer(1);
        Slot slot = new Slot(inventory, 0, 0, 0, Slot.Section.CONTAINER);
        for (int i = 0; i < 80; i++) {
            inventory.setItem(0, new ItemStack(Items.APPLE, 64));
            bag.getItem().overrideStackedOnOther(bag, slot, ClickAction.SECONDARY, player);
        }
        var registry = helper.getLevel().registryAccess();
        var ops = registry.createSerializationContext(NbtOps.INSTANCE);
        var saved = ItemStack.CODEC.encodeStart(ops, bag).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registry);
        try {
            ItemStack.STREAM_CODEC.encode(buffer, loaded);
            ItemStack received = ItemStack.STREAM_CODEC.decode(buffer);
            var contents = VoidLunchBagItem.readContents(received);
            helper.assertTrue(contents.size() == 81, "Disk and network codecs should keep every stack");
            helper.assertTrue(contents.getFirst().is(Items.BAKED_POTATO), "The upgraded bag should keep its original food");
            helper.assertTrue(contents.stream().filter(stack -> stack.is(Items.APPLE)).mapToInt(ItemStack::getCount).sum() == 80 * 64,
                    "All inserted apples should survive the round trip");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    @GameTest
    public void eatingFromLunchBagCanKeepFoodWithoutCreatingAnExtraBowl(GameTestHelper helper) {
        ServerPlayer player = makeSurvivalPlayer(helper);
        ItemStack bag = new ItemStack(KEItem.VOID_LUNCH_BAG);
        VoidLunchBagItem.writeContents(bag, List.of(new ItemStack(Items.MUSHROOM_STEW), new ItemStack(Items.APPLE)));
        player.setItemInHand(InteractionHand.MAIN_HAND, bag);
        player.getFoodData().setFoodLevel(19);
        player.getRandom().setSeed(4096);

        bag.finishUsingItem(helper.getLevel(), player);

        helper.assertTrue(player.getFoodData().getFoodLevel() == 20, "Kept food should still feed the player");
        helper.assertTrue(VoidLunchBagItem.readContents(bag).size() == 2, "A roll below 25% should keep the stew");
        helper.assertTrue(player.getInventory().countItem(Items.BOWL) == 0, "Kept stew should not create an empty bowl");
        var effect = player.getEffect(KEEffects.VOID_EROSION);
        helper.assertTrue(effect != null && effect.getDuration() > 20, "Eating should grant Void Erosion");
        int firstDuration = effect.getDuration();

        player.getFoodData().setFoodLevel(19);
        player.getRandom().setSeed(0);
        bag.finishUsingItem(helper.getLevel(), player);

        var remaining = VoidLunchBagItem.readContents(bag);
        helper.assertTrue(remaining.size() == 1 && remaining.getFirst().is(Items.APPLE), "Eating should stop when the player is full");
        helper.assertTrue(player.getInventory().countItem(Items.BOWL) == 1, "Consumed stew should leave one empty bowl");
        helper.assertTrue(player.getEffect(KEEffects.VOID_EROSION).getDuration() > firstDuration,
                "Eating again should extend Void Erosion");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    private static ServerPlayer makeSurvivalPlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static ItemStack sweep(GameTestHelper helper, ServerPlayer player, BlockPos target) {
        ItemStack sickle = new ItemStack(KEItem.DRAGON_TOOTH_SICKLE);
        player.setItemInHand(InteractionHand.OFF_HAND, sickle);
        BlockPos clicked = helper.absolutePos(target);
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
        KEItem.DRAGON_TOOTH_SICKLE.useOn(new UseOnContext(player, InteractionHand.OFF_HAND, hit));
        return sickle;
    }
}
