package com.bmt.kaleidoscope_end.mixins.kaleidoscope_end.client;

import com.bmt.kaleidoscope_end.init.KEItem;
import com.bmt.kaleidoscope_end.util.EnchantmentScreenHelper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.components.inventory.EnchantmentOptionButton;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Environment(EnvType.CLIENT)
@Mixin(EnchantmentOptionButton.class)
public abstract class EnchantmentScreenMixin {

    @Final
    @Shadow
    private EnchantmentMenu menu;

    @Final
    @Shadow
    private static Identifier[] ENABLED_LEVEL_SPRITES;

    @Final
    @Shadow
    private static Identifier[] DISABLED_LEVEL_SPRITES;

    @Unique
    private static final Identifier[] CUSTOM_ENABLED_SPRITES = new Identifier[]{
            Identifier.fromNamespaceAndPath("kaleidoscope_end", "container/enchanting_table/level_1"),
            Identifier.fromNamespaceAndPath("kaleidoscope_end", "container/enchanting_table/level_2"),
            Identifier.fromNamespaceAndPath("kaleidoscope_end", "container/enchanting_table/level_3")
    };

    @Unique
    private static final Identifier[] CUSTOM_DISABLED_SPRITES = new Identifier[]{
            Identifier.fromNamespaceAndPath("kaleidoscope_end", "container/enchanting_table/level_1_disabled"),
            Identifier.fromNamespaceAndPath("kaleidoscope_end", "container/enchanting_table/level_2_disabled"),
            Identifier.fromNamespaceAndPath("kaleidoscope_end", "container/enchanting_table/level_3_disabled")
    };

    @ModifyArg(method = "extractContents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"), index = 4)
    private int onDrawString(int color) {
        return EnchantmentScreenHelper.warpColor(color, menu);
    }

    @ModifyArg(method = "extractContents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithWordWrap(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/FormattedText;IIIIZ)I"), index = 5)
    private int onDrawEnchantmentName(int color) {
        return EnchantmentScreenHelper.warpColor(color, menu);
    }

    @ModifyArg(method = "extractContents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"), index = 1)
    private Identifier replaceLevelSprite(Identifier sprite) {
        if (!menu.getSlot(1).getItem().is(KEItem.VOID_CONCH)) {
            return sprite;
        }

        for (int i = 0; i < ENABLED_LEVEL_SPRITES.length; i++) {
            if (sprite.equals(ENABLED_LEVEL_SPRITES[i])) {
                return CUSTOM_ENABLED_SPRITES[i];
            }
        }

        for (int i = 0; i < DISABLED_LEVEL_SPRITES.length; i++) {
            if (sprite.equals(DISABLED_LEVEL_SPRITES[i])) {
                return CUSTOM_DISABLED_SPRITES[i];
            }
        }

        return sprite;
    }
}
