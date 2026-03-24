package xyz.cottageindustries.uwu_client.client.gui

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.input.CharInput
import net.minecraft.client.input.KeyInput
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW
import xyz.cottageindustries.uwu_client.client.config.UwuClientConfig
import xyz.cottageindustries.uwu_client.client.module.Module
import xyz.cottageindustries.uwu_client.client.module.ModuleCategory
import xyz.cottageindustries.uwu_client.client.module.ModuleRegistry
import xyz.cottageindustries.uwu_client.client.module.Setting
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

class ClickGuiScreen : Screen(Text.empty()) {

    private var openProgress = 0f
    private var drag: Pair<Module, Setting.SliderSetting>? = null
    private var dragTrackLeft = 0
    private var dragTrackWidth = 0
    private var searchFocused = false
    /** Index in [UwuClientConfig.categoryOrder] while dragging a category row in the sidebar. */
    private var sidebarCategoryDragIndex: Int? = null

    private var chromaSpeedDragging = false

    override fun shouldPause(): Boolean = false

    override fun init() {
        super.init()
    }

    override fun removed() {
        UwuClientConfig.saveToDisk()
        super.removed()
    }

    private fun animationSpeed(): Float {
        val m = ModuleRegistry.modules().find { it.name == "ClickGUI" } ?: return 14f
        val s = m.settings.find { it.name == "Animation speed" } as? Setting.SliderSetting
        return s?.value?.toFloat() ?: 14f
    }

    private fun blurBackground(): Boolean {
        val m = ModuleRegistry.modules().find { it.name == "ClickGUI" } ?: return true
        val s = m.settings.find { it.name == "Blur background" } as? Setting.BooleanSetting
        return s?.value ?: true
    }

    private fun drawScreenBackdrop(context: DrawContext, delta: Float) {
        val client = MinecraftClient.getInstance()
        if (client.world != null) {
            if (blurBackground()) {
                renderInGameBackground(context)
            } else {
                context.fill(0, 0, width, height, 0xD0101010.toInt())
            }
        } else {
            renderPanoramaBackground(context, delta)
            renderDarkening(context)
        }
    }

    private fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun smoothToward(current: Float, target: Float, delta: Float, speed: Float): Float {
        val t = 1f - exp(-speed * min(delta, 1f))
        return current + (target - current) * t
    }

    private fun accent(): ClickGuiAccentPreset = ClickGuiAccentPreset.fromId(UwuClientConfig.accentPresetId)

    private fun isModuleSettingsShown(mod: Module): Boolean =
        UwuClientConfig.moduleSettingsExpanded.contains(mod.name)

    private fun settingsBlockHeight(mod: Module): Int {
        if (!isModuleSettingsShown(mod)) return 0
        var h = 0
        for (s in mod.settings) {
            h += when (s) {
                is Setting.BooleanSetting -> BOOL_H
                is Setting.SliderSetting -> SLIDER_H
            }
        }
        return h
    }

    private fun cardHeight(mod: Module): Int =
        CARD_HEADER_BLOCK + settingsBlockHeight(mod) + CARD_GAP

    private fun modulesForCurrentView(): List<Module> {
        return when (val sel = UwuClientConfig.selectedSidebar) {
            is ClickGuiSidebar.Search -> {
                val q = UwuClientConfig.searchQuery.trim().lowercase()
                ModuleRegistry.modules()
                    .filter { m ->
                        q.isEmpty() ||
                            m.name.lowercase().contains(q) ||
                            m.description.lowercase().contains(q)
                    }
                    .sortedBy { it.name }
            }
            is ClickGuiSidebar.Themes -> emptyList()
            is ClickGuiSidebar.Category -> ModuleRegistry.byCategory(sel.category)
        }
    }

    private fun contentScrollMax(): Float {
        val mods = modulesForCurrentView()
        val innerH = contentInnerHeight()
        var total = 0
        for (m in mods) {
            total += cardHeight(m)
        }
        return max(0f, total - innerH.toFloat())
    }

    private fun effectiveScroll(tab: ClickGuiSidebar = UwuClientConfig.selectedSidebar): Float {
        val max = when (tab) {
            is ClickGuiSidebar.Themes -> themeScrollMax()
            else -> contentScrollMax()
        }
        return UwuClientConfig.getScroll(tab).coerceIn(0f, maxOf(0f, max))
    }

    private fun themeScrollMax(): Float {
        val L = layout()
        val innerH = L.contentH - PAD * 2
        val rows = (ClickGuiAccentPreset.entries.size + 2) / 3
        val gridH = 14 + rows * (THEME_SWATCH_H + THEME_GAP) + 8 + THEME_CHROMA_EXTRA
        return max(0f, gridH - innerH.toFloat())
    }

    private fun layout(): ShellLayout {
        val shellW = (width * SHELL_W_FRAC).toInt().coerceIn(420, min(width - 40, 720))
        val shellH = (height * SHELL_H_FRAC).toInt().coerceIn(280, min(height - 40, 520))
        val shellX = (width - shellW) / 2
        val shellY = (height - shellH) / 2
        val sidebarW = (shellW * SIDEBAR_FRAC).toInt().coerceIn(112, 200)
        val contentX = shellX + sidebarW + PAD
        val contentW = shellW - sidebarW - PAD * 2
        val contentY = shellY + PAD
        val contentH = shellH - PAD * 2
        val listTop = shellY + PAD + LOGO_H + 8
        return ShellLayout(shellX, shellY, shellW, shellH, sidebarW, contentX, contentY, contentW, contentH, listTop)
    }

