package xyz.cottageindustries.uwu_client.client.module

sealed class Setting(val name: String) {

    class BooleanSetting(name: String, var value: Boolean) : Setting(name)

    class SliderSetting(
        name: String,
        var value: Double,
        val min: Double,
        val max: Double,
        val step: Double = 0.05,
    ) : Setting(name)
}
