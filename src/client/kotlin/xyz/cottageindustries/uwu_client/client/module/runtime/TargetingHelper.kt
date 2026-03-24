package xyz.cottageindustries.uwu_client.client.module.runtime

import net.minecraft.entity.LivingEntity
import net.minecraft.entity.mob.HostileEntity
import net.minecraft.entity.passive.PassiveEntity
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.util.hit.HitResult
import net.minecraft.world.RaycastContext
import net.minecraft.world.World

/**
 * Shared target filters for Aura, Tracers, etc. Uses coarse categories: players, hostile mobs, passive mobs.
 */
object TargetingHelper {

    fun matchesCategories(
        entity: LivingEntity,
        localPlayer: PlayerEntity,
        targetPlayers: Boolean,
        targetHostile: Boolean,
        targetPassive: Boolean,
    ): Boolean {
        if (entity == localPlayer || !entity.isAlive) return false
        return when {
            entity is PlayerEntity -> targetPlayers
            entity is HostileEntity -> targetHostile
            entity is PassiveEntity -> targetPassive
            else -> false
        }
    }

    fun shouldSkipInvisible(entity: LivingEntity, viewer: PlayerEntity, ignoreInvisible: Boolean): Boolean =
        ignoreInvisible && entity.isInvisibleTo(viewer)

    /** True if a straight line from attacker eyes to target center is unobstructed by blocks. */
    fun hasLineOfSight(attacker: PlayerEntity, target: LivingEntity, world: World): Boolean {
        val from = attacker.getCameraPosVec(1f)
        val to = target.getCameraPosVec(1f)
        val hit = world.raycast(
            RaycastContext(
                from,
                to,
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                attacker,
            ),
        )
        return hit.type == HitResult.Type.MISS || hit.pos.squaredDistanceTo(to) < 0.5
    }
}
