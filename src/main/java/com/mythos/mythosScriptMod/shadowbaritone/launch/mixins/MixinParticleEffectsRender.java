package com.mythos.mythosScriptMod.shadowbaritone.launch.mixins;

import com.mythos.mythosScriptMod.otherfeatures.handler.render.RenderFeatureManager;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
public class MixinParticleEffectsRender {
    // Do not discard packets, particle creation, or updates; skip only both draw passes.
    @Inject(method = {"renderParticles", "renderLitParticles"}, at = @At("HEAD"), cancellable = true, require = 2)
    private void mythos$hideParticles(Entity camera, float partialTicks, CallbackInfo ci) {
        if (RenderFeatureManager.shouldHideVisualEffects()) ci.cancel();
    }
}
