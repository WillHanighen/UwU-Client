package xyz.cottageindustries.uwu_client.client.gui

import net.minecraft.client.gui.DrawContext

/** Panel fills with 1px border (Rise-like frames without custom GL round rects). */
object RoundedRect {

    fun fill(context: DrawContext, x: Int, y: Int, w: Int, h: Int, argb: Int) {
        if (w > 0 && h > 0) context.fill(x, y, x + w, y + h, argb)
    }

    fun panel(context: DrawContext, x: Int, y: Int, w: Int, h: Int, fillArgb: Int, borderArgb: Int) {
        if (w <= 2 || h <= 2) {
            fill(context, x, y, w, h, fillArgb)
            return
        }
        context.fill(x, y, x + w, y + h, borderArgb)
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, fillArgb)
    }
}
