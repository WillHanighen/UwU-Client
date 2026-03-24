package xyz.cottageindustries.uwu_client.client

import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.minecraft.client.MinecraftClient
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.util.InputUtil
import org.lwjgl.glfw.GLFW
import xyz.cottageindustries.uwu_client.client.config.UwuClientConfig
import xyz.cottageindustries.uwu_client.client.gui.ArrayListHud
import xyz.cottageindustries.uwu_client.client.gui.ClickGuiScreen
import xyz.cottageindustries.uwu_client.client.module.ModuleRegistry
import xyz.cottageindustries.uwu_client.client.module.runtime.ModuleRuntime
import xyz.cottageindustries.uwu_client.client.module.runtime.TracersWorldRenderer

class Uwu_clientClient : ClientModInitializer {

    override fun onInitializeClient() {
        ModuleRegistry.init()
        UwuClientConfig.loadFromDisk()

        ArrayListHud.register()
        TracersWorldRenderer.register()

        val clickGuiKey = KeyBindingHelper.registerKeyBinding(
            KeyBinding(
                "key.uwu_client.clickgui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.MISC,
            ),
        )

        var appliedPersistedEnabled = false

        ClientTickEvents.END_CLIENT_TICK.register { client: MinecraftClient ->
            if (!appliedPersistedEnabled) {
                UwuClientConfig.applyPersistedEnabledStates()
                appliedPersistedEnabled = true
            }

            ModuleRuntime.onClientTick(client)

            while (clickGuiKey.wasPressed()) {
                if (client.currentScreen is ClickGuiScreen) {
                    client.setScreen(null)
                } else {
                    client.setScreen(ClickGuiScreen())
                }
            }
        }
    }
}
