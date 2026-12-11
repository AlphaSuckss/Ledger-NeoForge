package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.TextLogging
import com.github.quiltservertools.ledger.utility.literal
import com.github.quiltservertools.ledger.utility.parseItemStack
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.TagParser
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.world.item.ItemStack

class BookEditActionType : AbstractActionType() {
    override val identifier = "book-edit"

    override fun getTranslationType() = "item"

    private fun stack(key: String, registries: HolderLookup.Provider): ItemStack {
        val tag = extraData?.let { runCatching { TagParser.parseCompoundFully(it) }.getOrNull() } ?: return ItemStack.EMPTY
        val book = tag.getCompound(key).orElse(null) ?: return ItemStack.EMPTY
        return parseItemStack(registries, book)
    }

    override fun getObjectMessage(source: CommandSourceStack): Component {
        val registries = source.server.registryAccess()
        val oldStack = stack(OLD_BOOK, registries)
        val newStack = stack(NEW_BOOK, registries)
        val oldPages = TextLogging.bookPages(oldStack) ?: emptyList()
        val newPages = TextLogging.bookPages(newStack) ?: emptyList()

        val hover = Component.literal("")
            .append(Component.translatable("text.ledger.book.old").append("\n"))
            .append(TextLogging.pagesText(oldPages).literal())
            .append("\n\n")
            .append(Component.translatable("text.ledger.book.new").append("\n"))
            .append(TextLogging.pagesText(newPages).literal())

        val title = TextLogging.bookTitle(newStack)
        val message = if (title != null) {
            Component.translatable("text.ledger.book.signed", title, newPages.size)
        } else {
            val page = (0 until maxOf(oldPages.size, newPages.size))
                .firstOrNull { oldPages.getOrNull(it) != newPages.getOrNull(it) } ?: 0
            Component.translatable(
                "text.ledger.book.edited",
                page + 1,
                TextLogging.snippet(oldPages.getOrNull(page)),
                TextLogging.snippet(newPages.getOrNull(page))
            )
        }

        return message.setStyle(TextColorPallet.secondaryVariant).withStyle {
            it.withHoverEvent(HoverEvent.ShowText(hover))
        }
    }

    companion object {
        const val OLD_BOOK = "old"
        const val NEW_BOOK = "new"
    }
}
