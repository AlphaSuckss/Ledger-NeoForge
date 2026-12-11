package com.github.quiltservertools.ledger.utility

import net.minecraft.core.HolderLookup
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.SignText

private const val SNIPPET_LENGTH = 40
private const val HOVER_LENGTH = 1500
private const val FRONT_TEXT = "front_text"
private const val BACK_TEXT = "back_text"

object TextLogging {
    fun signLines(tag: CompoundTag?, key: String, registries: HolderLookup.Provider): List<String> {
        if (tag == null || !tag.contains(key)) return emptyList()
        val text = SignText.DIRECT_CODEC.parse(
            registries.createSerializationContext(NbtOps.INSTANCE),
            tag.getCompound(key)
        ).result().orElse(null) ?: return emptyList()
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

    fun bookTitle(stack: ItemStack): String? = stack.get(DataComponents.WRITTEN_BOOK_CONTENT)?.title()?.raw()

    fun bookPages(stack: ItemStack): List<String>? {
        stack.get(DataComponents.WRITABLE_BOOK_CONTENT)?.let { content ->
            return content.pages().map { it.raw() }
        }
        stack.get(DataComponents.WRITTEN_BOOK_CONTENT)?.let { content ->
            return content.pages().map { it.raw().string }
        }
        return null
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
