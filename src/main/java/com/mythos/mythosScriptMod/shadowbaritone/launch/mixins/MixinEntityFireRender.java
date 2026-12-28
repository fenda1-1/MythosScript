package com.mythos.mythosScriptMod.shadowbaritone.launch.mixins;

import com.mythos.mythosScriptMod.otherfeatures.handler.render.RenderFeatureManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Render.class)
public class MixinEntityFireRender {
    @Inject(method = "renderEntityOnFire", at = @At("HEAD"), cancellable = true, require = 1)
    private void mythos$hideEntityFire(Entity entity, double x, double y, double z, float partialTicks, CallbackInfo ci) {
        if (RenderFeatureManager.shouldHideVisualEffects()) ci.cancel();
    }
}