    private fun contentInnerHeight(): Int {
        val L = layout()
        return when (UwuClientConfig.selectedSidebar) {
            is ClickGuiSidebar.Search -> L.contentH - SEARCH_FIELD_H - PAD * 3
            else -> L.contentH - PAD * 2
        }
    }

    private data class ShellLayout(
        val shellX: Int,
        val shellY: Int,
        val shellW: Int,
        val shellH: Int,
        val sidebarW: Int,
        val contentX: Int,
        val contentY: Int,
        val contentW: Int,
        val contentH: Int,
        val sidebarListTop: Int,
    )

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        val speed = animationSpeed()
        openProgress = smoothToward(openProgress, 1f, delta, speed * 0.08f)
        val tOpen = smoothstep(openProgress)
        val alpha = (0.88f * tOpen + 0.12f).coerceIn(0f, 1f)

        val client = MinecraftClient.getInstance()
        val tr = client.textRenderer
        drawScreenBackdrop(context, delta)

        val preset = accent()
        val timeMs = System.currentTimeMillis()
        val cs = UwuClientConfig.chromaSpeed.toFloat().coerceIn(0.2f, 5f)
        val accentCol = ClickGuiColors.accentUi(preset, timeMs, 0, cs)
        val glowCol = ClickGuiColors.glowUi(preset, timeMs, 0, cs)

        val L = layout()
        val shellX = L.shellX
        val shellY = L.shellY
        val shellW = L.shellW
        val shellH = L.shellH

        // Shell
        RoundedRect.panel(
            context,
            shellX,
            shellY,
            shellW,
            shellH,
            ClickGuiColors.multiplyAlpha(ClickGuiColors.BG_PANEL, alpha),
            ClickGuiColors.multiplyAlpha(ClickGuiColors.BORDER_SUBTLE, alpha),
        )

        // Sidebar column background
        context.fill(
            shellX + 1,
            shellY + 1,
            shellX + L.sidebarW - 1,
            shellY + shellH - 1,
            ClickGuiColors.multiplyAlpha(ClickGuiColors.BG_SIDEBAR, alpha),
        )

        val modVersion = FabricLoader.getInstance().getModContainer("uwu_client")
            .map { it.metadata.version.toString() }
            .orElse("dev")

