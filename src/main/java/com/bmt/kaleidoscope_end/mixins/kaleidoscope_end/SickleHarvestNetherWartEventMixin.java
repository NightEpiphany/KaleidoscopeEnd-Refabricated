package com.bmt.kaleidoscope_end.mixins.kaleidoscope_end;

import com.bmt.kaleidoscope_end.item.DragonToothSickleItem;
import com.github.ysbbbbbb.kaleidoscopecookery.api.event.SickleHarvestEvent;
import com.github.ysbbbbbb.kaleidoscopecookery.event.SickleHarvestNetherWartEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SickleHarvestNetherWartEvent.class, remap = false)
public abstract class SickleHarvestNetherWartEventMixin {
    @Inject(method = "onSickleHarvest", at = @At("HEAD"), cancellable = true)
    private static void kaleidoscope_end$deferDragonToothSickleHarvest(SickleHarvestEvent event, CallbackInfo ci) {
        if (event.getSickle().getItem() instanceof DragonToothSickleItem) {
            ci.cancel();
        }
    }
}
