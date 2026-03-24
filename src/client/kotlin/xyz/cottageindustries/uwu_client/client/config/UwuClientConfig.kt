package xyz.cottageindustries.uwu_client.client.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import xyz.cottageindustries.uwu_client.client.gui.ClickGuiAccentPreset
import xyz.cottageindustries.uwu_client.client.gui.ClickGuiSidebar
import xyz.cottageindustries.uwu_client.client.module.Module
import xyz.cottageindustries.uwu_client.client.module.ModuleCategory
import xyz.cottageindustries.uwu_client.client.module.ModuleRegistry
import xyz.cottageindustries.uwu_client.client.module.Setting
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.exists

/**
 * Persisted GUI layout + module toggles/settings. Loaded on first client tick (needs game dir).
 */
object UwuClientConfig {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val path = FabricLoader.getInstance().configDir.resolve("uwu_client").resolve("client.json")

    @Volatile
    var loaded: Boolean = false
        private set

    val categoryOrder: MutableList<ModuleCategory> = ModuleCategory.entries.toMutableList()

    /** Main panel: search, category, or themes. */
    var selectedSidebar: ClickGuiSidebar = ClickGuiSidebar.Category(ModuleCategory.COMBAT)

    var searchQuery: String = ""

    var accentPresetId: String = ClickGuiAccentPreset.CYAN.id

    /** Animation speed for [ClickGuiAccentPreset.CHROMA] (GUI + ArrayList). */
    var chromaSpeed: Double = 1.0

    /** Module names with settings expanded in the ClickGUI */
    val moduleSettingsExpanded: MutableSet<String> = mutableSetOf()

    /** Scroll offset for each content mode (SEARCH, THEMES, or category name). */
    val scrollContent: MutableMap<String, Float> = mutableMapOf()

    fun scrollKeyFor(sidebar: ClickGuiSidebar): String = sidebar.toPersistKey()

    fun getScroll(sidebar: ClickGuiSidebar): Float =
        scrollContent[scrollKeyFor(sidebar)] ?: 0f

    fun setScroll(sidebar: ClickGuiSidebar, value: Float) {
        scrollContent[scrollKeyFor(sidebar)] = value
    }

    fun loadFromDisk() {
        if (!path.parent.exists()) {
            path.parent.createDirectories()
        }
        if (!path.exists()) {
            for (m in ModuleRegistry.modules()) {
                moduleSettingsExpanded.add(m.name)
            }
            initScrollDefaults()
            saveToDisk()
            loaded = true
            return
        }
        try {
            val json = Files.readString(path)
            val dto = gson.fromJson(json, ConfigDto::class.java) ?: ConfigDto()
            applyDto(dto)
            applyPersistedSettingValues()
        } catch (_: Exception) {
            initScrollDefaults()
        }
        loaded = true
    }

    private fun initScrollDefaults() {
        scrollContent["SEARCH"] = 0f
        scrollContent["THEMES"] = 0f
        for (c in ModuleCategory.entries) {
            scrollContent[c.name] = 0f
        }
    }

    fun saveToDisk() {
        try {
            if (!path.parent.exists()) {
                path.parent.createDirectories()
            }
            val dto = buildDto()
            Files.writeString(path, gson.toJson(dto))
        } catch (_: Exception) {
            // ignore
        }
    }

    /** Setting values only — safe during early init. */
    fun applyPersistedSettingValues() {
        for (m in ModuleRegistry.modules()) {
            val snapshot = moduleSnapshots[m.name] ?: continue
            applySnapshotSettingsOnly(m, snapshot)
        }
    }

    /** Call once the client is running (e.g. first tick) so [Module.enabled] does not fire [Module.onEnable] too early. */
    fun applyPersistedEnabledStates() {
        for (m in ModuleRegistry.modules()) {
            val snapshot = moduleSnapshots[m.name] ?: continue
            if (snapshot.enabled != m.enabled) {
                m.enabled = snapshot.enabled
            }
        }
    }

    private val moduleSnapshots: MutableMap<String, ModuleSnapshotDto> = mutableMapOf()

