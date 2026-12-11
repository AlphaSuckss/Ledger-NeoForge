package com.github.quiltservertools.ledger.utility

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.WritableBookItem
import net.minecraft.world.item.WrittenBookItem
import net.minecraft.world.level.block.entity.SignText

private const val SNIPPET_LENGTH = 40
private const val HOVER_LENGTH = 1500
private const val FRONT_TEXT = "front_text"
private const val BACK_TEXT = "back_text"

object TextLogging {
    fun signLines(tag: CompoundTag?, key: String, registries: HolderLookup.Provider): List<String> {
        if (tag == null || !tag.contains(key)) return emptyList()
        val text = SignText.DIRECT_CODEC.parse(NbtOps.INSTANCE, tag.getCompound(key))
            .result().orElse(null) ?: return emptyList()
        return text.getMessages(false).map { it.string }
    }

    private fun joinLines(lines: List<String>) = lines.filter { it.isNotBlank() }.joinToString(" | ")

    fun signSummary(tag: CompoundTag?, registries: HolderLookup.Provider): MutableComponent {
        val front = joinLines(signLines(tag, FRONT_TEXT, registries))
        val back = joinLines(signLines(tag, BACK_TEXT, registries))
        val frontText = if (front.isEmpty()) {
            Component.translatable("text.ledger.sign.empty")
        } else {
            "\"$front\"".literal()
        }
        if (back.isEmpty()) return frontText.setStyle(TextColorPallet.secondaryVariant)

        return Component.translatable("text.ledger.sign.back", frontText, "\"$back\"".literal())
            .setStyle(TextColorPallet.secondaryVariant)
    }

    private const val TITLE = "title"
    private const val AUTHOR = "author"
    private const val PAGES = "pages"

    fun bookTitle(stack: ItemStack): String? {
        if (stack.item !is WrittenBookItem) return null
        val tag = stack.tag ?: return null
        return if (tag.contains(TITLE, Tag.TAG_STRING.toInt())) tag.getString(TITLE) else null
    }

    fun bookAuthor(stack: ItemStack): String = stack.tag?.getString(AUTHOR) ?: ""

    private fun rawPages(stack: ItemStack): List<String> {
        val list = stack.tag?.getList(PAGES, Tag.TAG_STRING.toInt()) ?: return emptyList()
        return (0 until list.size).map { list.getString(it) }
    }

    fun bookPages(stack: ItemStack): List<String>? = when (stack.item) {
        is WritableBookItem -> rawPages(stack)
        is WrittenBookItem -> rawPages(stack).map { page ->
            runCatching { Component.Serializer.fromJson(page)?.string }.getOrNull() ?: page
        }
        else -> null
    }

    fun snippet(text: String?): String {
        val flat = (text ?: "").replace('\n', ' ').trim()
        val short = if (flat.length > SNIPPET_LENGTH) flat.take(SNIPPET_LENGTH) + "..." else flat
        return "\"$short\""
    }

    fun pagesText(pages: List<String>): String {
        val text = pages.mapIndexed { index, page -> "${index + 1}: $page" }.joinToString("\n")
        return if (text.length > HOVER_LENGTH) text.take(HOVER_LENGTH) + "..." else text
    }

    fun bookHover(stack: ItemStack): Component? {
        val pages = bookPages(stack) ?: return null
        val text = Component.literal("")
        bookTitle(stack)?.let { text.append("$it\n".literal()) }
        text.append(pagesText(pages).literal())
        return text
    }

    fun bookTextButton(stack: ItemStack): Component? {
        val hover = bookHover(stack) ?: return null
        return Component.translatable("text.ledger.book.text")
            .setStyle(TextColorPallet.secondary)
            .withStyle { it.withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, hover)) }
    }
}
