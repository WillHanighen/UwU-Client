package xyz.cottageindustries.uwu_client.client.module.runtime

import net.minecraft.entity.player.PlayerEntity
import xyz.cottageindustries.uwu_client.client.module.ModuleRegistry
import xyz.cottageindustries.uwu_client.client.module.Setting

object NoHitDelayHelper {

    @JvmStatic
    fun shouldSkipCooldown(player: PlayerEntity): Boolean {
        val m = ModuleRegistry.modules().find { it.name == "NoHitDelay" } ?: return false
        if (!m.enabled) return false
        val delay = (m.settings.find { it.name == "Delay ticks" } as? Setting.SliderSetting)?.value ?: 0.0
        return delay <= 0.0
    }
}