        // Logo
        val title = "UwU Client"
        val titleW = tr.getWidth(title)
        context.drawTextWithShadow(
            tr,
            title,
            shellX + (L.sidebarW - titleW) / 2,
            shellY + PAD + 4,
            ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_PRIMARY, alpha),
        )
        val verStr = modVersion
        val verW = tr.getWidth(verStr)
        context.drawTextWithShadow(
            tr,
            verStr,
            shellX + (L.sidebarW - verW) / 2,
            shellY + PAD + 16,
            ClickGuiColors.multiplyArgb(accentCol, alpha),
        )

        // Sidebar rows: Search, categories, Themes
        var rowY = L.sidebarListTop
        val sel = UwuClientConfig.selectedSidebar
        drawSidebarRow(context, tr, shellX, rowY, L.sidebarW, "Search", "⌕", sel is ClickGuiSidebar.Search, accentCol, glowCol, alpha)
        rowY += SIDEBAR_ROW_H
        for ((i, cat) in UwuClientConfig.categoryOrder.withIndex()) {
            val isSel = sel is ClickGuiSidebar.Category && sel.category == cat
            val dragHl = sidebarCategoryDragIndex == i
            drawSidebarRow(
                context,
                tr,
                shellX,
                rowY,
                L.sidebarW,
                cat.displayName,
                categoryIcon(cat),
                isSel,
                accentCol,
                glowCol,
                alpha,
                extraHighlight = dragHl,
            )
            rowY += SIDEBAR_ROW_H
        }
        drawSidebarRow(context, tr, shellX, rowY, L.sidebarW, "Themes", "◐", sel is ClickGuiSidebar.Themes, accentCol, glowCol, alpha)

        // Divider
        context.fill(
            shellX + L.sidebarW,
            shellY + 2,
            shellX + L.sidebarW + 1,
            shellY + shellH - 2,
            ClickGuiColors.multiplyAlpha(ClickGuiColors.BORDER_SUBTLE, alpha * 0.9f),
        )

        // Content
        val cx = L.contentX
        val cy = L.contentY
        val cw = L.contentW
        val ch = L.contentH

        when (val panel = UwuClientConfig.selectedSidebar) {
            is ClickGuiSidebar.Search -> renderSearchPanel(context, tr, cx, cy, cw, ch, accentCol, alpha)
            is ClickGuiSidebar.Themes -> renderThemesPanel(context, tr, cx, cy, cw, ch, accentCol, alpha, timeMs, cs)
            is ClickGuiSidebar.Category -> renderCategoryPanel(context, tr, cx, cy, cw, ch, accentCol, alpha, panel.category)
        }
    }

    private fun drawSidebarRow(
        context: DrawContext,
        tr: net.minecraft.client.font.TextRenderer,
        shellX: Int,
        rowY: Int,
        sidebarW: Int,
        label: String,
        icon: String,
        selected: Boolean,
        accentCol: Int,
        glowCol: Int,
        alpha: Float,
        extraHighlight: Boolean = false,
    ) {
        val pad = 6
        val bg = if (selected || extraHighlight) {
            ClickGuiColors.multiplyAlpha(glowCol, 0.22f * alpha)
        } else {
            0
        }
        if (bg != 0) {
            context.fill(shellX + pad, rowY + 1, shellX + sidebarW - pad, rowY + SIDEBAR_ROW_H - 1, bg)
        }
        if (selected) {
            context.fill(shellX + 3, rowY + 3, shellX + 5, rowY + SIDEBAR_ROW_H - 3, ClickGuiColors.multiplyArgb(accentCol, alpha))
        }
        context.drawTextWithShadow(tr, icon, shellX + 12, rowY + 7, ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_MUTED, alpha))
        context.drawTextWithShadow(tr, label, shellX + 28, rowY + 7, ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_PRIMARY, alpha))
    }

    private fun categoryIcon(cat: ModuleCategory): String = when (cat) {
        ModuleCategory.COMBAT -> "⚔"
        ModuleCategory.MOVEMENT -> "»"
        ModuleCategory.RENDER -> "◉"
        ModuleCategory.MISC -> "⚙"
    }

    private fun renderSearchPanel(
        context: DrawContext,
        tr: net.minecraft.client.font.TextRenderer,
        cx: Int,
        cy: Int,
        cw: Int,
        ch: Int,
        accentCol: Int,
        alpha: Float,
    ) {
        val fieldY = cy + PAD
        val fieldH = SEARCH_FIELD_H
        RoundedRect.panel(
            context,
            cx + PAD,
            fieldY,
            cw - PAD * 2,
            fieldH,
            ClickGuiColors.multiplyAlpha(ClickGuiColors.BG_CARD, alpha),
            ClickGuiColors.multiplyAlpha(
                if (searchFocused) accentCol else ClickGuiColors.BORDER_SUBTLE,
                if (searchFocused) alpha * 0.85f else alpha * 0.6f,
            ),
        )
        val q = UwuClientConfig.searchQuery
        val hint = if (q.isEmpty()) "Start typing to search…" else q
        val hintCol = if (q.isEmpty()) {
            ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_DIM, alpha)
        } else {
            ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_PRIMARY, alpha)
        }
        context.drawTextWithShadow(tr, hint, cx + PAD * 2 + 4, fieldY + (fieldH - 8) / 2, hintCol)

        val listTop = fieldY + fieldH + PAD
        val innerH = ch - (listTop - cy) - PAD
        renderModuleList(context, tr, cx + PAD, listTop, cw - PAD * 2, innerH, accentCol, alpha)
    }

    private fun renderCategoryPanel(
        context: DrawContext,
        tr: net.minecraft.client.font.TextRenderer,
        cx: Int,
        cy: Int,
        cw: Int,
        ch: Int,
        accentCol: Int,
        alpha: Float,
        @Suppress("UNUSED_PARAMETER") category: ModuleCategory,
    ) {
        val listTop = cy + PAD
        val innerH = ch - PAD * 2
        renderModuleList(context, tr, cx + PAD, listTop, cw - PAD * 2, innerH, accentCol, alpha)
    }

    private fun renderThemesPanel(
        context: DrawContext,
        tr: net.minecraft.client.font.TextRenderer,
        cx: Int,
        cy: Int,
        cw: Int,
        ch: Int,
        accentCol: Int,
        alpha: Float,
        timeMs: Long,
        chromaSpeed: Float,
    ) {
        val scroll = effectiveScroll(ClickGuiSidebar.Themes)
        val labelY = cy + PAD
        context.enableScissor(cx + PAD, cy + PAD, cw - PAD * 2, ch - PAD * 2)
        context.drawTextWithShadow(
            tr,
            "Accent color",
            cx + PAD,
            labelY,
            ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_MUTED, alpha),
        )
        var y = labelY + 14
        val cols = 3
        val gap = THEME_GAP
        val cellW = (cw - PAD * 2 - gap * (cols - 1)) / cols
        val viewTop = cy + PAD
        val viewBottom = cy + ch - PAD
        ClickGuiAccentPreset.entries.forEachIndexed { index, p ->
            val col = index % cols
            val row = index / cols
            val x = cx + PAD + col * (cellW + gap)
            val yy = y + row * (THEME_SWATCH_H + gap) - scroll.toInt()
            if (yy + THEME_SWATCH_H > viewTop && yy < viewBottom) {
                val selected = p.id == UwuClientConfig.accentPresetId
                if (p == ClickGuiAccentPreset.CHROMA) {
                    drawChromaSwatchFill(context, x, yy, cellW, THEME_SWATCH_H, timeMs, chromaSpeed, alpha)
                    RoundedRect.panel(
                        context,
                        x,
                        yy,
                        cellW,
                        THEME_SWATCH_H,
                        ClickGuiColors.multiplyAlpha(0xFF000000.toInt(), 0f),
                        ClickGuiColors.multiplyArgb(
                            if (selected) accentCol else ClickGuiColors.BORDER_SUBTLE,
                            if (selected) alpha else alpha * 0.5f,
                        ),
                    )
                } else {
                    RoundedRect.panel(
                        context,
                        x,
                        yy,
                        cellW,
                        THEME_SWATCH_H,
                        ClickGuiColors.multiplyAlpha(0xFF000000.toInt() or p.accentRgb, alpha * 0.35f),
                        ClickGuiColors.multiplyArgb(
                            if (selected) accentCol else ClickGuiColors.BORDER_SUBTLE,
                            if (selected) alpha else alpha * 0.5f,
                        ),
                    )
                }
                val label = p.swatchLabel
                val nw = tr.getWidth(label)
                context.drawTextWithShadow(
                    tr,
                    label,
                    x + (cellW - nw) / 2,
                    yy + THEME_SWATCH_H / 2 - 4,
                    ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_PRIMARY, alpha),
                )
            }
        }
        val rows = (ClickGuiAccentPreset.entries.size + 2) / 3
        val chromaSectionY = labelY + 14 + rows * (THEME_SWATCH_H + THEME_GAP) + 8 - scroll.toInt()
        if (chromaSectionY + THEME_CHROMA_EXTRA > viewTop && chromaSectionY < viewBottom) {
            val tw = cw - PAD * 2
            val speedStr = String.format("%.1fx", UwuClientConfig.chromaSpeed)
            val speedW = tr.getWidth(speedStr)
            val title = "Rainbow speed"
            val titleMaxW = (tw - speedW - 6).coerceAtLeast(0)
            val titleDraw = trimToWidth(tr, title, titleMaxW)
            context.drawTextWithShadow(
                tr,
                titleDraw,
                cx + PAD,
                chromaSectionY,
                ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_MUTED, alpha),
            )
            context.drawTextWithShadow(
                tr,
                speedStr,
                cx + PAD + tw - speedW,
                chromaSectionY,
                ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_DIM, alpha),
            )
            val trackY = chromaSectionY + tr.fontHeight + 4
            context.fill(cx + PAD, trackY, cx + PAD + tw, trackY + 4, ClickGuiColors.multiplyAlpha(0xFF0F0F18.toInt(), alpha))
            val frac = (UwuClientConfig.chromaSpeed - 0.2) / (5.0 - 0.2)
            val fw = (tw * frac.coerceIn(0.0, 1.0)).toInt()
            context.fill(cx + PAD, trackY, cx + PAD + fw, trackY + 4, ClickGuiColors.multiplyArgb(accentCol, alpha * 0.9f))
        }
        context.disableScissor()
    }

    private fun drawChromaSwatchFill(
        context: DrawContext,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        timeMs: Long,
        chromaSpeed: Float,
        alpha: Float,
    ) {
        val segments = 12
        val segW = max(1, w / segments)
        for (i in 0 until segments) {
            val sx = x + i * segW
            val sw = if (i == segments - 1) w - i * segW else segW
            val hue = ChromaColor.chromaHue(timeMs, i, chromaSpeed)
            val c = ChromaColor.hsvToArgb(hue, 0.85f, 1f, 255)
            context.fill(sx, y, sx + sw, y + h, ClickGuiColors.multiplyArgb(c, alpha * 0.38f))
        }
    }

    private fun renderModuleList(
        context: DrawContext,
        tr: net.minecraft.client.font.TextRenderer,
        listX: Int,
        listTop: Int,
        listW: Int,
        innerH: Int,
        accentCol: Int,
        alpha: Float,
    ) {
        val mods = modulesForCurrentView()
        val maxScroll = contentScrollMax()
        val scroll = effectiveScroll()
        var y = listTop - scroll.toInt()
        context.enableScissor(listX, listTop, listX + listW, listTop + innerH)
        for (mod in mods) {
            val h = cardHeight(mod)
            if (y + h >= listTop && y <= listTop + innerH) {
                drawModuleCard(context, tr, listX, y, listW, mod, accentCol, alpha)
            }
            y += h
        }
        context.disableScissor()

        if (maxScroll > 1f) {
            val trackX = listX + listW - 4
            val trackH = innerH
            val totalH = (innerH + maxScroll).toInt().coerceAtLeast(1)
            val thumbH = max(20, (innerH * innerH / totalH).coerceAtMost(trackH))
            val t = if (maxScroll > 0f) scroll / maxScroll else 0f
            val thumbY = listTop + ((trackH - thumbH) * t.coerceIn(0f, 1f)).toInt()
            context.fill(trackX, listTop, trackX + 3, listTop + trackH, ClickGuiColors.multiplyAlpha(0xFF2A2F3D.toInt(), alpha * 0.5f))
            context.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, ClickGuiColors.multiplyAlpha(accentCol, alpha * 0.55f))
        }
    }

    private fun drawModuleCard(
        context: DrawContext,
        tr: net.minecraft.client.font.TextRenderer,
        x: Int,
        y: Int,
        w: Int,
        mod: Module,
        accentCol: Int,
        alpha: Float,
    ) {
        val h = cardHeight(mod) - CARD_GAP
        RoundedRect.panel(
            context,
            x,
            y,
            w,
            h,
            ClickGuiColors.multiplyAlpha(ClickGuiColors.BG_CARD, alpha),
            ClickGuiColors.multiplyAlpha(ClickGuiColors.BORDER_SUBTLE, alpha * 0.7f),
        )
        val nameCol = if (mod.enabled) accentCol else ClickGuiColors.TEXT_PRIMARY
        context.drawTextWithShadow(tr, mod.name, x + CARD_INNER_PAD, y + CARD_INNER_PAD, ClickGuiColors.multiplyArgb(nameCol, alpha))
        val on = if (mod.enabled) "ON" else "OFF"
        val ow = tr.getWidth(on)
        context.drawTextWithShadow(
            tr,
            on,
            x + w - ow - CARD_INNER_PAD,
            y + CARD_INNER_PAD,
            ClickGuiColors.multiplyArgb(if (mod.enabled) accentCol else ClickGuiColors.TEXT_DIM, alpha),
        )
        val desc = trimToWidth(tr, mod.description, w - CARD_INNER_PAD * 2 - 40)
        context.drawTextWithShadow(
            tr,
            desc,
            x + CARD_INNER_PAD,
            y + CARD_INNER_PAD + 12,
            ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_MUTED, alpha),
        )
        val tag = "(${mod.category.displayName})"
        context.drawTextWithShadow(
            tr,
            tag,
            x + CARD_INNER_PAD,
            y + CARD_INNER_PAD + 24,
            ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_DIM, alpha * 0.9f),
        )
        val chevron = if (isModuleSettingsShown(mod)) "−" else "+"
        context.drawTextWithShadow(tr, chevron, x + w - CARD_INNER_PAD - 36, y + CARD_INNER_PAD + 24, ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_MUTED, alpha))

        var sy = y + CARD_HEADER_BLOCK
        if (isModuleSettingsShown(mod)) {
            for (s in mod.settings) {
                when (s) {
                    is Setting.BooleanSetting -> {
                        context.fill(
                            x + 4,
                            sy,
                            x + w - 4,
                            sy + BOOL_H,
                            ClickGuiColors.multiplyAlpha(0xFF181A22.toInt(), alpha * 0.9f),
                        )
                        val v = if (s.value) "true" else "false"
                        val vc = if (s.value) accentCol else ClickGuiColors.TEXT_DIM
                        context.drawTextWithShadow(tr, s.name, x + 8, sy + 3, ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_MUTED, alpha))
                        context.drawTextWithShadow(tr, v, x + w - tr.getWidth(v) - 8, sy + 3, ClickGuiColors.multiplyArgb(vc, alpha))
                        sy += BOOL_H
                    }
                    is Setting.SliderSetting -> {
                        val trackY = sy + 10
                        val tl = x + 8
                        val tw = w - 16
                        context.drawTextWithShadow(tr, s.name, x + 8, sy + 1, ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_MUTED, alpha))
                        context.fill(tl, trackY, tl + tw, trackY + 4, ClickGuiColors.multiplyAlpha(0xFF0F0F18.toInt(), alpha))
                        val frac = (s.value - s.min) / (s.max - s.min).coerceAtLeast(1e-6)
                        val fw = (tw * frac).toInt()
                        context.fill(tl, trackY, tl + fw, trackY + 4, ClickGuiColors.multiplyArgb(accentCol, alpha * 0.85f))
                        val label = formatSlider(s)
                        context.drawTextWithShadow(tr, label, x + 8, sy + 14, ClickGuiColors.multiplyArgb(ClickGuiColors.TEXT_DIM, alpha))
                        sy += SLIDER_H
                    }
                }
            }
        }
    }

    private fun trimToWidth(tr: net.minecraft.client.font.TextRenderer, text: String, maxW: Int): String {
        if (tr.getWidth(text) <= maxW) return text
        var s = text
        while (s.isNotEmpty() && tr.getWidth("$s…") > maxW) {
            s = s.dropLast(1)
        }
        return "$s…"
    }

    private fun formatSlider(s: Setting.SliderSetting): String {
        return if (s.step >= 1.0) round(s.value).toInt().toString() else String.format("%.2f", s.value)
    }

    override fun charTyped(charInput: CharInput): Boolean {
        if ((charInput.modifiers() and GLFW.GLFW_MOD_CONTROL) != 0) return super.charTyped(charInput)
        if (!charInput.isValidChar) return super.charTyped(charInput)
        val cp = charInput.codepoint()
        if (cp < 32 || cp == 127) return super.charTyped(charInput)
        val ch = String(Character.toChars(cp))
        UwuClientConfig.selectedSidebar = ClickGuiSidebar.Search
        searchFocused = true
        if (UwuClientConfig.searchQuery.length < 256) {
            UwuClientConfig.searchQuery += ch
            UwuClientConfig.saveToDisk()
        }
        return true
    }

    override fun keyPressed(key: KeyInput): Boolean {
        if (key.key() == GLFW.GLFW_KEY_BACKSPACE) {
            if (UwuClientConfig.searchQuery.isNotEmpty()) {
                UwuClientConfig.searchQuery = UwuClientConfig.searchQuery.dropLast(1)
                UwuClientConfig.saveToDisk()
                return true
            }
        }
        return super.keyPressed(key)
    }

    override fun mouseClicked(click: Click, doubled: Boolean): Boolean {
        val mouseX = click.x().toInt()
        val mouseY = click.y().toInt()
        val button = click.button()
        val L = layout()

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            val sideHit = sidebarHit(L, mouseX, mouseY)
            if (sideHit != null) {
                when (sideHit) {
                    is SidebarHit.Search -> {
                        sidebarCategoryDragIndex = null
                        UwuClientConfig.selectedSidebar = ClickGuiSidebar.Search
                        searchFocused = true
                        UwuClientConfig.saveToDisk()
                        return true
                    }
                    is SidebarHit.Themes -> {
                        sidebarCategoryDragIndex = null
                        UwuClientConfig.selectedSidebar = ClickGuiSidebar.Themes
                        searchFocused = false
                        UwuClientConfig.saveToDisk()
                        return true
                    }
                    is SidebarHit.CategoryRow -> {
                        UwuClientConfig.selectedSidebar = ClickGuiSidebar.Category(sideHit.category)
                        searchFocused = false
                        sidebarCategoryDragIndex = UwuClientConfig.categoryOrder.indexOf(sideHit.category)
                        UwuClientConfig.saveToDisk()
                        return true
                    }
                }
            }

            if (UwuClientConfig.selectedSidebar is ClickGuiSidebar.Themes) {
                val theme = themeAt(L, mouseX, mouseY)
                if (theme != null) {
                    UwuClientConfig.accentPresetId = theme.id
                    UwuClientConfig.saveToDisk()
                    return true
                }
                val chromaTrack = chromaSpeedTrackRect(L)
                if (chromaTrack != null &&
                    mouseX >= chromaTrack.x && mouseX < chromaTrack.x + chromaTrack.w &&
                    mouseY >= chromaTrack.y && mouseY < chromaTrack.y + chromaTrack.h
                ) {
                    chromaSpeedDragging = true
                    updateChromaSpeedFromMouse(mouseX, chromaTrack)
                    UwuClientConfig.saveToDisk()
                    return true
                }
            }

            val searchField = searchFieldRect(L)
            if (searchField != null && mouseX >= searchField.x && mouseX < searchField.x + searchField.w &&
                mouseY >= searchField.y && mouseY < searchField.y + searchField.h
            ) {
                searchFocused = true
                return true
            }

            val slider = findSlider(mouseX, mouseY)
            if (slider != null) {
                drag = slider.module to slider.setting
                dragTrackLeft = slider.trackLeft
                dragTrackWidth = slider.trackWidth
                updateSliderFromMouse(mouseX)
                UwuClientConfig.saveToDisk()
                return true
            }

            val bool = findBoolean(mouseX, mouseY)
            if (bool != null) {
                bool.second.value = !bool.second.value
                UwuClientConfig.saveToDisk()
                return true
            }

            val mod = findModuleRow(mouseX, mouseY)
            if (mod != null) {
                mod.toggle()
                UwuClientConfig.saveToDisk()
                return true
            }
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            val modRow = findModuleRow(mouseX, mouseY)
            if (modRow != null) {
                if (modRow.name in UwuClientConfig.moduleSettingsExpanded) {
                    UwuClientConfig.moduleSettingsExpanded.remove(modRow.name)
                } else {
                    UwuClientConfig.moduleSettingsExpanded.add(modRow.name)
                }
                UwuClientConfig.saveToDisk()
                return true
            }
        }

        return super.mouseClicked(click, doubled)
    }

    override fun mouseReleased(click: Click): Boolean {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            val L = layout()
            val from = sidebarCategoryDragIndex
            if (from != null) {
                val to = sidebarCategoryHitIndex(L, click.x().toInt(), click.y().toInt())
                if (to != null && to != from && to in UwuClientConfig.categoryOrder.indices) {
                    val list = UwuClientConfig.categoryOrder
                    val item = list.removeAt(from)
                    val insert = if (to > from) to - 1 else to
                    list.add(insert.coerceIn(0, list.size), item)
                    UwuClientConfig.saveToDisk()
                }
                sidebarCategoryDragIndex = null
            }
            drag = null
            chromaSpeedDragging = false
        }
        return super.mouseReleased(click)
    }

    override fun mouseDragged(click: Click, offsetX: Double, offsetY: Double): Boolean {
        if (chromaSpeedDragging && click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            val L = layout()
            val chromaTrack = chromaSpeedTrackRect(L)
            if (chromaTrack != null) {
                updateChromaSpeedFromMouse(click.x().toInt(), chromaTrack)
                UwuClientConfig.saveToDisk()
            }
            return true
        }
        if (drag != null && click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            updateSliderFromMouse(click.x().toInt())
            UwuClientConfig.saveToDisk()
            return true
        }
        return super.mouseDragged(click, offsetX, offsetY)
    }

    private fun updateSliderFromMouse(mouseX: Int) {
        val d = drag ?: return
        val s = d.second
        val t = (mouseX - dragTrackLeft).toDouble() / dragTrackWidth.toDouble().coerceAtLeast(1.0)
        val raw = s.min + t.coerceIn(0.0, 1.0) * (s.max - s.min)
        s.value = snapSlider(raw, s)
    }

    private fun snapSlider(value: Double, s: Setting.SliderSetting): Double {
        val range = s.max - s.min
        if (range <= 0) return s.min
        val steps = round((value - s.min) / s.step)
        return (s.min + steps * s.step).coerceIn(s.min, s.max)
    }

    override fun mouseScrolled(
        mouseX: Double,
        mouseY: Double,
        horizontalAmount: Double,
        verticalAmount: Double,
    ): Boolean {
        val mx = mouseX.toInt()
        val my = mouseY.toInt()
        val L = layout()
        if (mx >= L.contentX && mx < L.contentX + L.contentW && my >= L.contentY && my < L.contentY + L.contentH) {
            val tab = UwuClientConfig.selectedSidebar
            val max = when (tab) {
                is ClickGuiSidebar.Themes -> themeScrollMax()
                else -> contentScrollMax()
            }
            val cur = UwuClientConfig.getScroll(tab)
            UwuClientConfig.setScroll(tab, (cur - verticalAmount.toFloat() * 14f).coerceIn(0f, maxOf(0f, max)))
            UwuClientConfig.saveToDisk()
            return true
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)
    }

    private sealed class SidebarHit {
        data object Search : SidebarHit()
        data class CategoryRow(val category: ModuleCategory) : SidebarHit()
        data object Themes : SidebarHit()
    }

    private fun sidebarHit(L: ShellLayout, mx: Int, my: Int): SidebarHit? {
        if (mx < L.shellX || mx >= L.shellX + L.sidebarW) return null
        var rowY = L.sidebarListTop
        if (my >= rowY && my < rowY + SIDEBAR_ROW_H) return SidebarHit.Search
        rowY += SIDEBAR_ROW_H
        for (cat in UwuClientConfig.categoryOrder) {
            if (my >= rowY && my < rowY + SIDEBAR_ROW_H) return SidebarHit.CategoryRow(cat)
            rowY += SIDEBAR_ROW_H
        }
        if (my >= rowY && my < rowY + SIDEBAR_ROW_H) return SidebarHit.Themes
        return null
    }

    private fun sidebarCategoryHitIndex(L: ShellLayout, mx: Int, my: Int): Int? {
        if (mx < L.shellX || mx >= L.shellX + L.sidebarW) return null
        var rowY = L.sidebarListTop + SIDEBAR_ROW_H
        for (i in UwuClientConfig.categoryOrder.indices) {
            if (my >= rowY && my < rowY + SIDEBAR_ROW_H) return i
            rowY += SIDEBAR_ROW_H
        }
        return null
    }

    private fun searchFieldRect(L: ShellLayout): Rect? {
        if (UwuClientConfig.selectedSidebar !is ClickGuiSidebar.Search) return null
        val cx = L.contentX
        val cy = L.contentY
        val cw = L.contentW
        val fieldY = cy + PAD
        return Rect(cx + PAD, fieldY, cw - PAD * 2, SEARCH_FIELD_H)
    }

    private data class Rect(val x: Int, val y: Int, val w: Int, val h: Int)

    private fun chromaSpeedTrackRect(L: ShellLayout): Rect? {
        if (UwuClientConfig.selectedSidebar !is ClickGuiSidebar.Themes) return null
        val tr = MinecraftClient.getInstance().textRenderer
        val cy = L.contentY
        val cx = L.contentX
        val cw = L.contentW
        val scroll = effectiveScroll(ClickGuiSidebar.Themes).toInt()
        val labelY = cy + PAD
        val rows = (ClickGuiAccentPreset.entries.size + 2) / 3
        val chromaSectionY = labelY + 14 + rows * (THEME_SWATCH_H + THEME_GAP) + 8 - scroll
        val trackY = chromaSectionY + tr.fontHeight + 4
        return Rect(cx + PAD, trackY, cw - PAD * 2, 4)
    }

    private fun updateChromaSpeedFromMouse(mx: Int, track: Rect) {
        val t = (mx - track.x).toDouble() / track.w.toDouble().coerceAtLeast(1.0)
        UwuClientConfig.chromaSpeed = (0.2 + t.coerceIn(0.0, 1.0) * (5.0 - 0.2)).coerceIn(0.2, 5.0)
    }

    private fun listGeometry(): ListGeom {
        val L = layout()
        val cx = L.contentX
        val cw = L.contentW
        return when (UwuClientConfig.selectedSidebar) {
            is ClickGuiSidebar.Search -> {
                val fieldY = L.contentY + PAD
                val listTop = fieldY + SEARCH_FIELD_H + PAD
                val innerH = L.contentH - (listTop - L.contentY) - PAD
                ListGeom(cx + PAD, listTop, cw - PAD * 2, innerH)
            }
            is ClickGuiSidebar.Themes -> ListGeom(cx + PAD, L.contentY + PAD, cw - PAD * 2, L.contentH - PAD * 2)
            is ClickGuiSidebar.Category -> ListGeom(cx + PAD, L.contentY + PAD, cw - PAD * 2, L.contentH - PAD * 2)
        }
    }

    private data class ListGeom(val x: Int, val y: Int, val w: Int, val h: Int)

    private fun themeAt(L: ShellLayout, mx: Int, my: Int): ClickGuiAccentPreset? {
        if (UwuClientConfig.selectedSidebar !is ClickGuiSidebar.Themes) return null
        val cx = L.contentX
        val cy = L.contentY
        val cw = L.contentW
        val scroll = effectiveScroll(ClickGuiSidebar.Themes)
        val labelY = cy + PAD
        var y = labelY + 14
        val cols = 3
        val gap = THEME_GAP
        val cellW = (cw - PAD * 2 - gap * (cols - 1)) / cols
        ClickGuiAccentPreset.entries.forEachIndexed { index, p ->
            val col = index % cols
            val row = index / cols
            val x = cx + PAD + col * (cellW + gap)
            val yy = y + row * (THEME_SWATCH_H + gap) - scroll.toInt()
            if (mx >= x && mx < x + cellW && my >= yy && my < yy + THEME_SWATCH_H) return p
        }
        return null
    }

    private fun findModuleRow(mx: Int, my: Int): Module? {
        val g = listGeometry()
        val scroll = effectiveScroll()
        if (UwuClientConfig.selectedSidebar is ClickGuiSidebar.Themes) return null
        if (mx < g.x || mx >= g.x + g.w || my < g.y || my >= g.y + g.h) return null
        var y = g.y - scroll.toInt()
        for (mod in modulesForCurrentView()) {
            val h = cardHeight(mod)
            if (mx >= g.x && mx < g.x + g.w && my >= y && my < y + CARD_HEADER_BLOCK) {
                return mod
            }
            y += h
        }
        return null
    }

    private fun findBoolean(mx: Int, my: Int): Pair<Module, Setting.BooleanSetting>? {
        val g = listGeometry()
        val scroll = effectiveScroll()
        if (UwuClientConfig.selectedSidebar is ClickGuiSidebar.Themes) return null
        if (mx < g.x || mx >= g.x + g.w || my < g.y || my >= g.y + g.h) return null
        var y = g.y - scroll.toInt()
        for (mod in modulesForCurrentView()) {
            val bodyH = cardHeight(mod) - CARD_GAP
            if (my >= y && my < y + bodyH && mx >= g.x && mx < g.x + g.w) {
                var sy = y + CARD_HEADER_BLOCK
                if (isModuleSettingsShown(mod)) {
                    for (s in mod.settings) {
                        when (s) {
                            is Setting.BooleanSetting -> {
                                if (my >= sy && my < sy + BOOL_H && mx >= g.x + 4 && mx < g.x + g.w - 4) {
                                    return mod to s
                                }
                                sy += BOOL_H
                            }
                            is Setting.SliderSetting -> sy += SLIDER_H
                        }
                    }
                }
                return null
            }
            y += cardHeight(mod)
        }
        return null
    }

    private fun findSlider(mx: Int, my: Int): SliderHit? {
        val g = listGeometry()
        val scroll = effectiveScroll()
        if (UwuClientConfig.selectedSidebar is ClickGuiSidebar.Themes) return null
        if (mx < g.x || mx >= g.x + g.w || my < g.y || my >= g.y + g.h) return null
        var y = g.y - scroll.toInt()
        for (mod in modulesForCurrentView()) {
            val bodyH = cardHeight(mod) - CARD_GAP
            if (my >= y && my < y + bodyH && mx >= g.x && mx < g.x + g.w) {
                var sy = y + CARD_HEADER_BLOCK
                if (isModuleSettingsShown(mod)) {
                    for (s in mod.settings) {
                        when (s) {
                            is Setting.BooleanSetting -> sy += BOOL_H
                            is Setting.SliderSetting -> {
                                if (my >= sy && my < sy + SLIDER_H && mx >= g.x + 4 && mx < g.x + g.w - 4) {
                                    return SliderHit(mod, s, g.x + 8, g.w - 16)
                                }
                                sy += SLIDER_H
                            }
                        }
                    }
                }
                return null
            }
            y += cardHeight(mod)
        }
        return null
    }

    private data class SliderHit(val module: Module, val setting: Setting.SliderSetting, val trackLeft: Int, val trackWidth: Int)

    companion object {
        private const val SHELL_W_FRAC = 0.72f
        private const val SHELL_H_FRAC = 0.78f
        private const val SIDEBAR_FRAC = 0.30f
        private const val PAD = 10
        private const val LOGO_H = 36
        private const val SIDEBAR_ROW_H = 24
        private const val SEARCH_FIELD_H = 22
        private const val BOOL_H = 14
        private const val SLIDER_H = 22
        private const val CARD_GAP = 8
        private const val CARD_INNER_PAD = 8
        private const val CARD_HEADER_BLOCK = 44
        private const val THEME_SWATCH_H = 44
        private const val THEME_GAP = 8
        /** Rainbow speed label + slider under theme grid (room for title row + track + margin). */
        private const val THEME_CHROMA_EXTRA = 56
    }
}
