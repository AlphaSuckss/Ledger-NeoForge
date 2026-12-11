package com.github.quiltservertools.ledger.network.packet

import net.minecraft.network.FriendlyByteBuf
import net.minecraft.resources.ResourceLocation

interface LedgerPayload {
    fun write(buf: FriendlyByteBuf)

    fun id(): ResourceLocation
}
