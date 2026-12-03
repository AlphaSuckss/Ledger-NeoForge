package com.github.quiltservertools.ledger.platform

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.logInfo
import com.github.quiltservertools.ledger.logWarn
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.server.level.ServerPlayer
import net.neoforged.fml.ModList
import java.nio.file.Files
import kotlin.io.path.extension
import kotlin.io.path.inputStream
import kotlin.io.path.nameWithoutExtension

/**
 * Ledger is server-side only, so players don't have its language files. On Fabric, server-translations-api
 * translated Ledger's messages on the server; this does the same on NeoForge.
 *
 * Messages to a player are rewritten in the player's language, as translatable text with a fallback:
 * clients that don't know the key (all of them, normally) show the fallback. The server console already gets
 * the English text, because NeoForge loads `assets/ledger/lang/en_us.json` into the server's language table.
 */
object ServerTranslations {
    private const val DEFAULT_LANGUAGE = Language.DEFAULT
    private var languages: Map<String, Map<String, String>> = emptyMap()
    private var keys: Set<String> = emptySet()

    fun load() {
        val loaded = mutableMapOf<String, Map<String, String>>()
        try {
            val dir = ModList.get().getModFileById(Ledger.MOD_ID).file.findResource("assets", Ledger.MOD_ID, "lang")
            Files.list(dir).use { files ->
                files.filter { it.extension == "json" }.forEach { file ->
                    val table = mutableMapOf<String, String>()
                    file.inputStream().use { Language.loadFromJson(it) { key, value -> table[key] = value } }
                    loaded[file.nameWithoutExtension] = table
                }
            }
        } catch (e: Exception) {
            logWarn("Couldn't load Ledger's language files", e)
        }
        languages = loaded
        keys = loaded[DEFAULT_LANGUAGE]?.keys ?: emptySet()
        logInfo("Loaded ${loaded.size} languages")
    }

    /** Returns [message] in [player]'s language, or [message] itself when it has no Ledger text. */
    @JvmStatic
    fun translate(message: Component, player: ServerPlayer): Component {
        if (keys.isEmpty() || !hasLedgerText(message)) return message
        val language = player.clientInformation().language().lowercase()
        val fallback = languages[DEFAULT_LANGUAGE].orEmpty()
        val table = languages[language] ?: languages.entries.firstOrNull {
            it.key.substringBefore('_') == language.substringBefore('_')
        }?.value ?: fallback
        return rewrite(message, table, fallback)
    }

    private fun hasLedgerText(component: Component): Boolean {
        val contents = component.contents
        if (contents is TranslatableContents) {
            if (contents.key in keys) return true
            if (contents.args.any { it is Component && hasLedgerText(it) }) return true
        }
        val hover = component.style.hoverEvent?.getValue(HoverEvent.Action.SHOW_TEXT)
        if (hover != null && hasLedgerText(hover)) return true
        return component.siblings.any { hasLedgerText(it) }
    }

    private fun rewrite(component: Component, table: Map<String, String>, fallback: Map<String, String>): Component {
        val contents = component.contents
        val copy: MutableComponent = if (contents is TranslatableContents) {
            val args = contents.args.map { if (it is Component) rewrite(it, table, fallback) else it }.toTypedArray()
            val text = table[contents.key] ?: fallback[contents.key]
            if (text != null) {
                Component.translatableWithFallback(contents.key, text, *args)
            } else {
                Component.translatableWithFallback(contents.key, contents.fallback, *args)
            }
        } else {
            MutableComponent.create(contents)
        }
        copy.style = rewrite(component.style, table, fallback)
        component.siblings.forEach { copy.append(rewrite(it, table, fallback)) }
        return copy
    }

    private fun rewrite(style: Style, table: Map<String, String>, fallback: Map<String, String>): Style {
        val hover = style.hoverEvent?.getValue(HoverEvent.Action.SHOW_TEXT) ?: return style
        return style.withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, rewrite(hover, table, fallback)))
    }
}
