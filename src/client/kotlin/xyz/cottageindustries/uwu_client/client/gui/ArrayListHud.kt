package xyz.cottageindustries.uwu_client.client.gui

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.util.Identifier
import xyz.cottageindustries.uwu_client.client.config.UwuClientConfig
import xyz.cottageindustries.uwu_client.client.module.Module
import xyz.cottageindustries.uwu_client.client.module.ModuleRegistry
import xyz.cottageindustries.uwu_client.client.module.Setting

object ArrayListHud : HudElement {

    private val id: Identifier = Identifier.of("uwu_client", "arraylist")

    private const val MODULE_NAME = "ArrayList"

    private const val MARGIN_RIGHT = 4
    private const val MARGIN_TOP = 4
    private const val PAD_H = 3
    private const val PAD_V = 2
    private const val ROW_GAP = 1
    private const val ACCENT_W = 1

    private const val BG_ARGB = 0xCC1A1D28.toInt()
    private const val SECONDARY_ARGB = 0xFFAAAAAA.toInt()

    fun register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, id, this)
    }

    override fun render(context: DrawContext, _tickCounter: net.minecraft.client.render.RenderTickCounter) {
        val client = MinecraftClient.getInstance()
        if (client.options.hudHidden) return

        val hudModule = ModuleRegistry.modules().find { it.name == MODULE_NAME } ?: return
        if (!hudModule.enabled) return

        val tr = client.textRenderer
        val theme = ClickGuiAccentPreset.fromId(UwuClientConfig.accentPresetId)
        val chromaSpeed = UwuClientConfig.chromaSpeed.toFloat().coerceIn(0.2f, 5f)

        val rows = ModuleRegistry.modules()
            .asSequence()
            .filter { it.enabled && it.name != MODULE_NAME }
            .map { mod ->
                val sec = formatFirstSetting(mod)
                val full = if (sec.isNullOrEmpty()) mod.name else "${mod.name} $sec"
                Row(mod, full, sec)
            }
            .sortedByDescending { tr.getWidth(it.fullLine) }
            .toList()

        if (rows.isEmpty()) return

        val sw = client.window.scaledWidth
        val timeMs = System.currentTimeMillis()

        var y = MARGIN_TOP
        for ((index, row) in rows.withIndex()) {
            val lineW = tr.getWidth(row.fullLine)
            val rowInnerW = PAD_H * 2 + lineW
            val totalW = rowInnerW + ACCENT_W
            val rowLeft = sw - MARGIN_RIGHT - totalW
            val textX = rowLeft + PAD_H
            val textY = y + PAD_V

            RoundedRect.fill(context, rowLeft, y, totalW, PAD_V * 2 + tr.fontHeight, BG_ARGB)

            val accentX = rowLeft + rowInnerW
            val nameColor = if (theme == ClickGuiAccentPreset.CHROMA) {
                val hue = ChromaColor.chromaHue(timeMs, index, chromaSpeed)
                ChromaColor.hsvToArgb(hue, 0.85f, 1f, 255)
            } else {
                ClickGuiColors.accent(theme)
            }

            context.drawTextWithShadow(tr, row.module.name, textX, textY, nameColor)
            if (!row.secondary.isNullOrEmpty()) {
                val sx = textX + tr.getWidth(row.module.name)
                context.drawTextWithShadow(tr, " ${row.secondary}", sx, textY, SECONDARY_ARGB)
            }

            RoundedRect.fill(context, accentX, y, ACCENT_W, PAD_V * 2 + tr.fontHeight, nameColor)

            y += PAD_V * 2 + tr.fontHeight + ROW_GAP
        }
    }

    private data class Row(val module: Module, val fullLine: String, val secondary: String?)

    private fun formatFirstSetting(mod: Module): String? {
        val s = mod.settings.firstOrNull() ?: return null
        return when (s) {
            is Setting.BooleanSetting -> if (s.value) "On" else "Off"
            is Setting.SliderSetting -> {
                if (s.step >= 1.0) kotlin.math.round(s.value).toInt().toString()
                else String.format("%.1f", s.value)
            }
        }
    }
}
