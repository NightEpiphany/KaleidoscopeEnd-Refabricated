package com.bmt.kaleidoscope_end.event;

import com.bmt.kaleidoscope_end.KaleidoscopeEnd;
import com.bmt.kaleidoscope_end.item.VoidLunchBagItem;
import com.github.ysbbbbbb.kaleidoscopecookery.util.ItemUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NonNull;

import java.util.List;

public final class KELeftClickEvent {
    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(EmptyVoidLunchBag.TYPE, EmptyVoidLunchBag.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EmptyVoidLunchBag.TYPE, (payload, context) -> emptyBag(context.player()));
    }

    private static void emptyBag(ServerPlayer player) {
        ItemStack bag = player.getMainHandItem();
        if (player.isSpectator() || !player.isSecondaryUseActive() || !(bag.getItem() instanceof VoidLunchBagItem voidBag)) {
            return;
        }
        List<ItemStack> contents = VoidLunchBagItem.readContents(bag);
        if (contents.isEmpty()) {
            return;
        }
        VoidLunchBagItem.writeContents(bag, List.of());
        for (ItemStack stack : contents) {
            ItemUtils.getItemToLivingEntity(player, stack);
        }
        voidBag.playDropContentsSound(player);
    }

    public record EmptyVoidLunchBag() implements CustomPacketPayload {
        public static final EmptyVoidLunchBag INSTANCE = new EmptyVoidLunchBag();
        public static final Type<EmptyVoidLunchBag> TYPE = new Type<>(KaleidoscopeEnd.id("empty_void_lunch_bag"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EmptyVoidLunchBag> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public @NonNull Type<EmptyVoidLunchBag> type() {
            return TYPE;
        }
    }
}
