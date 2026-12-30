package com.bmt.kaleidoscope_end;

import com.bmt.kaleidoscope_end.client.DragonEggShellBlockEntityRenderer;
import com.bmt.kaleidoscope_end.event.KELeftClickEvent.EmptyVoidLunchBag;
import com.bmt.kaleidoscope_end.init.KEBlockEntities;
import com.bmt.kaleidoscope_end.item.VoidLunchBagItem;
import com.github.ysbbbbbb.kaleidoscopecookery.api.event.PlayerLeftClickEvent;
import com.github.ysbbbbbb.kaleidoscopecookery.util.event.IKCEvent;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Objects;

@Environment(EnvType.CLIENT)
public final class KaleidoscopeEndClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        register(DragonEggShellBlockEntityRenderer::new);
        IKCEvent.CALLBACK.register(event -> {
            if (event instanceof PlayerLeftClickEvent click && click.hand() == InteractionHand.MAIN_HAND
                    && click.player() != null && click.player().isSecondaryUseActive()) {
                var bag = click.player().getMainHandItem();
                if (bag.getItem() instanceof VoidLunchBagItem && VoidLunchBagItem.hasContents(bag)
                        && ClientPlayNetworking.canSend(EmptyVoidLunchBag.TYPE)) {
                    ClientPlayNetworking.send(EmptyVoidLunchBag.INSTANCE);
                }
            }
        });
    }

    @SuppressWarnings("NullableProblems")
    private static <T extends BlockEntity, S extends BlockEntityRenderState> void register(final BlockEntityRendererProvider<T, S> renderer) {
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                ResourceKey.create(ClientRegistries.BLOCK_ENTITY_RENDERER, Objects.requireNonNull(
                        BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(KEBlockEntities.DRAGON_EGG_SHELL),
                        () -> "Unregistered block entity type: " + KEBlockEntities.DRAGON_EGG_SHELL)),
                renderer);
    }
}
