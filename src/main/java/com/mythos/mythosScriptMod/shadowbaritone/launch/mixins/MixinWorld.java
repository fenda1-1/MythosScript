package com.mythos.mythosScriptMod.shadowbaritone.launch.mixins;

import com.mythos.mythosScriptMod.otherfeatures.handler.movement.MovementFeatureManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collections;
import java.util.List;

@Mixin(World.class)
public class MixinWorld {
    // Only omit entity boxes. The block collision pass and Forge event remain intact.
    @Redirect(method = "getCollisionBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntitiesWithinAABBExcludingEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"), require = 1)
    private List<Entity> mythos$filterEntityCollisions(World world, Entity entity, AxisAlignedBB box) {
        if (MovementFeatureManager.hasNoCollision(entity)) return Collections.emptyList();
        List<Entity> entities = world.getEntitiesWithinAABBExcludingEntity(entity, box);
        entities.removeIf(MovementFeatureManager::hasNoCollision);
        return entities;
    }

    // Forge's sky-color method has the same name at runtime; only the field is remapped.
    @Redirect(method = "getSkyColorBody", remap = false, at = @At(value = "FIELD", remap = true,
            target = "Lnet/minecraft/world/World;lastLightningBolt:I"), require = 0)
    private int mythos$maskLightningSkyFlash(World world) {
        if (world.isRemote && com.mythos.mythosScriptMod.otherfeatures.handler.render.RenderFeatureManager.shouldHideVisualEffects()) {
            return 0;
        }
        return world.getLastLightningBolt();
    }
}
