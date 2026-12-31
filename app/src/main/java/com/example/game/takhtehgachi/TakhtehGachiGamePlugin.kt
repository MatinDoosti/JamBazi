package com.example.game.takhtehgachi

import androidx.annotation.DrawableRes
import com.example.R
import com.example.core.gameapi.BuiltInGamePreset
import com.example.core.gameapi.ConfigValidationResult
import com.example.core.gameapi.GameCategory
import com.example.core.gameapi.GameConstants
import com.example.core.gameapi.GameGuideFa
import com.example.core.gameapi.GameMetadata
import com.example.core.gameapi.GamePresetTier
import com.example.core.gameapi.GameSettingSpec
import com.example.core.gameapi.GameUiSlotDescriptor
import com.example.core.gameapi.PlayerLimitSpec
import com.example.core.gameapi.PluginCapability
import com.example.core.gameapi.PluginReleaseStatus
import com.example.core.gameapi.SettingControlType
import com.example.core.gameapi.SettingOptionFa
import com.example.game.core.EngineBackedGamePlugin
import com.example.game.core.GameCommandCodec
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.GamePluginDescriptor
import com.example.game.core.GameSessionStateMachine
import com.example.game.core.HiddenStateSealerHook
import com.example.game.core.HpkeHiddenStateSealerHook
import com.example.game.core.toPluginDescriptor

/**
 * پلاگین رسمی بازی #۲۶: «تخته گچی» (`takhteh_gachi` / `JBTG`).
 * نوزدهمین بازی دارای وضعیت مخفی کاملاً مهروموم‌شده HPKE (انتخاب ۳ واژه و واژه فعال با پدینگ ثابت ۲۵۶ بایت).
 */
