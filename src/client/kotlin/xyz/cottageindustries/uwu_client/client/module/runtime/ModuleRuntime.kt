package xyz.cottageindustries.uwu_client.client.module.runtime

import net.minecraft.client.MinecraftClient
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.util.math.Box
import net.minecraft.util.math.Vec3d
import xyz.cottageindustries.uwu_client.client.module.ModuleRegistry
import xyz.cottageindustries.uwu_client.client.module.Setting

object ModuleRuntime {

    private var savedGamma: Double? = null

    fun onClientTick(client: MinecraftClient) {
        val player = client.player ?: return

        fullbrightTick(client)
        sprintTick(client, player)
        flightTick(client, player)
        auraTick(client, player)
    }

    private fun moduleEnabled(name: String): Boolean =
        ModuleRegistry.modules().find { it.name == name }?.enabled == true

    private fun slider(name: String, setting: String, default: Double): Double {
        val m = ModuleRegistry.modules().find { it.name == name } ?: return default
        val s = m.settings.find { it.name == setting } as? Setting.SliderSetting
        return s?.value ?: default
    }

    private fun bool(name: String, setting: String, default: Boolean): Boolean {
        val m = ModuleRegistry.modules().find { it.name == name } ?: return default
        val s = m.settings.find { it.name == setting } as? Setting.BooleanSetting
        return s?.value ?: default
    }

    private fun fullbrightTick(client: MinecraftClient) {
        val m = ModuleRegistry.modules().find { it.name == "Fullbright" } ?: return
        if (m.enabled) {
            if (savedGamma == null) {
                savedGamma = client.options.gamma.value
            }
            client.options.gamma.value = slider("Fullbright", "Gamma", 1.0)
        } else {
            if (bool("Fullbright", "Restore gamma on disable", true)) {
                savedGamma?.let { client.options.gamma.value = it }
            }
            savedGamma = null
        }
    }

    private fun sprintTick(client: MinecraftClient, player: PlayerEntity) {
        if (!moduleEnabled("Sprint")) return
        if (!bool("Sprint", "Keep sprint", true)) return
        val allowWhileSneaking = bool("Sprint", "Allow while sneaking", false)
        if (!allowWhileSneaking && player.isSneaking) return
        val omni = bool("Sprint", "Omni sprint", false)
        val moving = if (omni) {
            client.options.forwardKey.isPressed ||
                client.options.backKey.isPressed ||
                client.options.leftKey.isPressed ||
                client.options.rightKey.isPressed
        } else {
            client.options.forwardKey.isPressed
        }
        if (moving) {
            player.isSprinting = true
        }
    }

    private fun flightTick(client: MinecraftClient, player: PlayerEntity) {
        val m = ModuleRegistry.modules().find { it.name == "Flight" } ?: return
        if (!m.enabled) return
        val speed = slider("Flight", "Speed", 1.0) * 0.15
        val horizontalFactor = slider("Flight", "Horizontal factor", 1.0)
        val v = player.velocity
        var vx = v.x * horizontalFactor
        var vy = v.y
        var vz = v.z * horizontalFactor
        if (player.abilities.creativeMode || player.isSpectator) {
            player.abilities.allowFlying = true
            player.abilities.flying = true
        } else {
            if (client.options.jumpKey.isPressed) vy += speed
            if (client.options.sneakKey.isPressed) vy -= speed
            player.velocity = Vec3d(vx, vy.coerceIn(-0.5, 0.5), vz)
        }
    }

    private fun auraTick(client: MinecraftClient, player: PlayerEntity) {
        if (!moduleEnabled("Aura")) return
        if (player.age % 3 != 0) return
        val world = client.world ?: return
        val cooldownFrac = (slider("Aura", "Cooldown %", 95.0) / 100.0).toFloat().coerceIn(0.05f, 1f)
        if (player.getAttackCooldownProgress(0.5f) < cooldownFrac) return

        val targetPlayers = bool("Aura", "Target players", true)
        val targetHostile = bool("Aura", "Target hostile mobs", true)
        val targetPassive = bool("Aura", "Target passive mobs", false)
        val ignoreInvisible = bool("Aura", "Ignore invisible", true)
        val losOnly = bool("Aura", "Line of sight only", true)
        if (!targetPlayers && !targetHostile && !targetPassive) return

        val range = slider("Aura", "Range", 4.2)
        val rangeSq = range * range
        var best: LivingEntity? = null
        var bestDist = rangeSq
        val box = Box.of(player.entityPos, range * 2, range * 2, range * 2)
        for (e in world.getOtherEntities(player, box)) {
            if (e !is LivingEntity) continue
            if (!TargetingHelper.matchesCategories(e, player, targetPlayers, targetHostile, targetPassive)) continue
            if (TargetingHelper.shouldSkipInvisible(e, player, ignoreInvisible)) continue
            val d = e.squaredDistanceTo(player)
            if (d > bestDist) continue
            if (losOnly && !TargetingHelper.hasLineOfSight(player, e, world)) continue
            best = e
            bestDist = d
        }
        val target = best ?: return
        val interaction = client.interactionManager ?: return
        interaction.attackEntity(player, target)
    }
}
