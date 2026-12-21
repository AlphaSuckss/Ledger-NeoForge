package com.github.quiltservertools.ledger.compat.tensura

import com.github.quiltservertools.ledger.actionutils.ActionFactory
import com.github.quiltservertools.ledger.config.CompatSpec
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.logWarn
import com.github.quiltservertools.ledger.utility.Sources
import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.ServerTickEvent
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Proxy
import java.util.Locale

object TensuraCompat {
    const val SOURCE = "tensura"
    private const val THROTTLE_TICKS = 20L
    private const val SKILL_EVENTS = "io.github.manasmods.manascore.skill.api.SkillEvents"
    private const val ENTITY_EVENTS = "io.github.manasmods.tensura.event.TensuraEntityEvents"
    private const val TENSURA_SKILL_EVENTS = "io.github.manasmods.tensura.event.TensuraSkillEvents"

    private class Snapshot(val state: BlockState, val nbt: String?)

    private lateinit var pass: Any
    private val griefed = HashMap<Pair<Level, BlockPos>, Snapshot>()
    private val recent = HashMap<String, Long>()

    fun register() {
        pass = Class.forName("dev.architectury.event.EventResult").getMethod("pass").invoke(null)

        listen(SKILL_EVENTS, "UNLOCK_SKILL") { log(it[1], null, skillId(it[0]), "learn", null, true) }
        listen(SKILL_EVENTS, "REMOVE_SKILL") { log(it[1], null, skillId(it[0]), "forget", null, true) }
        listen(SKILL_EVENTS, "ACTIVATE_SKILL") { log(it[1], null, skillId(value(it[0])), "use", null, true) }
        listen(SKILL_EVENTS, "TOGGLE_SKILL") {
            val skill = value(it[0])
            val toggled = call(skill, "isToggled") as? Boolean
            log(it[1], null, skillId(skill), "toggle", toggled?.let { on -> if (on) "off" else "on" }, true)
        }
        listen(ENTITY_EVENTS, "NAMING_EVENT") { log(it[1], it[0], typeId(it[0]), "name", value(it[5]) as? String) }
        listen(ENTITY_EVENTS, "POSSESSION_EVENT") { log(it[1], it[0], typeId(it[0]), "possess", null) }
        listen(ENTITY_EVENTS, "ENERGY_DRAIN_EVENT") {
            val amount = value(it[4]) as? Double
            val type = value(it[2])?.toString()?.lowercase()
            log(it[1], it[0], typeId(it[0]), "drain", listOfNotNull(amount?.let { a -> "%.1f".format(Locale.ROOT, a) }, type).joinToString(" "))
        }
        listen(ENTITY_EVENTS, "AWAKENING_EVENT") { log(it[0], null, typeId(it[0]), "awaken", null) }
        listen(ENTITY_EVENTS, "INSTANT_TRANSMISSION_EVENT") {
            log(it[0], it[1], typeId(it[1]), "teleport", (value(it[2]) as? Vec3)?.let(::describe))
        }
        listen(ENTITY_EVENTS, "FORCE_MOVEMENT_EVENT") { log(it[0], it[1], typeId(it[1]), "force_move", skillId(it[2])?.toString()) }
        listen(ENTITY_EVENTS, "DIMENSION_TRAVEL_EVENT") {
            log(it[0], it[1], (it[2] as? ResourceKey<*>)?.location(), "dimension", null)
        }
        listen(TENSURA_SKILL_EVENTS, "SKILL_GRIEF_PRE") { beforeGrief(it) }
        listen(TENSURA_SKILL_EVENTS, "SKILL_GRIEF_POS") { afterGrief(it) }

        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post::class.java) {
            guard("TensuraCompat") {
                griefed.clear()
                if (recent.size > 1024) recent.clear()
            }
        }
    }

    private fun listen(owner: String, field: String, handler: (Array<Any?>) -> Unit) {
        try {
            val eventField = Class.forName(owner).getField(field)
            val listenerType = (eventField.genericType as ParameterizedType).actualTypeArguments[0] as Class<*>
            val listener = Proxy.newProxyInstance(listenerType.classLoader, arrayOf(listenerType)) { self, method, args ->
                when (method.name) {
                    "equals" -> self === args?.getOrNull(0)
                    "hashCode" -> System.identityHashCode(self)
                    "toString" -> "Ledger $field listener"
                    else -> {
                        if (LedgerSettings.flag(CompatSpec.tensura)) {
                            try {
                                handler(args ?: emptyArray())
                            } catch (_: Exception) {
                            }
                        }
                        pass
                    }
                }
            }
            Class.forName("dev.architectury.event.Event")
                .getMethod("register", Any::class.java)
                .invoke(eventField.get(null), listener)
        } catch (e: Exception) {
            logWarn("Tensura compat could not listen to $field", e)
        }
    }

    private fun call(target: Any?, method: String): Any? = target?.javaClass?.getMethod(method)?.invoke(target)

    private fun value(changeable: Any?): Any? =
        if (changeable != null && changeable.javaClass.name.endsWith(".Changeable")) call(changeable, "get") else changeable

    private fun skillId(skill: Any?): ResourceLocation? = call(skill, "getSkillId") as? ResourceLocation

    private fun typeId(entity: Any?): ResourceLocation? =
        (entity as? Entity)?.let { BuiltInRegistries.ENTITY_TYPE.getKey(it.type) }

    private fun describe(vec: Vec3) = "${vec.x.toInt()} ${vec.y.toInt()} ${vec.z.toInt()}"

    private fun log(actor: Any?, target: Any?, objectId: ResourceLocation?, kind: String, detail: String?, selfOnly: Boolean = false) {
        val source = actor as? Entity
        val subject = target as? Entity
        val anchor = subject ?: source ?: return
        val level = anchor.level()
        if (level.isClientSide) return
        if (selfOnly && source !is Player) return
        if (source !is Player && subject !is Player) return

        val key = "$kind:${source?.uuid}:${subject?.uuid}:$objectId"
        val last = recent[key]
        if (last != null && level.gameTime - last < THROTTLE_TICKS) return
        recent[key] = level.gameTime

        val action = TensuraActionType()
        action.pos = anchor.blockPosition()
        action.world = level.dimension().location()
        action.objectIdentifier = objectId ?: ResourceLocation.fromNamespaceAndPath(SOURCE, kind)
        action.oldObjectIdentifier = action.objectIdentifier
        if (source is Player) {
            action.sourceName = Sources.PLAYER
            action.sourceProfile = source.gameProfile
        } else {
            action.sourceName = source?.let { BuiltInRegistries.ENTITY_TYPE.getKey(it.type).path } ?: SOURCE
        }
        val details = listOfNotNull(
            subject?.takeIf { it !== source }?.name?.string,
            detail?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        action.extraData = kind + TensuraActionType.SEPARATOR + details
        ActionQueueService.addToQueue(action)
    }

    private fun griefPos(args: Array<Any?>): Pair<Level, BlockPos>? {
        val level = args.getOrNull(1) as? Level ?: return null
        if (level.isClientSide) return null
        val x = args.getOrNull(3) as? Double ?: return null
        val y = args.getOrNull(4) as? Double ?: return null
        val z = args.getOrNull(5) as? Double ?: return null
        return level to BlockPos.containing(x, y, z)
    }

    private fun beforeGrief(args: Array<Any?>) {
        val key = griefPos(args) ?: return
        val (level, pos) = key
        val nbt = level.getBlockEntity(pos)?.saveWithoutMetadata(level.registryAccess())?.asString
        griefed[key] = Snapshot(level.getBlockState(pos), nbt)
    }

    private fun afterGrief(args: Array<Any?>) {
        val key = griefPos(args) ?: return
        val before = griefed.remove(key) ?: return
        val (level, pos) = key
        val after = level.getBlockState(pos)
        if (after == before.state) return

        val player = args.getOrNull(2) as? Player
        val action = when {
            after.isAir -> ActionFactory.blockBreakAction(level, pos, before.state, SOURCE)
                .also { it.extraData = before.nbt }
            before.state.isAir -> ActionFactory.blockPlaceAction(level, pos, after, SOURCE, level.getBlockEntity(pos))
            else -> ActionFactory.blockChangeAction(level, pos, before.state, after, null, SOURCE, null)
                .also { it.extraData = before.nbt }
        }
        action.sourceProfile = player?.gameProfile
        ActionQueueService.addToQueue(action)
    }
}