class TakhtehGachiGamePlugin(
    @DrawableRes cardImageRes: Int = R.drawable.bg_card_takhteh_gachi
) : EngineBackedGamePlugin<TakhtehGachiState, TakhtehGachiCommand> {

    override val metadata: GameMetadata = GameMetadata(
        id = TakhtehGachiConstants.GAME_ID,
        contractVersion = GameConstants.CORE_PLUGIN_CONTRACT_VERSION,
        configSchemaVersion = 1,
        stateSchemaVersion = 1,
        titleFa = "تخته گچی",
        shortDescriptionFa = "بازی نقاشی و حدس روی تخته گچی کلاسیک سبز یا مشکی! حالت تیمی با سرقت ۱۰ ثانیه‌ای یا انفرادی تایپی با موتور حدس ضدنشت فارسی و پخش زنده روان.",
        category = GameCategory.PARTY_ACTION,
        cardImageRes = cardImageRes,
        playerLimit = PlayerLimitSpec(
            minPlayers = TakhtehGachiConstants.MIN_PLAYERS,
            maxPlayers = TakhtehGachiConstants.MAX_PLAYERS,
            modeRestrictionsFa = "تیمی: ۴ تا ۱۲ نفر (۲ تیم) — انفرادی تایپی: ۳ تا ۱۰ نفر."
        ),
        guide = GameGuideFa(
            summaryFa = "نقاش یکی از ۳ واژه مهروموم‌شده (آسان ۱ / متوسط ۲ / سخت ۳) را می‌کشد و بقیه قبل از اتمام تایمر حدس می‌زنند!",
            objectiveFa = "کسب بیشترین امتیاز از طریق نقاشی گویا و حدس سریع واژگان و ضرب‌المثل‌های فارسی.",
            basicRulesFa = listOf(
                "در هر نوبت ۳ واژه آسان، متوسط و سخت صرفاً برای نقاش نمایش داده می‌شود.",
                "نقاش فقط ۱ بار می‌تواند واژه را تعویض کند (با ۱۰ ثانیه جریمه زمان).",
                "در ثانیه ۳۰ باقی‌مانده، یک حرف راهنما روی تخته ظاهر می‌شود.",
                "حدس درست یا نزدیک («نزدیک شدی!») هرگز در چت عمومی نمایش داده نمی‌شود.",
                "در حالت تیمی اگر زمان تمام شود، تیم حریف یک فرصت سرقت ۱۰ ثانیه‌ای دارد!",
                "نوشتن حرف یا عدد تقلب است و با رای اکثریت دور باطل می‌شود."
            ),
            howPlayersParticipateFa = "در نوبت خود با گچ‌های رنگی نقاشی بکشید و در نوبت دیگران روی گوشی تایپ کنید یا در تیم فریاد بزنید.",
            winConditionFa = "بیشترین امتیاز پس از پایان ۲ نوبت نقاشی هر بازیکن (قابل تنظیم ۱ تا ۳ نوبت).",
            playerCountExplanationFa = "مناسب ۳ تا ۱۲ نفر در شبکه محلی/آنلاین و ۴ تا ۱۲ نفر در حالت تیمی یک‌گوشی."
        ),
        settingSpecs = listOf(
            GameSettingSpec(
                key = TakhtehGachiConstants.KEY_MODE,
                titleFa = "حالت بازی",
                whatItDoesFa = "بین تیمی زنده، تیمی یک‌گوشی و انفرادی تایپی انتخاب کنید.",
                gameplayEffectFa = "تیمی دارای فرصت سرقت ۱۰ ثانیه‌ای است؛ انفرادی امتیاز ۱۰/۸/۶/۵ + ۲ دارد.",
                recommendedValueFa = "تیمی زنده",
                controlType = SettingControlType.SingleChoice(
                    options = TakhtehGachiMode.entries.map {
                        SettingOptionFa(it.wireCode, "${it.titleFa} — ${it.subtitleFa}")
                    }
                )
            ),
            GameSettingSpec(
                key = TakhtehGachiConstants.KEY_BOARD_THEME,
                titleFa = "پوسته تخته",
                whatItDoesFa = "ظاهر تخته گچی را انتخاب می‌کند.",
                gameplayEffectFa = "صرفاً بصری: سبز کلاسیک یا مشکی مدرن.",
                recommendedValueFa = "تخته سبز کلاسیک",
                controlType = SettingControlType.SingleChoice(
                    options = TakhtehGachiBoardTheme.entries.map { SettingOptionFa(it.wireCode, it.titleFa) }
                )
            ),
            GameSettingSpec(
                key = TakhtehGachiConstants.KEY_DRAW_DURATION_SEC,
                titleFa = "زمان نقاشی",
                whatItDoesFa = "مدت تایمر هر نوبت نقاشی.",
                gameplayEffectFa = "۶۰، ۹۰ یا ۱۲۰ ثانیه با آشکارسازی حرف راهنما در ثانیه ۳۰.",
                recommendedValueFa = "۹۰ ثانیه",
                controlType = SettingControlType.SingleChoice(
                    options = listOf(
                        SettingOptionFa("60", "۶۰ ثانیه (سریع)"),
                        SettingOptionFa("90", "۹۰ ثانیه (کلاسیک)"),
                        SettingOptionFa("120", "۱۲۰ ثانیه (آرام)")
                    )
                )
            ),
            GameSettingSpec(
                key = TakhtehGachiConstants.KEY_TURNS_PER_PLAYER,
                titleFa = "نوبت هر بازیکن",
                whatItDoesFa = "تعداد دفعاتی که هر نفر نقاش می‌شود.",
                gameplayEffectFa = "۱ نوبت سریع، ۲ نوبت استاندارد و ۳ نوبت ماراتن.",
                recommendedValueFa = "۲ نوبت",
                controlType = SettingControlType.SingleChoice(
                    options = listOf(
                        SettingOptionFa("1", "۱ نوبت"),
                        SettingOptionFa("2", "۲ نوبت"),
                        SettingOptionFa("3", "۳ نوبت")
                    )
                )
            ),
            GameSettingSpec(
                key = TakhtehGachiConstants.KEY_EARLY_HINT_60S,
                titleFa = "راهنمای زودهنگام ۶۰ ثانیه",
                whatItDoesFa = "در ثانیه ۶۰ یک حرف اضافه نیز نشان می‌دهد.",
                gameplayEffectFa = "بازی را برای جمع‌های خانوادگی روان‌تر می‌کند.",
                recommendedValueFa = "خاموش",
                controlType = SettingControlType.Toggle(onLabelFa = "فعال", offLabelFa = "خاموش")
            ),
            GameSettingSpec(
                key = TakhtehGachiConstants.KEY_CHEAT_PENALTY,
                titleFa = "جریمه ۱- برای تقلب",
                whatItDoesFa = "علاوه بر ابطال دور، ۱ امتیاز از نقاش متخلف کم می‌کند.",
                gameplayEffectFa = "در حالت حرفه‌ای بازدارندگی بیشتری دارد.",
                recommendedValueFa = "خاموش",
                controlType = SettingControlType.Toggle(onLabelFa = "فعال", offLabelFa = "خاموش")
            )
        ),
        capabilities = setOf(
            PluginCapability.HIDDEN_INFORMATION,
            PluginCapability.TIMED_PHASES,
            PluginCapability.TEAMS
        ),
        releaseStatus = PluginReleaseStatus.PRODUCTION_READY,
        builtInPresets = listOf(
            BuiltInGamePreset(
                tier = GamePresetTier.QUICK,
                labelFa = "سریع",
                hintFa = "۶۰ ثانیه، ۱ نوبت هر نفر، راهنمای ۶۰ ثانیه فعال",
                configOverrides = mapOf(
                    TakhtehGachiConstants.KEY_DRAW_DURATION_SEC to "60",
                    TakhtehGachiConstants.KEY_TURNS_PER_PLAYER to "1",
                    TakhtehGachiConstants.KEY_EARLY_HINT_60S to "true",
                    TakhtehGachiConstants.KEY_CHEAT_PENALTY to "false"
                )
            ),
            BuiltInGamePreset(
                tier = GamePresetTier.CLASSIC,
                labelFa = "کلاسیک",
                hintFa = "۹۰ ثانیه، ۲ نوبت هر نفر، تخته سبز با سرقت ۱۰ ثانیه",
                configOverrides = mapOf(
                    TakhtehGachiConstants.KEY_DRAW_DURATION_SEC to "90",
                    TakhtehGachiConstants.KEY_TURNS_PER_PLAYER to "2",
                    TakhtehGachiConstants.KEY_BOARD_THEME to TakhtehGachiBoardTheme.GREEN.wireCode,
                    TakhtehGachiConstants.KEY_EARLY_HINT_60S to "false",
                    TakhtehGachiConstants.KEY_CHEAT_PENALTY to "false"
                )
            ),
            BuiltInGamePreset(
                tier = GamePresetTier.PRO,
                labelFa = "حرفه‌ای",
                hintFa = "۱۲۰ ثانیه، ۳ نوبت، تخته مشکی، جریمه تقلب ۱-",
                configOverrides = mapOf(
                    TakhtehGachiConstants.KEY_DRAW_DURATION_SEC to "120",
                    TakhtehGachiConstants.KEY_TURNS_PER_PLAYER to "3",
                    TakhtehGachiConstants.KEY_BOARD_THEME to TakhtehGachiBoardTheme.BLACK.wireCode,
                    TakhtehGachiConstants.KEY_EARLY_HINT_60S to "false",
                    TakhtehGachiConstants.KEY_CHEAT_PENALTY to "true"
                )
            )
        )
    )

    override val uiSlotDescriptor: GameUiSlotDescriptor = GameUiSlotDescriptor(
        hasRulesOverview = true,
        hasCustomSetupPanel = true,
        supportsLocalPrivateDrafts = false
    )

    override val descriptor: GamePluginDescriptor = metadata.toPluginDescriptor(
        titleEn = "TakhtehGachi",
        descriptionEn = "Tactile chalkboard Draw & Guess game with Team Live, Team Pass-and-Play (+10s steal), Individual Typing (10/8/6/5 + 2), dual-channel JBSM live strokes + RDP-simplified JBTG Raft keyframes (<=8 KiB/turn), HPKE 256B padded word sealing, and anti-leak Persian fuzzy matching.",
        commandSchemaVersion = TakhtehGachiWireCodec.schemaVersion,
        requiresPrivateSealing = true
    )

    override val commandCodec: GameCommandCodec<TakhtehGachiCommand> = TakhtehGachiWireCodec

    override val hiddenStateSealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()

    override fun defaultConfig(): Map<String, String> = TakhtehGachiConfig().toRawConfigMap()

    override fun validateConfig(
        config: Map<String, String>,
        playerCount: Int
    ): ConfigValidationResult {
        val parsed = TakhtehGachiConfig.fromRawConfigMap(config).getOrElse {
            return ConfigValidationResult.Invalid(listOf("تنظیمات بازی «تخته گچی» نامعتبر است."))
        }
        return parsed.validate(playerCount)
    }

    override fun createSessionStateMachine(
        rawConfig: Map<String, String>,
        participants: List<GameParticipantSnapshot>,
        matchSeed: ByteArray
    ): GameSessionStateMachine<TakhtehGachiState, TakhtehGachiCommand> {
        val parsed = TakhtehGachiConfig.fromRawConfigMap(rawConfig).getOrElse { TakhtehGachiConfig() }
        val effective = when {
            participants.size < TakhtehGachiConstants.TEAM_MIN_PLAYERS && parsed.mode.isTeamMode ->
                parsed.copy(mode = TakhtehGachiMode.INDIVIDUAL_TYPING)
            participants.size > TakhtehGachiConstants.INDIVIDUAL_MAX_PLAYERS && !parsed.mode.isTeamMode ->
                parsed.copy(mode = TakhtehGachiMode.TEAM_LIVE)
            else -> parsed
        }
        return TakhtehGachiStateMachine(
            config = effective,
            initialParticipants = participants,
            matchSeed = matchSeed
        )
    }
}
