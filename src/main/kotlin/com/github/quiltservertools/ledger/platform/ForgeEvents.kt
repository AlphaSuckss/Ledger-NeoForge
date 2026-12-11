package com.github.quiltservertools.ledger.platform

import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.eventbus.api.Event
import net.minecraftforge.eventbus.api.EventPriority

inline fun <reified T : Event> listen(priority: EventPriority = EventPriority.NORMAL, noinline handler: (T) -> Unit) {
    MinecraftForge.EVENT_BUS.addListener(priority, false, T::class.java) { handler(it) }
}
