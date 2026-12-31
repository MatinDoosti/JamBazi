package com.example.core.gameapi

/**
 * نتیجه ثبت یک پلاگین در [GameRegistry].
 */
sealed interface PluginRegistrationResult {
    data class Registered(val gameId: String) : PluginRegistrationResult
    data class DuplicateId(val gameId: String) : PluginRegistrationResult
    data class Rejected(
        val gameId: String,
        val errors: List<PluginVerificationError>
    ) : PluginRegistrationResult
}

/**
 * رجیستری مرکزی و اعتبارسنجی‌شده پلاگین‌های بازی.
 * فقط پلاگین‌های معتبر را ثبت می‌کند و در فهرست عمومی ([catalogGames]) صرفاً بازی‌های آماده انتشار را نمایش می‌دهد.
 */
class GameRegistry(
    private val verifier: PluginVerifier = PluginVerifier()
) {
    private val pluginsById = LinkedHashMap<String, GamePlugin>()

    fun register(plugin: GamePlugin): PluginRegistrationResult {
        val gameId = plugin.metadata.id
        if (pluginsById.containsKey(gameId)) {
            return PluginRegistrationResult.DuplicateId(gameId)
        }

        return when (val verification = verifier.verify(plugin)) {
            is PluginVerificationResult.Valid -> {
                pluginsById[gameId] = plugin
                PluginRegistrationResult.Registered(gameId)
            }
            is PluginVerificationResult.Invalid -> {
                PluginRegistrationResult.Rejected(gameId, verification.errors)
            }
        }
    }

    fun registerAll(plugins: Iterable<GamePlugin>): List<PluginRegistrationResult> {
        return plugins.map(::register)
    }

    fun findById(gameId: String): GamePlugin? = pluginsById[gameId]

    fun allVerifiedPlugins(): List<GamePlugin> = pluginsById.values.toList()

    /**
     * فهرست بازی‌های آماده نمایش برای کاربران نهایی.
     * پلاگین‌های آزمایشی ([PluginReleaseStatus.TEST_ONLY]) و مخفی ([PluginReleaseStatus.EXPERIMENTAL_HIDDEN])
     * هرگز در این فهرست ظاهر نمی‌شوند.
     */
    fun catalogGames(): List<GameMetadata> {
        return pluginsById.values
            .map { it.metadata }
            .filter { it.releaseStatus == PluginReleaseStatus.PRODUCTION_READY }
    }
}

/**
 * سازنده رجیستری تولیدی برنامه.
 * از فاز ۶ به بعد، پلاگین‌های آماده انتشار (نخستین بازی: «اسم فامیل») پس از عبور از [PluginVerifier]
 * در فهرست عمومی کاتالوگ ثبت می‌شوند.
 */
object DefaultGameRegistry {
    fun create(
        drawableResourceValidator: DrawableResourceValidator? = null
    ): GameRegistry {
        val registry = GameRegistry(
            PluginVerifier(drawableResourceValidator = drawableResourceValidator)
        )
        val plugins: List<GamePlugin> = listOf(
            com.example.game.esmfamil.EsmFamilGamePlugin(),
            com.example.game.dotsandboxes.DotsAndBoxesGamePlugin(),
            com.example.game.spy.SpyGamePlugin(),
            com.example.game.codenames.CodenamesGamePlugin(),
            com.example.game.uno.UnoGamePlugin(),
            com.example.game.haftkhabis.HaftKhabisGamePlugin(),
            com.example.game.chaharbarg.ChaharBargGamePlugin(),
            com.example.game.khafashi.KhafashiGamePlugin(),
            com.example.game.yogi.YogiGamePlugin(),
            com.example.game.hokm.HokmGamePlugin(),
            com.example.game.mensch.MenschGamePlugin(),
            com.example.game.mafia.MafiaGamePlugin(),
            com.example.game.pantomime.PantomimeGamePlugin(),
            com.example.game.snakesandladders.SnakesAndLaddersGamePlugin(),
            com.example.game.sheryadetnare.SherYadetNareGamePlugin(),
            com.example.game.tajershahr.TajerShahrGamePlugin(),
            com.example.game.chess.ChessGamePlugin(),
            com.example.game.battleship.BattleshipGamePlugin(),
            com.example.game.football.FootballGamePlugin(),
            com.example.game.bluff.BluffGamePlugin(),
            com.example.game.trivia.TriviaGamePlugin(),
            com.example.game.golyapooch.GolYaPoochGamePlugin(),
            com.example.game.daberna.DabernaGamePlugin(),
            com.example.game.kahroba.KahrobaGamePlugin(),
            com.example.game.dastehjoor.DastehJoorGamePlugin(),
            com.example.game.takhtehgachi.TakhtehGachiGamePlugin()
        )
        for (plugin in plugins) {
            val result = registry.register(plugin)
            check(result is PluginRegistrationResult.Registered) {
                "Failed to register built-in game plugin '${plugin.metadata.id}': $result"
            }
        }
        return registry
    }
}
