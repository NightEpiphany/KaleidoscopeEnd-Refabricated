package com.bmt.kaleidoscope_end.item;

import com.github.ysbbbbbb.kaleidoscopecookery.api.event.SickleHarvestEvent;
import com.github.ysbbbbbb.kaleidoscopecookery.block.crop.RiceCropBlock;
import com.github.ysbbbbbb.kaleidoscopecookery.block.crop.TeaTreeBlock;
import com.github.ysbbbbbb.kaleidoscopecookery.init.ModEnchantments;
import com.github.ysbbbbbb.kaleidoscopecookery.init.tag.TagMod;
import com.github.ysbbbbbb.kaleidoscopecookery.item.SickleItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

public class DragonToothSickleItem extends SickleItem {
    public DragonToothSickleItem(Properties properties) {
        super(properties.durability(3542).fireResistant());
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.PASS;
        }

        ItemStack stack = context.getItemInHand();
        int sweepLevel = Math.clamp(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .get(ModEnchantments.SWEEP)
                .map(enchantment -> EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack)).orElse(0), 0, 3);
        int radius = 2 + sweepLevel;
        BlockPos center = context.getClickedPos();
        harvestSweep(level, center, radius, player, stack);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, player.getSoundSource(), 1.0F, 1.0F);
        double x = -Mth.sin(player.getYRot() * Mth.DEG_TO_RAD);
        double z = Mth.cos(player.getYRot() * Mth.DEG_TO_RAD);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX() + x, player.getY(0.5), player.getZ() + z,
                0, x, 0.0, z, 0.0);

        player.getCooldowns().addCooldown(stack, 10);
        EquipmentSlot slot = context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        stack.hurtAndBreak(1 << sweepLevel, player, slot);
        return InteractionResult.SUCCESS;
    }

    private static void harvestSweep(ServerLevel level, BlockPos center, int radius, ServerPlayer player, ItemStack stack) {
        Deque<BlockPos> pending = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, 0, -radius), center.offset(radius, 1, radius))) {
            pending.addLast(pos.immutable());
        }

        while (!pending.isEmpty()) {
            BlockPos pos = pending.removeFirst();
            if (!visited.add(pos) || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)
                    || player.blockActionRestricted(level, pos, player.gameMode())) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(TagMod.SICKLE_HARVEST_BLACKLIST)) {
                continue;
            }

            Block block = state.getBlock();
            if (block instanceof RiceCropBlock) {
                int height = state.getValue(RiceCropBlock.LOCATION);
                if (height > 0) {
                    BlockPos root = pos.below(height);
                    if (level.getBlockState(root).is(block)) {
                        pending.addFirst(root);
                    }
                    continue;
                }
            }

            SickleHarvestEvent event = new SickleHarvestEvent(player, stack, pos, state);
            event.post();
            if (event.isCanceled()) {
                continue;
            }

            if (isCrop(block)) {
                queueNeighboringCrops(level, pos, pending, visited);
                BlockState replanted = getReplantedState(state);
                if (replanted != null) {
                    harvestCrop(level, pos, state, replanted, player);
                }
            } else if (block instanceof VegetationBlock) {
                level.destroyBlock(pos, !player.preventsBlockDrops(), player);
            }
        }
    }

    private static boolean isCrop(Block block) {
        return block instanceof CropBlock || block instanceof TeaTreeBlock || block instanceof NetherWartBlock;
    }

    private static void queueNeighboringCrops(ServerLevel level, BlockPos pos, Deque<BlockPos> pending, Set<BlockPos> visited) {
        for (BlockPos neighbor : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (!visited.contains(neighbor) && level.hasChunkAt(neighbor) && isCrop(level.getBlockState(neighbor).getBlock())) {
                pending.addLast(neighbor.immutable());
            }
        }
    }

    private static @Nullable BlockState getReplantedState(BlockState state) {
        BlockState replanted = switch (state.getBlock()) {
            case CropBlock crop when crop.isMaxAge(state) -> crop.getStateForAge(0);
            case TeaTreeBlock tea when tea.isMaxAge(state) -> tea.getStateForAge(0);
            case NetherWartBlock wart when state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE ->
                    wart.defaultBlockState();
            default -> null;
        };
        if (replanted != null && replanted.hasProperty(BlockStateProperties.WATERLOGGED)) {
            return replanted.setValue(BlockStateProperties.WATERLOGGED, state.getValue(BlockStateProperties.WATERLOGGED));
        }
        return replanted;
    }

    private static void harvestCrop(ServerLevel level, BlockPos pos, BlockState state, BlockState replanted, ServerPlayer player) {
        var blockEntity = level.getBlockEntity(pos);
        if (!level.setBlock(pos, replanted, Block.UPDATE_ALL)) {
            return;
        }
        level.levelEvent(null, LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        if (player.preventsBlockDrops()) {
            return;
        }

        player.awardStat(Stats.BLOCK_MINED.get(state.getBlock()));
        player.causeFoodExhaustion(0.005F);
        for (ItemStack drop : Block.getDrops(state, level, pos, blockEntity, player, ItemStack.EMPTY)) {
            int count = drop.getCount();
            int extra = count / 4;
            // Randomly round the fractional bonus so even a single-item drop gains 25% on average.
            if (level.getRandom().nextInt(4) < count % 4) {
                extra++;
            }
            Block.popResource(level, pos, drop);
            if (extra > 0) {
                Block.popResource(level, pos, drop.copyWithCount(extra));
            }
        }
        state.spawnAfterBreak(level, pos, ItemStack.EMPTY, true, player);
    }

    @Override
    public void appendHoverText(@NonNull ItemStack stack, @NonNull TooltipContext tooltip, @NonNull TooltipDisplay tooltipDisplay,
                                @NonNull Consumer<Component> consumer, @NonNull TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, tooltip, tooltipDisplay, consumer, tooltipFlag);
        consumer.accept(Component.translatable("tooltip.kaleidoscope_end.dragon_tooth_sickle").withStyle(ChatFormatting.GRAY));
    }
}
