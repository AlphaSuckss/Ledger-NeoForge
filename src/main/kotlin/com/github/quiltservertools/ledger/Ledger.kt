package com.github.quiltservertools.ledger

import com.github.quiltservertools.ledger.actionutils.ActionSearchParams
import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.actionutils.RollbackManager
import com.github.quiltservertools.ledger.api.ExtensionManager
import com.github.quiltservertools.ledger.api.LedgerApi
import com.github.quiltservertools.ledger.api.LedgerApiImpl
import com.github.quiltservertools.ledger.commands.registerCommands
import com.github.quiltservertools.ledger.compat.Compat
import com.github.quiltservertools.ledger.config.CONFIG_PATH
import com.github.quiltservertools.ledger.config.DatabaseSpec
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.listeners.registerBlockListeners
import com.github.quiltservertools.ledger.listeners.registerEntityListeners
import com.github.quiltservertools.ledger.listeners.registerPlayerListeners
import com.github.quiltservertools.ledger.listeners.registerWorldEventListeners
import com.github.quiltservertools.ledger.network.Networking
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.platform.ServerTranslations
import com.github.quiltservertools.ledger.registry.ActionRegistry
import com.github.quiltservertools.ledger.utility.Guard
import com.github.quiltservertools.ledger.utility.guard
import com.uchuhimo.konf.Config
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent
import net.neoforged.neoforge.event.server.ServerStoppedEvent
import net.neoforged.neoforge.event.TickEvent
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import org.jetbrains.exposed.sql.vendors.SQLiteDialect
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS
import java.nio.file.Files
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import com.github.quiltservertools.ledger.config.config as realConfig

@Mod(Ledger.MOD_ID)
object Ledger : CoroutineScope {
    const val MOD_ID = "ledger"
    private const val SETTINGS_REFRESH_TICKS = 20
    val DEFAULT_DATABASE = SQLiteDialect.dialectName

    @JvmStatic
    val api: LedgerApi = LedgerApiImpl

    val logger: Logger = LogManager.getLogger("Ledger")
    lateinit var config: Config
    lateinit var server: MinecraftServer
    val searchCache = ConcurrentHashMap<String, ActionSearchParams>()

    @JvmField
    val previewCache = ConcurrentHashMap<UUID, Preview>()

    val version: String by lazy {
        ModList.get().getModContainerById(MOD_ID).map { it.modInfo.version.toString() }.orElse("unknown")
    }

    override val coroutineContext: CoroutineContext = Dispatchers.Default + CoroutineName("Ledger") +
        CoroutineExceptionHandler { _, error -> Guard.report("a background task", error) }

    init {
        if (FMLEnvironment.dist.isDedicatedServer) {
            onInitializeServer()
        } else {
            logger.info("Ledger only runs on dedicated servers, it does nothing here")
        }
    }

    private fun onInitializeServer() {
        logInfo("Initializing Ledger $version")

        val configFile = FMLPaths.CONFIGDIR.get().resolve(CONFIG_PATH)
        if (!Files.exists(configFile)) {
            logInfo("No config file, Creating")
            checkNotNull(Ledger::class.java.getResourceAsStream("/$CONFIG_PATH")).use { Files.copy(it, configFile) }
        }
        realConfig.validateRequired()
        config = realConfig
        LedgerSettings.refresh()

        ServerTranslations.load()

        MOD_BUS.addListener(Networking::registerPayloads)
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent::class.java) { serverStarting(it.server) }
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent::class.java) { serverStopped(it.server) }
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent::class.java) { registerCommands(it.dispatcher) }
        NeoForge.EVENT_BUS.addListener(PermissionGatherEvent.Nodes::class.java, Permissions::gatherNodes)
        NeoForge.EVENT_BUS.addListener(TickEvent.ServerTickEvent::class.java) {
            guard("Ledger") {
                if (it.phase == TickEvent.Phase.END && it.server.tickCount % SETTINGS_REFRESH_TICKS == 0) LedgerSettings.refresh()
            }
        }
        RollbackManager.register()
    }

    private fun serverStarting(server: MinecraftServer) {
        this.server = server
        ExtensionManager.serverStarting(server)
        DatabaseManager.setup(ExtensionManager.getDataSource())
        DatabaseManager.ensureTables()

        ActionRegistry.registerDefaultTypes()
        initListeners()
        Compat.init()

        Ledger.launch {
            val idSet = setOf<ResourceLocation>()
                .plus(BuiltInRegistries.BLOCK.keySet())
                .plus(BuiltInRegistries.ITEM.keySet())
                .plus(BuiltInRegistries.ENTITY_TYPE.keySet())

            logInfo("Inserting ${idSet.size} registry keys into the database...")
            DatabaseManager.insertIdentifiers(idSet)
            logInfo("Registry insert complete")

            DatabaseManager.setupCache()
        }.invokeOnCompletion {
            ActionQueueService.start()
            Ledger.launch {
                try {
                    DatabaseManager.addMissingIndexes()
                    DatabaseManager.autoPurge()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logWarn("Database maintenance failed", e)
                }
            }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    private fun serverStopped(server: MinecraftServer) {
        runBlocking {
            try {
                withTimeout(config[DatabaseSpec.queueTimeoutMin].minutes) {
                    Ledger.launch {
                        while (ActionQueueService.size > 0) {
                            logInfo(
                                "Database is still busy. If you exit now data WILL be lost. " +
                                        "Actions in queue: ${ActionQueueService.size}"
                            )

                            delay(config[DatabaseSpec.queueCheckDelaySec].seconds)
                        }
                    }
                    ActionQueueService.drainAll()
                    logInfo("Successfully drained database queue")
                }
            } catch (e: TimeoutCancellationException) {
                logWarn(
                    "Database drain timed out. ${ActionQueueService.size} actions still in queue. Data may be lost."
                )
            }
        }
        DatabaseManager.close()
    }

    private fun initListeners() {
        registerWorldEventListeners()
        registerPlayerListeners()
        registerBlockListeners()
        registerEntityListeners()
    }

    fun identifier(path: String): ResourceLocation = ResourceLocation(MOD_ID, path)
}

fun logDebug(message: String) = Ledger.logger.debug(message)
fun logInfo(message: String) = Ledger.logger.info(message)
fun logWarn(message: String) = Ledger.logger.warn(message)
fun logWarn(message: String, throwable: Throwable) = Ledger.logger.warn(message, throwable)
fun logFatal(message: String) = Ledger.logger.warn(message)
