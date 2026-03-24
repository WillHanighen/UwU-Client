package xyz.cottageindustries.uwu_client.client.module

object ModuleRegistry {
    private val all: MutableList<Module> = mutableListOf()

    fun register(module: Module) {
        all.add(module)
    }

    fun modules(): List<Module> = all

    fun byCategory(category: ModuleCategory): List<Module> =
        all.filter { it.category == category }.sortedBy { it.name }

    fun init() {
        if (all.isNotEmpty()) return

        register(
            object : Module(
                "Aura",
                ModuleCategory.COMBAT,
                "Attacks the nearest valid target within range.",
            ) {
                init {
                    settings.add(Setting.BooleanSetting("Target players", true))
                    settings.add(Setting.BooleanSetting("Target hostile mobs", true))
                    settings.add(Setting.BooleanSetting("Target passive mobs", false))
                    settings.add(Setting.BooleanSetting("Ignore invisible", true))
                    settings.add(Setting.BooleanSetting("Line of sight only", true))
                    settings.add(Setting.SliderSetting("Range", 4.2, 1.0, 8.0, 0.1))
                    settings.add(Setting.SliderSetting("Cooldown %", 95.0, 30.0, 100.0, 5.0))
                }
            },
        )
        register(
            object : Module(
                "NoHitDelay",
                ModuleCategory.COMBAT,
                "Reduces attack cooldown delay when enabled.",
            ) {
                init {
                    settings.add(Setting.SliderSetting("Delay ticks", 0.0, 0.0, 10.0, 1.0))
                }
            },
        )
        register(
            object : Module(
                "Fullbright",
                ModuleCategory.RENDER,
                "Overrides gamma for bright vision in darkness.",
            ) {
                init {
                    settings.add(Setting.SliderSetting("Gamma", 1.0, 0.0, 2.0, 0.05))
                    settings.add(Setting.BooleanSetting("Restore gamma on disable", true))
                }
            },
        )
        register(
            object : Module(
                "ESP",
                ModuleCategory.RENDER,
                "Draws entity hitbox outlines in the world.",
            ) {
                init {
                    settings.add(Setting.BooleanSetting("Target players", true))
                    settings.add(Setting.BooleanSetting("Target hostile mobs", true))
                    settings.add(Setting.BooleanSetting("Target passive mobs", true))
                    settings.add(Setting.BooleanSetting("Through walls", false))
                    settings.add(Setting.SliderSetting("Range", 128.0, 32.0, 256.0, 8.0))
                    settings.add(Setting.SliderSetting("Line width", 1.5, 0.5, 4.0, 0.1))
                }
            },
        )
        register(
            object : Module(
                "Flight",
                ModuleCategory.MOVEMENT,
                "Client-side flight assist in creative or survival.",
            ) {
                init {
                    settings.add(Setting.SliderSetting("Speed", 1.0, 0.1, 5.0, 0.1))
                    settings.add(Setting.SliderSetting("Horizontal factor", 1.0, 0.0, 2.0, 0.05))
                    settings.add(Setting.BooleanSetting("Vanilla kick safe", true))
                }
            },
        )
        register(
            object : Module(
                "Sprint",
                ModuleCategory.MOVEMENT,
                "Keeps sprint active under movement conditions.",
            ) {
                init {
                    settings.add(Setting.BooleanSetting("Keep sprint", true))
                    settings.add(Setting.BooleanSetting("Omni sprint", false))
                    settings.add(Setting.BooleanSetting("Allow while sneaking", false))
                }
            },
        )
        register(
            object : Module(
                "ClickGUI",
                ModuleCategory.RENDER,
                "Appearance and blur for this menu.",
            ) {
                init {
                    settings.add(Setting.SliderSetting("Animation speed", 14.0, 4.0, 28.0, 0.5))
                    settings.add(Setting.BooleanSetting("Blur background", true))
                }
            },
        )
        register(
            object : Module(
                "ArrayList",
                ModuleCategory.RENDER,
                "Top-right list of enabled modules; colors follow the Themes accent (Chroma = rainbow).",
                initialEnabled = true,
            ) {},
        )
    }
}
