package com.mythos.mythosScriptMod.shadowbaritone.launch.mixins;

import com.mythos.mythosScriptMod.otherfeatures.handler.render.RenderFeatureManager;
import net.minecraft.client.renderer.entity.RenderLightningBolt;
import net.minecraft.entity.effect.EntityLightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderLightningBolt.class)
public class MixinLightningBoltRender {
    @Inject(method = "doRender(Lnet/minecraft/entity/effect/EntityLightningBolt;DDDFF)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void mythos$hideLightning(EntityLightningBolt bolt, double x, double y, double z,
                                     float entityYaw, float partialTicks, CallbackInfo ci) {
        if (RenderFeatureManager.shouldHideVisualEffects()) ci.cancel();
    }
}
