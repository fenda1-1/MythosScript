/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Baritone is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Baritone.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.mythos.mythosScriptMod.shadowbaritone.launch.mixins;

import com.mythos.mythosScriptMod.otherfeatures.handler.render.RenderFeatureManager;
import com.mythos.mythosScriptMod.otherfeatures.handler.movement.FreecamFeatureHandler;
import com.mythos.mythosScriptMod.shadowbaritone.api.BaritoneAPI;
import com.mythos.mythosScriptMod.shadowbaritone.api.IBaritone;
import com.mythos.mythosScriptMod.shadowbaritone.api.event.events.RenderEvent;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {

    @Redirect(method = "renderWorldPass", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;isSpectator()Z"))
    private boolean mythos$freecamTerrainVisibility(EntityPlayerSP player) {
        return FreecamFeatureHandler.isActive() || player.isSpectator();
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void mythos$freecamHideHand(float partialTicks, int pass, CallbackInfo ci) {
        if (FreecamFeatureHandler.isActive()) ci.cancel();
    }

    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = {
            "ldc=hand" }))
    private void renderWorldPass(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        java.util.List<IBaritone> all = BaritoneAPI.getProvider().getAllBaritones();
        for (IBaritone ibaritone : all) {
            ibaritone.getGameEventHandler().onRenderPass(new RenderEvent(partialTicks));
        }
        // Session baritones (Nexus) are kept out of getAllBaritones, so the
        // mounted session's path would never draw. Render the baritone bound
        // to the mounted player too — getBaritoneForPlayer returns the pinned
        // session baritone (or primary when standalone, already drawn above).
        net.minecraft.client.entity.EntityPlayerSP mp =
                net.minecraft.client.Minecraft.getMinecraft().player;
        if (mp != null) {
            IBaritone mounted = BaritoneAPI.getProvider().getBaritoneForPlayer(mp);
            if (mounted != null && !all.contains(mounted)) {
                mounted.getGameEventHandler().onRenderPass(new RenderEvent(partialTicks));
            }
        }
    }

    @Inject(method = "applyBobbing", at = @At("HEAD"), cancellable = true)
    private void applyBobbing(float partialTicks, CallbackInfo ci) {
        if (FreecamFeatureHandler.isActive() || RenderFeatureManager.shouldSuppressViewBobbing()) {
            ci.cancel();
        }
    }

    @Inject(method = "hurtCameraEffect", at = @At("HEAD"), cancellable = true)
    private void hurtCameraEffect(float partialTicks, CallbackInfo ci) {
        if (FreecamFeatureHandler.isActive() || RenderFeatureManager.shouldSuppressHurtCamera()
                || RenderFeatureManager.shouldHideVisualEffects()) {
            ci.cancel();
        }
    }

    @Redirect(method = "updateLightmap", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;getLastLightningBolt()I"), require = 0)
    private int mythos$maskLightningLightmap(net.minecraft.world.World world) {
        return RenderFeatureManager.shouldHideVisualEffects() ? 0 : world.getLastLightningBolt();
    }
}
