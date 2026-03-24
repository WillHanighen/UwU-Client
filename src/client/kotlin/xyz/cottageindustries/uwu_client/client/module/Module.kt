package xyz.cottageindustries.uwu_client.client.module

abstract class Module(
    val name: String,
    val category: ModuleCategory,
    val description: String = "",
    initialEnabled: Boolean = false,
) {
    val settings: MutableList<Setting> = mutableListOf()

    var enabled: Boolean = initialEnabled
        set(value) {
            if (field == value) return
            field = value
            if (value) onEnable() else onDisable()
        }

    open fun onEnable() {}
    open fun onDisable() {}

    fun toggle() {
        enabled = !enabled
    }
}
