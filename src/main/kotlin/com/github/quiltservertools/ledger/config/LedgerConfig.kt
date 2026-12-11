package com.github.quiltservertools.ledger.config

import com.github.quiltservertools.ledger.config.util.IdentifierMixin
import com.uchuhimo.konf.Config
import com.uchuhimo.konf.source.toml
import net.minecraft.resources.ResourceLocation
import net.minecraftforge.fml.loading.FMLPaths

const val CONFIG_PATH = "ledger.toml"

val config: Config = Config {
    addSpec(DatabaseSpec)
    addSpec(SearchSpec)
    addSpec(ActionsSpec)
    addSpec(ColorSpec)
    addSpec(NetworkingSpec)
    addSpec(RollbackSpec)
    addSpec(DatabaseExtensionSpec)
    addSpec(CompatSpec)
}
    .apply { this.mapper.addMixIn(ResourceLocation::class.java, IdentifierMixin::class.java) }
    .from.toml.inputStream(checkNotNull(DatabaseSpec::class.java.getResourceAsStream("/$CONFIG_PATH")))
    .from.toml.watchFile(FMLPaths.CONFIGDIR.get().resolve(CONFIG_PATH).toFile())
    .from.env()
