package com.mythos.mythosScriptMod.shadowbaritone.launch.mixins;

import com.mythos.mythosScriptMod.otherfeatures.handler.render.RenderFeatureManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderLivingBase.class)
public class MixinLivingHurtTint {
    // Preserve actual timers, death animation, and unrelated renderer color multipliers.
    @Redirect(method = "setBrightness", at = @At(value = "FIELD",
            target = "Lnet/minecraft/entity/EntityLivingBase;hurtTime:I"), require = 0)
    private int mythos$maskHurtTint(EntityLivingBase entity) {
        return RenderFeatureManager.shouldHideVisualEffects() ? 0 : entity.hurtTime;
    }

    @Redirect(method = "setBrightness", at = @At(value = "FIELD",
            target = "Lnet/minecraft/entity/EntityLivingBase;deathTime:I"), require = 0)
    private int mythos$maskDeathTint(EntityLivingBase entity) {
        return RenderFeatureManager.shouldHideVisualEffects() ? 0 : entity.deathTime;
    }
}
