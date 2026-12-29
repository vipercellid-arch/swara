package com.swara.music.modules

import android.content.Context
import android.net.Uri
import com.swara.music.module.AccountState
import com.swara.music.modules.web.FieldRange
import com.swara.music.module.MochyModule
import com.swara.music.module.ModuleArt
import com.swara.music.module.ModuleFeature
import com.swara.music.module.ModuleField
import com.swara.music.modules.skin.ActiveSkin
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight standalone registry (Swara v2.1.14):
 * Third-party, UI, and JS modules have been removed; Swara runs 100% natively on YouTube Music.
 */
sealed interface ModuleOrigin {
    data object BuiltIn : ModuleOrigin
    data class App(val packageName: String) : ModuleOrigin
    data class Web(val base: String) : ModuleOrigin
    data class File(val fileName: String) : ModuleOrigin
    data class Code(val fileName: String) : ModuleOrigin
}

sealed interface ModuleSource {
    data class Link(val base: String, val fingerprint: String) : ModuleSource
    data class Zip(val fileName: String) : ModuleSource
}

data class ModuleUpdate(
    val version: String? = null,
    val checkedAt: Long = 0L,
)

data class ModuleEntry(
    val module: MochyModule,
    val origin: ModuleOrigin,
    val enabled: Boolean,
    val picks: Map<String, String>,
    val account: AccountState,
    val fields: List<ModuleField> = emptyList(),
    val values: Map<String, String> = emptyMap(),
    val addedAt: Long? = null,
    val installedAt: Long? = null,
    val source: ModuleSource? = null,
    val update: ModuleUpdate? = null,
    val checkedAt: Long? = null,
    val coveredBy: String? = null,
    val ranges: Map<String, FieldRange> = emptyMap(),
) {
    val id: String get() = module.info.id
    val icon: String? get() = (module as? ModuleArt)?.icon
    val banner: String? get() = (module as? ModuleArt)?.banner
    val active: Boolean get() = enabled && account is AccountState.SignedIn
    fun adds(feature: ModuleFeature): Boolean = feature in module.adds
}

@Singleton
class ModuleRegistry @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs = context.getSharedPreferences("source_modules", Context.MODE_PRIVATE)
    private val _entries = MutableStateFlow<List<ModuleEntry>>(emptyList())
    val entries: StateFlow<List<ModuleEntry>> = _entries.asStateFlow()

    fun module(id: String): MochyModule? = null
    fun all(): List<MochyModule> = emptyList()
    fun isEnabled(id: String): Boolean = prefs.getBoolean("enabled_$id", id == SourceModules.YouTubeId)
    fun setEnabled(id: String, on: Boolean) {
        prefs.edit().putBoolean("enabled_$id", on).apply()
    }

    fun raise(id: String) = Unit
    fun picks(id: String): Map<String, String> = emptyMap()
    fun setPick(id: String, choiceId: String, optionId: String) = Unit
    fun fieldValues(id: String): Map<String, String> = emptyMap()
    fun setField(id: String, fieldId: String, value: String) = Unit
    fun setOrder(ids: List<String>) = Unit
    fun refresh() {
        _entries.value = emptyList()
    }

    sealed interface LinkCheck {
        data class Ready(
            val base: String?,
            val manifestText: String,
            val name: String,
            val adds: Set<ModuleFeature>,
            val alreadyAdded: Boolean,
            val from: String,
            val zip: Uri? = null,
            val zipRoot: String = "",
            val code: File? = null,
        ) : LinkCheck

        data object NotALink : LinkCheck
        data object Website : LinkCheck
        data object NotAModule : LinkCheck
        data object Unreachable : LinkCheck
        data object TooBig : LinkCheck
        data object NotAZip : LinkCheck
        data object Unsupported : LinkCheck
    }

    suspend fun check(link: String): LinkCheck = LinkCheck.Unsupported
    suspend fun checkZip(uri: Uri): LinkCheck = LinkCheck.Unsupported
    fun install(ready: LinkCheck.Ready): String? = null
    fun remove(id: String) = Unit
    suspend fun checkUpdates(force: Boolean = false, only: String? = null) = Unit
    suspend fun update(id: String): LinkCheck = LinkCheck.Unsupported
    fun readFile(uri: Uri, maxBytes: Int): Pair<String, ByteArray>? = null
}
