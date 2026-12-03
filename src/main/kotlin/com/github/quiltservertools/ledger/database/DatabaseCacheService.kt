package com.github.quiltservertools.ledger.database

import com.google.common.cache.Cache
import com.google.common.cache.CacheBuilder
import net.minecraft.resources.ResourceLocation
import java.util.UUID

object DatabaseCacheService {
    val actionIdentifierKeys: Cache<String, Int> = CacheBuilder.newBuilder().build()

    val worldIdentifierKeys: Cache<ResourceLocation, Int> = CacheBuilder.newBuilder().build()

    val objectIdentifierKeys: Cache<ResourceLocation, Int> = CacheBuilder.newBuilder().build()

    val sourceKeys: Cache<String, Int> = CacheBuilder.newBuilder().build()

    val playerKeys: Cache<UUID, Int> = CacheBuilder.newBuilder().build()
}
