package xyz.cottageindustries.uwu_client.client.module.runtime

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.client.render.RenderLayers
import net.minecraft.client.render.VertexRendering
import net.minecraft.entity.LivingEntity
import net.minecraft.util.shape.VoxelShapes
import xyz.cottageindustries.uwu_client.client.module.ModuleRegistry
import xyz.cottageindustries.uwu_client.client.module.Setting

object TracersWorldRenderer {

    fun register() {
        WorldRenderEvents.END_MAIN.register tracerEnd@{ context: WorldRenderContext ->
            val m = ModuleRegistry.modules().find { it.name == "Tracers" } ?: return@tracerEnd
            if (!m.enabled) return@tracerEnd
            val client = MinecraftClient.getInstance()
            val world = client.world ?: return@tracerEnd
            val player = client.player ?: return@tracerEnd
            val lineWidth = (m.settings.find { it.name == "Line width" } as? Setting.SliderSetting)?.value?.toFloat() ?: 1.5f
            val range = (m.settings.find { it.name == "Range" } as? Setting.SliderSetting)?.value ?: 128.0
            val targetPlayers = (m.settings.find { it.name == "Target players" } as? Setting.BooleanSetting)?.value ?: true
            val targetHostile = (m.settings.find { it.name == "Target hostile mobs" } as? Setting.BooleanSetting)?.value ?: true
            val targetPassive = (m.settings.find { it.name == "Target passive mobs" } as? Setting.BooleanSetting)?.value ?: true
            val throughWalls = (m.settings.find { it.name == "Through walls" } as? Setting.BooleanSetting)?.value ?: false

            val matrices = context.matrices()
            val consumers = context.consumers()
            val camPos = client.gameRenderer.camera.getCameraPos()
            matrices.push()
            matrices.translate(-camPos.x, -camPos.y, -camPos.z)

            val buffer = consumers.getBuffer(RenderLayers.LINES)
            val color = 0x66FFAAFF.toInt()

            val search = player.boundingBox.expand(range)
            for (e in world.getOtherEntities(player, search)) {
                if (e !is LivingEntity || !e.isAlive || e == player) continue
                if (!TargetingHelper.matchesCategories(e, player, targetPlayers, targetHostile, targetPassive)) continue
                if (!throughWalls && !TargetingHelper.hasLineOfSight(player, e, world)) continue
                val shape = VoxelShapes.cuboid(e.boundingBox)
                VertexRendering.drawOutline(matrices, buffer, shape, 0.0, 0.0, 0.0, color, lineWidth)
            }

            matrices.pop()
        }
    }
}
