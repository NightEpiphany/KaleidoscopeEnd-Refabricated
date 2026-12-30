package com.bmt.kaleidoscope_end;

import com.bmt.kaleidoscope_end.config.MainConfig;
import com.bmt.kaleidoscope_end.event.ChorusFlowerInteractionHandler;
import com.bmt.kaleidoscope_end.event.KEExtraLootTableDrop;
import com.bmt.kaleidoscope_end.event.KELeftClickEvent;
import com.bmt.kaleidoscope_end.event.KEPlayerEvents;
import com.bmt.kaleidoscope_end.init.*;
import com.bmt.kaleidoscope_end.worldgen.KEWorldgen;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class KaleidoscopeEnd implements ModInitializer {
    public static final String MOD_ID = "kaleidoscope_end";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ConfigRegistry.INSTANCE.register(MOD_ID, ModConfig.Type.LOCAL, MainConfig.SPEC);
        KEEffects.registerEffects();
        KEFoods.init();
        KEConsumables.init();
        KEBlocks.registerBlocks();
        KEBlockEntities.registerBlockEntities();
        KEDataComponents.init();
        KEItem.registerItems();
        KETeacupRegistry.init();
        KEFoodBiteRegistry.init();
        KECreativeTabs.registerTabs();
        KESoupBases.registerAll();
        ChorusFlowerInteractionHandler.register();
        KEPlayerEvents.register();
        KEExtraLootTableDrop.register();
        KEWorldgen.register();

        KELeftClickEvent.register();
        LOGGER.info("Kaleidoscope End Initialized");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
