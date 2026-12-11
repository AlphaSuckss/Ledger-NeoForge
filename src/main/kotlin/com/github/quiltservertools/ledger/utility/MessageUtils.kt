package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actionutils.SearchResults
import com.github.quiltservertools.ledger.config.SearchSpec
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.network.Networking.hasNetworking
import com.github.quiltservertools.ledger.network.packet.action.ActionS2CPacket
import com.mojang.authlib.GameProfile
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.neoforged.neoforge.network.PacketDistributor
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlin.time.ExperimentalTime
import kotlin.time.toKotlinDuration

object MessageUtils {
    @OptIn(ExperimentalTime::class)
    suspend fun sendSearchResults(source: CommandSourceStack, results: SearchResults, header: Component) {
        if (source.hasPlayer() && source.playerOrException.hasNetworking()) {
            val player = source.playerOrException
            DatabaseManager.forEachSearchChunk(results.searchParams, results.page, results.pages) { actions ->
                actions.forEach { PacketDistributor.PLAYER.with(player).send(ActionS2CPacket(it)) }
            }
            return
        }

        source.sendSystemMessage(header)

        results.actions.forEach { actionType ->
            source.sendSystemMessage(actionType.getMessage(source))
        }

        source.sendSystemMessage(
            Component.translatable(
                "text.ledger.footer.search",
                    Component.translatable("text.ledger.footer.page_backward").setStyle(TextColorPallet.primaryVariant)
                        .withStyle {
                            if (results.page > 1) {
                                it.withHoverEvent(
                                    HoverEvent(
                                        HoverEvent.Action.SHOW_TEXT,
                                        Component.translatable("text.ledger.footer.page_backward.hover")
                                    )
                                ).withClickEvent(
                                    ClickEvent(ClickEvent.Action.RUN_COMMAND, "/ledger page ${results.page - 1}")
                                )
                            } else {
                                it.withColor(ChatFormatting.DARK_GRAY)
                            }
                        },
                    results.page.toString().literal().setStyle(TextColorPallet.primaryVariant),
                    results.pages.toString().literal().setStyle(TextColorPallet.primaryVariant),
                    Component.translatable("text.ledger.footer.page_forward").setStyle(TextColorPallet.primaryVariant)
                        .withStyle {
                            if (results.page < results.pages) {
                                it.withHoverEvent(
                                    HoverEvent(
                                        HoverEvent.Action.SHOW_TEXT,
                                        Component.translatable("text.ledger.footer.page_forward.hover")
                                    )
                                ).withClickEvent(
                                    ClickEvent(ClickEvent.Action.RUN_COMMAND, "/ledger page ${results.page + 1}")
                                )
                            } else {
                                it.withColor(ChatFormatting.DARK_GRAY)
                            }
                        }
                ).setStyle(TextColorPallet.primary)
        )
    }

    fun sendPlayerMessage(source: CommandSourceStack, results: List<PlayerResult>) {
        if (results.isEmpty()) {
            source.sendSystemMessage("error.ledger.command.no_results".translate().setStyle(TextColorPallet.primary))
            return
        }
        source.sendSystemMessage("text.ledger.header.search".translate().setStyle(TextColorPallet.secondary))
        results.forEach {
            source.sendSystemMessage(it.toText())
        }
    }

    fun warnBusy(source: CommandSourceStack) {
    }

    fun withSourceHover(text: MutableComponent, sourceName: String, profile: GameProfile?): MutableComponent {
        val hover = Component.translatable("text.ledger.source.hover.source", "@$sourceName".literal())
            .setStyle(TextColorPallet.light)
        if (profile != null) {
            val known = Ledger.server.profileCache?.get(profile.id)?.orElse(null)
            if (known != null) {
                hover.append("\n").append(Component.translatable("text.ledger.source.hover.player", known.name))
            } else {
                hover.append("\n").append(Component.translatable("text.ledger.source.hover.fake", profile.name))
            }
            if (known != null && known.name != profile.name) {
                hover.append("\n").append(Component.translatable("text.ledger.source.hover.logged_as", profile.name))
            }
            hover.append("\n").append(Component.translatable("text.ledger.source.hover.uuid", profile.id.toString()))
            hover.append("\n").append(Component.translatable("text.ledger.source.hover.copy"))
        }

        return text.withStyle {
            val style = it.withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))
            if (profile != null) {
                style.withClickEvent(ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, profile.id.toString()))
            } else {
                style
            }
        }
    }

    fun instantToText(time: Instant): MutableComponent {
        val duration = Duration.between(time, Instant.now()).toKotlinDuration()
        val text: MutableComponent = "".literal()

        duration.toComponents { days, hours, minutes, seconds, _ ->

            when {
                days > 0 -> text.append(days.toString()).append("d")
                hours > 0 -> text.append(hours.toString()).append("h")
                minutes > 0 -> text.append(minutes.toString()).append("m")
                else -> text.append(seconds.toString()).append("s")
            }
        }

        val message = Component.translatable("text.ledger.action_message.time_diff", text)

        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
        val timeMessage = formatter.format(time.atZone(Ledger.config[SearchSpec.timeZone])).literal()

        message.withStyle {
            it.withHoverEvent(
                HoverEvent(
                    HoverEvent.Action.SHOW_TEXT,
                    timeMessage
                )
            )
        }
        return message
    }
}
