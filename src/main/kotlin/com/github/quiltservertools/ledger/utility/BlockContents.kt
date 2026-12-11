package com.github.quiltservertools.ledger.utility

import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.Container
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.LecternBlockEntity
import net.minecraft.world.level.block.entity.SignBlockEntity
import net.minecraft.world.level.block.entity.SignText
import net.minecraft.world.level.block.entity.SignTextSlot

private const val PREVIEW_LENGTH = 120

object BlockContents {
    @JvmStatic
    fun snapshot(level: Level, blockEntity: BlockEntity?): BlockEntity? {
        if (blockEntity == null || level.isClientSide) return blockEntity
        return CommandBlockLogging.copy(level, blockEntity) ?: blockEntity
    }

    fun containerContents(container: Container): List<ItemStack> {
        val merged = mutableListOf<ItemStack>()
        for (slot in 0 until container.containerSize) {
            val stack = container.getItem(slot)
            if (stack.isEmpty) continue
            val existing = merged.firstOrNull { ItemStack.isSameItemSameComponents(it, stack) }
            if (existing != null) {
                existing.grow(stack.count)
            } else {
                merged.add(stack.copy())
            }
        }
        return merged
    }

    fun containerContents(level: Level, pos: BlockPos): List<ItemStack>? {
        val container = level.getBlockEntity(pos) as? Container ?: return null
        val state = level.getBlockState(pos)
        val stacks = containerContents(container).toMutableList()
        if (state.block is ChestBlock && state.hasProperty(ChestBlock.TYPE)) {
            val other = getOtherChestSide(state, pos)?.let { level.getBlockEntity(it) as? Container }
            if (other != null) {
                for (stack in containerContents(other)) {
                    val existing = stacks.firstOrNull { ItemStack.isSameItemSameComponents(it, stack) }
                    if (existing != null) existing.grow(stack.count) else stacks.add(stack)
                }
            }
        }
        return stacks
    }

    fun describe(level: Level, pos: BlockPos): List<Component> {
        val blockEntity = level.getBlockEntity(pos) ?: return listOf()
        return when (blockEntity) {
            is SignBlockEntity -> describeSign(blockEntity)
            is LecternBlockEntity -> describeBook(blockEntity.book)
            else -> describeContainer(level, pos)
        }
    }

    private fun describeContainer(level: Level, pos: BlockPos): List<Component> {
        val stacks = containerContents(level, pos) ?: return listOf()
        if (stacks.isEmpty()) {
            return listOf("text.ledger.inspect.contents.empty".translate().setStyle(TextColorPallet.light))
        }
        return stacks.map { itemLine(it) }
    }

    private fun describeSign(sign: SignBlockEntity): List<Component> {
        val lines = mutableListOf<Component>()
        signLine("text.ledger.inspect.contents.sign_front", sign.getText(SignTextSlot.FRONT))?.let { lines.add(it) }
        signLine("text.ledger.inspect.contents.sign_back", sign.getText(SignTextSlot.BACK))?.let { lines.add(it) }
        if (lines.isEmpty()) {
            lines.add("text.ledger.inspect.contents.sign_blank".translate().setStyle(TextColorPallet.light))
        }
        return lines
    }

    private fun signLine(key: String, text: SignText): Component? {
        val messages = text.getMessages(false).map { it.string }
        if (messages.all { it.isBlank() }) return null
        return Component.translatable(key, messages.joinToString(" | ").literal().setStyle(TextColorPallet.light))
            .setStyle(TextColorPallet.secondary)
    }

    private fun describeBook(book: ItemStack): List<Component> {
        if (book.isEmpty) {
            return listOf("text.ledger.inspect.contents.lectern_empty".translate().setStyle(TextColorPallet.light))
        }
        val lines = mutableListOf<Component>(itemLine(book))
        val written = book.get(DataComponents.WRITTEN_BOOK_CONTENT)
        val writable = book.get(DataComponents.WRITABLE_BOOK_CONTENT)
        val pages: List<String> = when {
            written != null -> {
                lines.add(
                    Component.translatable(
                        "text.ledger.inspect.contents.book_title",
                        written.title().raw().literal().setStyle(TextColorPallet.light),
                        written.author().literal().setStyle(TextColorPallet.light)
                    ).setStyle(TextColorPallet.secondary)
                )
                written.pages().map { it.raw().string }
            }
            writable != null -> writable.pages().map { it.raw() }
            else -> listOf()
        }
        if (pages.isNotEmpty()) {
            val preview = pages.first().replace('\n', ' ').let {
                if (it.length > PREVIEW_LENGTH) it.take(PREVIEW_LENGTH) + "..." else it
            }
            lines.add(
                Component.translatable(
                    "text.ledger.inspect.contents.book_pages",
                    pages.size.toString().literal().setStyle(TextColorPallet.light),
                    preview.literal().setStyle(TextColorPallet.light)
                ).setStyle(TextColorPallet.secondary)
            )
        }
        return lines
    }

    private fun itemLine(stack: ItemStack): MutableComponent =
        "${stack.count}x ".literal().setStyle(TextColorPallet.light)
            .append(
                stack.hoverName.copy().setStyle(TextColorPallet.secondaryVariant).withStyle {
                    it.withHoverEvent(HoverEvent.ShowItem(ItemStackTemplate(stack.item, stack.componentsPatch)))
                }
            )
}
