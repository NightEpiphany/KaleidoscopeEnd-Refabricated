package com.bmt.kaleidoscope_end.init;

import com.bmt.kaleidoscope_end.KaleidoscopeEnd;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class KEDataComponents {

    public static final DataComponentType<List<ItemStack>> VOID_LUNCH_BAG_CONTENTS =
            Registry.register(
                    BuiltInRegistries.DATA_COMPONENT_TYPE,
                    KaleidoscopeEnd.id("void_lunch_bag_contents"),
                    DataComponentType.<List<ItemStack>>builder()
                            .persistent(ItemStack.OPTIONAL_CODEC.listOf().xmap(List::copyOf, contents -> contents))
                            .networkSynchronized(ItemStack.OPTIONAL_LIST_STREAM_CODEC)
                            .build()
            );

    public static void init() {
    }
}
