package xyz.cottageindustries.uwu_client.client.gui

import xyz.cottageindustries.uwu_client.client.module.ModuleCategory

/** What the main panel is showing: search, a category list, or theme swatches. */
sealed interface ClickGuiSidebar {
    data object Search : ClickGuiSidebar
    data object Themes : ClickGuiSidebar
    data class Category(val category: ModuleCategory) : ClickGuiSidebar

    fun toPersistKey(): String = when (this) {
        is Search -> "SEARCH"
        is Themes -> "THEMES"
        is Category -> category.name
    }

    companion object {
        fun fromPersistKey(key: String): ClickGuiSidebar = when (key) {
            "SEARCH" -> Search
            "THEMES" -> Themes
            else -> runCatching { Category(ModuleCategory.valueOf(key)) }.getOrElse { Category(ModuleCategory.COMBAT) }
        }
    }
}
