package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.config.ActionsSpec
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.uchuhimo.konf.Item
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.level.Level
import java.util.UUID

private const val REDSTONE_TOUCH_TICKS = 30L
private const val REDSTONE_TOUCH_RANGE_SQR = 256.0
private const val MAX_REDSTONE_TOUCHES = 64

object LoggingContext {
    private data class RedstoneTouch(val player: UUID, val level: ResourceKey<Level>, val pos: BlockPos, val tick: Long)

    private val redstoneTouches = ArrayDeque<RedstoneTouch>()

    @JvmStatic
    var breaker: Player? = null

    @JvmStatic
    var brokenPart: BlockPos? = null

    @JvmStatic
    var sleeper: Player? = null

    @JvmStatic
    var dispensing: Boolean = false

    @JvmStatic
    var dispenserHandled: Boolean = false

    private fun enabled(item: Item<Boolean>) = LedgerSettings.flag(item)

    @JvmStatic
    fun signEdits() = enabled(ActionsSpec.trackSignEdits)

    @JvmStatic
    fun bookEdits() = enabled(ActionsSpec.trackBookEdits)

    @JvmStatic
    fun multiBlocks() = enabled(ActionsSpec.trackMultiBlocks)

    @JvmStatic
    fun pistons() = enabled(ActionsSpec.trackPistons)

    @JvmStatic
    fun fluidSolidify() = enabled(ActionsSpec.trackFluidSolidify)

    @JvmStatic
    fun farmlandTrample() = enabled(ActionsSpec.trackFarmlandTrample)

    @JvmStatic
    fun dispensers() = enabled(ActionsSpec.trackDispensers)

    @JvmStatic
    fun containerSpill() = enabled(ActionsSpec.trackContainerSpill)

    @JvmStatic
    fun fireSpread() = enabled(ActionsSpec.trackFireSpread)

    @JvmStatic
    fun fluidFlow() = enabled(ActionsSpec.trackFluidFlow)

    @JvmStatic
    fun automatedSource(): String {
        if (dispensing && dispensers()) {
            dispenserHandled = true
            return Sources.DISPENSER
        }
        return Sources.REDSTONE
    }

    @JvmStatic
    fun spillBreaker(): Player? = if (containerSpill()) breaker else null

    @JvmStatic
    fun isContainerBlacklisted(id: String?): Boolean {
        if (id == null) return false
        return LedgerSettings.containerBlacklist.contains(id)
    }

    @JvmStatic
    fun isMenuBlacklisted(menu: AbstractContainerMenu): Boolean {
        val type = runCatching { menu.type }.getOrNull() ?: return false
        return isContainerBlacklisted(BuiltInRegistries.MENU.getKey(type)?.toString())
    }

    @JvmStatic
    fun isBlockEntityBlacklisted(level: Level, pos: BlockPos): Boolean {
        val blockEntity = level.getBlockEntity(pos) ?: return false
        return isContainerBlacklisted(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.type)?.toString())
    }

    @JvmStatic
    fun recordRedstoneTouch(player: Player, level: Level, pos: BlockPos) {
        redstoneTouches.addLast(RedstoneTouch(player.uuid, level.dimension(), pos.immutable(), level.gameTime))
        while (redstoneTouches.size > MAX_REDSTONE_TOUCHES) {
            redstoneTouches.removeFirst()
        }
    }

    @JvmStatic
    fun findRedstoneActor(level: Level, pos: BlockPos): Player? {
        val now = level.gameTime
        val touch = redstoneTouches.lastOrNull {
            it.level == level.dimension() &&
                now - it.tick in 0..REDSTONE_TOUCH_TICKS &&
                it.pos.distSqr(pos) <= REDSTONE_TOUCH_RANGE_SQR
        } ?: return null
        return level.getPlayerByUUID(touch.player)
    }
}
