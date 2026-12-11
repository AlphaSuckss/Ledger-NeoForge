package com.github.quiltservertools.ledger.commands.parameters

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.config.SearchSpec
import com.mojang.brigadier.LiteralMessage
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.commands.CommandSourceStack
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.util.concurrent.CompletableFuture

private const val DATE_HINT_LENGTH = 2

class TimeParameter : SimpleParameter<Instant>() {
    private val units = listOf('s', 'm', 'h', 'd', 'w')
    private val presets = listOf("1h", "6h", "12h", "1d", "3d", "7d", "30d")
    private val durationRegex = Regex("([0-9]+[smhdw])+")
    private val dateRegex = Regex("([0-9]{4}-[0-9]{2}-[0-9]{2})(?:[t_]([0-9]{1,2}:[0-9]{2}))?")
    private val clockRegex = Regex("[0-9]{1,2}:[0-9]{2}")

    override fun parse(stringReader: StringReader): Instant {
        val start = stringReader.cursor
        while (stringReader.canRead() && stringReader.peek() != ' ') {
            stringReader.skip()
        }
        val input = stringReader.string.substring(start, stringReader.cursor).lowercase()

        val date = dateRegex.matchEntire(input)
        if (date != null) {
            var clock = date.groupValues[2].ifEmpty { null }
            if (clock == null) clock = readClock(stringReader)
            return parseDate(date.groupValues[1], clock, stringReader)
        }

        if (!durationRegex.matches(input)) {
            stringReader.cursor = start
            throw SimpleCommandExceptionType(LiteralMessage("Invalid time: $input")).createWithContext(stringReader)
        }

        return Instant.now().minus(parseDuration(input))
    }

    private fun readClock(stringReader: StringReader): String? {
        val rest = stringReader.remaining
        if (!rest.startsWith(' ')) return null
        val token = rest.substring(1).substringBefore(' ')
        if (!clockRegex.matches(token)) return null
        stringReader.cursor += token.length + 1
        return token
    }

    private fun parseDate(date: String, clock: String?, stringReader: StringReader): Instant {
        val zone: ZoneId = Ledger.config[SearchSpec.timeZone]
        return try {
            val day = LocalDate.parse(date)
            val time = if (clock != null) {
                val (hour, minute) = clock.split(':').map { it.toInt() }
                LocalTime.of(hour, minute)
            } else {
                LocalTime.MIDNIGHT
            }
            LocalDateTime.of(day, time).atZone(zone).toInstant()
        } catch (e: DateTimeParseException) {
            throw SimpleCommandExceptionType(LiteralMessage("Invalid date: $date")).createWithContext(stringReader)
        } catch (e: java.time.DateTimeException) {
            throw SimpleCommandExceptionType(LiteralMessage("Invalid time: $clock")).createWithContext(stringReader)
        }
    }

    @Suppress("MagicNumber")
    private fun parseDuration(input: String): Duration {
        var duration = Duration.ZERO
        for (time in Regex("([0-9]+)([smhdw])").findAll(input)) {
            val timeValue = time.groupValues[1].toLong()
            duration = when (time.groupValues[2]) {
                "s" -> duration.plusSeconds(timeValue)
                "m" -> duration.plusMinutes(timeValue)
                "h" -> duration.plusHours(timeValue)
                "d" -> duration.plusDays(timeValue)
                else -> duration.plusDays(timeValue * 7)
            }
        }
        return duration
    }

    override fun getSuggestions(
        context: CommandContext<CommandSourceStack>,
        builder: SuggestionsBuilder
    ): CompletableFuture<Suggestions> {
        val remaining = builder.remaining.lowercase()
        if (remaining.isEmpty()) {
            presets.forEach { builder.suggest(it) }
            return builder.buildFuture()
        }
        presets.filter { it.startsWith(remaining) && it != remaining }.forEach { builder.suggest(it) }
        val end = remaining.last()
        if (end in '0'..'9' && !remaining.contains('-')) {
            for (unit in units) builder.suggest(remaining + unit)
        }
        val today = LocalDate.now(Ledger.config[SearchSpec.timeZone]).toString()
        if (remaining.length >= DATE_HINT_LENGTH && today.startsWith(remaining) && today != remaining) {
            builder.suggest(today)
        }
        return builder.buildFuture()
    }
}