    private fun applyDto(dto: ConfigDto) {
        val order = dto.categoryOrder?.mapNotNull { name ->
            runCatching { ModuleCategory.valueOf(name) }.getOrNull()
        }?.toMutableList() ?: mutableListOf()
        for (c in ModuleCategory.entries) {
            if (c !in order) order.add(c)
        }
        categoryOrder.clear()
        categoryOrder.addAll(order)

        selectedSidebar = dto.selectedSidebar?.let { ClickGuiSidebar.fromPersistKey(it) }
            ?: ClickGuiSidebar.Category(ModuleCategory.COMBAT)
        searchQuery = dto.searchQuery ?: ""
        accentPresetId = dto.accentPreset ?: ClickGuiAccentPreset.CYAN.id
        chromaSpeed = dto.chromaSpeed?.coerceIn(0.2, 5.0) ?: 1.0

        moduleSettingsExpanded.clear()
        dto.moduleSettingsExpanded?.let { moduleSettingsExpanded.addAll(it) }

        scrollContent.clear()
        dto.scrollContent?.forEach { (k, v) -> scrollContent[k] = v.toFloat() }
        dto.scrollY?.forEach { (k, v) ->
            if (k !in scrollContent) scrollContent[k] = v.toFloat()
        }
        for (k in listOf("SEARCH", "THEMES") + ModuleCategory.entries.map { it.name }) {
            if (k !in scrollContent) scrollContent[k] = 0f
        }

        moduleSnapshots.clear()
        dto.modules?.forEach { (name, snap) ->
            moduleSnapshots[name] = snap
        }
    }

    private fun buildDto(): ConfigDto {
        val modulesMap = LinkedHashMap<String, ModuleSnapshotDto>()
        for (m in ModuleRegistry.modules()) {
            modulesMap[m.name] = captureModuleSnapshot(m)
        }
        return ConfigDto(
            categoryOrder = categoryOrder.map { it.name },
            selectedSidebar = selectedSidebar.toPersistKey(),
            searchQuery = searchQuery,
            accentPreset = accentPresetId,
            chromaSpeed = chromaSpeed,
            moduleSettingsExpanded = moduleSettingsExpanded.toList(),
            scrollContent = scrollContent.mapValues { it.value.toDouble() },
            modules = modulesMap,
        )
    }

    private fun captureModuleSnapshot(m: Module): ModuleSnapshotDto {
        val booleans = LinkedHashMap<String, Boolean>()
        val sliders = LinkedHashMap<String, Double>()
        for (s in m.settings) {
            when (s) {
                is Setting.BooleanSetting -> booleans[s.name] = s.value
                is Setting.SliderSetting -> sliders[s.name] = s.value
            }
        }
        return ModuleSnapshotDto(
            enabled = m.enabled,
            booleans = booleans.takeIf { it.isNotEmpty() },
            sliders = sliders.takeIf { it.isNotEmpty() },
        )
    }

    private fun applySnapshotSettingsOnly(m: Module, snap: ModuleSnapshotDto) {
        for (s in m.settings) {
            when (s) {
                is Setting.BooleanSetting -> snap.booleans?.get(s.name)?.let { s.value = it }
                is Setting.SliderSetting -> snap.sliders?.get(s.name)?.let { s.value = it }
            }
        }
    }

    private data class ConfigDto(
        val categoryOrder: List<String>? = null,
        /** Legacy; ignored on save */
        val categoryExpanded: Map<String, Boolean>? = null,
        val moduleSettingsExpanded: List<String>? = null,
        /** Legacy scroll per category — migrated into scrollContent if present */
        val scrollY: Map<String, Double>? = null,
        val selectedSidebar: String? = null,
        val searchQuery: String? = null,
        val accentPreset: String? = null,
        val chromaSpeed: Double? = null,
        val scrollContent: Map<String, Double>? = null,
        val modules: Map<String, ModuleSnapshotDto>? = null,
    )

    private data class ModuleSnapshotDto(
        val enabled: Boolean = false,
        val booleans: Map<String, Boolean>? = null,
        val sliders: Map<String, Double>? = null,
    )
}
