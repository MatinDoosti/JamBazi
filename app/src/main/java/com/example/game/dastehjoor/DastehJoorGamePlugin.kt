package com.example.game.dastehjoor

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
 * پلاگین رسمی بازی #۲۵: «دسته‌جور» (`dasteh_joor` / `JBDJ`).
 * هجدهمین بازی با وضعیت مخفی کاملاً مهروموم‌شده HPKE (انتقال مستقیم کارت A → B).
 */
class DastehJoorGamePlugin(
    @DrawableRes cardImageRes: Int = R.drawable.bg_card_dasteh_joor
) : EngineBackedGamePlugin<DastehJoorState, DastehJoorCommand> {

    override val metadata: GameMetadata = GameMetadata(
        id = DastehJoorConstants.GAME_ID,
        contractVersion = GameConstants.CORE_PLUGIN_CONTRACT_VERSION,
        configSchemaVersion = 1,
        stateSchemaVersion = 1,
        titleFa = "دسته‌جور",
        shortDescriptionFa = "بازی پرهیجان پاس‌دادن کارت‌های دسته‌بندی‌شده و زدن سریع روی دست! بدون هیچ راهنمای خودکار: ۴ کارت هم‌دسته بساز، «دست!» بزن و بقیه بی‌صدا و بدون ویبره منتظر واکنش تو هستند.",
        category = GameCategory.CARD,
        cardImageRes = cardImageRes,
        playerLimit = PlayerLimitSpec(
            minPlayers = DastehJoorConstants.MIN_PLAYERS,
            maxPlayers = DastehJoorConstants.MAX_PLAYERS,
            modeRestrictionsFa = "۳ تا ۸ بازیکن (تک‌نفره با ربات، یک‌گوشی با صفحه لمسی چندلمسی، یا شبکه محلی و آنلاین)."
        ),
        guide = GameGuideFa(
            summaryFa = "هر بازیکن ۴ کارت از N دسته ایرانی دریافت می‌کند. کارت اضافی را بچرخانید، اولین نفری که ۴ کارت هم‌دسته ساخت دستی «دست!» می‌زند و بقیه باید فوراً «بزن رو دست!» را لمس کنند!",
            objectiveFa = "ساختن سریع‌تر ۴ کارت هم‌دسته و داشتن تندترین دست در لحظه اسلپ بدون فریب خوردن از بلوف.",
            basicRulesFa = listOf(
                "به تعداد بازیکنان (N)، دقیقاً N دسته × ۴ کارت در بازی پخش می‌شود و اگر کسی از ابتدا ۴تایی داشت خودکار بُر دوباره می‌خورد.",
                "در هر نوبت (تایمر ۱۰ ثانیه) یک کارت رد می‌کنید؛ کارتی که همین الان دریافت کردید را نمی‌توانید بلافاصله برگردانید.",
                "وقتی ۴ کارت هم‌دسته ساختید هیچ علامت یا لرزشی نمی‌گیرید! باید خودتان متوجه شوید و دکمه «دست!» را بزنید.",
                "دکمه «بزن رو دست!» روی گوشی بقیه کاملاً بی‌صدا و بدون ویبره ظاهر می‌شود؛ امتیاز دور N, N-2, N-3, ..., 0 است.",
                "در حالت بلوف می‌توانید الکی «دست!» بزنید: هر کس فریب بخورد ۱- می‌گیرد و اگر هیچ‌کس فریب نخورد خودتان ۱- می‌گیرید!"
            ),
            howPlayersParticipateFa = "یک کارت مجاز را انتخاب و پاس بدهید، با دیدن ۴ کارت هم‌دسته «دست!» را بزنید و با ظاهر شدن دکمه اسلپ بی‌درنگ رویش بکوبید.",
            winConditionFa = "کسب بیشترین مجموع امتیاز در پایان ۳، ۵ یا ۷ دور.",
            playerCountExplanationFa = "مناسب ۳ تا ۸ بازیکن در حالت تک‌نفره، یک‌گوشی با صفحه چندلمسی شعاعی، و شبکه محلی کاملاً محرمانه (HPKE)."
        ),
        settingSpecs = listOf(
            GameSettingSpec(
                key = DastehJoorConstants.KEY_MODE,
                titleFa = "حالت پاس",
                whatItDoesFa = "نحوه رد کردن کارت بین بازیکنان را تعیین می‌کند.",
                gameplayEffectFa = "کلاسیک به‌صورت نوبتی و سریع هم‌زمان همه با هم در یک لحظه می‌چرخانند.",
                recommendedValueFa = "کلاسیک نوبتی",
                controlType = SettingControlType.SingleChoice(
                    options = DastehJoorMode.entries.map {
                        SettingOptionFa(it.wireCode, "${it.titleFa} — ${it.subtitleFa}")
                    }
                )
            ),
            GameSettingSpec(
                key = DastehJoorConstants.KEY_BLUFF_ENABLED,
                titleFa = "حالت بلوف",
                whatItDoesFa = "اجازه می‌دهد بدون داشتن ۴تایی هم دکمه «دست!» بزنید.",
                gameplayEffectFa = "هر کس فریب بخورد ۱- می‌گیرد؛ اگر کسی نزند بلوف‌زن ۱- می‌گیرد.",
                recommendedValueFa = "خاموش",
                controlType = SettingControlType.Toggle(onLabelFa = "فعال", offLabelFa = "خاموش")
            ),
            GameSettingSpec(
                key = DastehJoorConstants.KEY_TURN_TIMER_SEC,
                titleFa = "تایمر پاس",
                whatItDoesFa = "حداکثر زمان مجاز برای انتخاب کارت خروجی.",
                gameplayEffectFa = "پس از پایان زمان، قدیمی‌ترین کارت مجاز خودکار پاس داده می‌شود.",
                recommendedValueFa = "۱۰ ثانیه",
                controlType = SettingControlType.SingleChoice(
                    options = listOf(
                        SettingOptionFa("8", "۸ ثانیه (تند)"),
                        SettingOptionFa("10", "۱۰ ثانیه (استاندارد)"),
                        SettingOptionFa("15", "۱۵ ثانیه (آرام)")
                    )
                )
            ),
            GameSettingSpec(
                key = DastehJoorConstants.KEY_TOTAL_ROUNDS,
                titleFa = "تعداد دور",
                whatItDoesFa = "تعداد دورهای مسابقه تا اعلام قهرمان.",
                gameplayEffectFa = "۳ دور برای بازی سریع، ۵ دور استاندارد و ۷ دور رقابتی.",
                recommendedValueFa = "۵ دور",
                controlType = SettingControlType.SingleChoice(
                    options = listOf(
                        SettingOptionFa("3", "۳ دور"),
                        SettingOptionFa("5", "۵ دور"),
                        SettingOptionFa("7", "۷ دور")
                    )
                )
            )
        ),
        capabilities = setOf(PluginCapability.HIDDEN_INFORMATION, PluginCapability.TIMED_PHASES),
        releaseStatus = PluginReleaseStatus.PRODUCTION_READY,
        builtInPresets = listOf(
            BuiltInGamePreset(
                tier = GamePresetTier.QUICK,
                labelFa = "سریع",
                hintFa = "پاس هم‌زمان، ۳ دور، تایمر ۸ ثانیه — پرشتاب و شاد!",
                configOverrides = mapOf(
                    DastehJoorConstants.KEY_MODE to DastehJoorMode.FAST_SIMULTANEOUS.wireCode,
                    DastehJoorConstants.KEY_BLUFF_ENABLED to "false",
                    DastehJoorConstants.KEY_TURN_TIMER_SEC to "8",
                    DastehJoorConstants.KEY_TOTAL_ROUNDS to "3"
                )
            ),
            BuiltInGamePreset(
                tier = GamePresetTier.CLASSIC,
                labelFa = "کلاسیک",
                hintFa = "نوبتی، ۵ دور، تایمر ۱۰ ثانیه — تجربه اصیل دورهمی",
                configOverrides = mapOf(
                    DastehJoorConstants.KEY_MODE to DastehJoorMode.CLASSIC.wireCode,
                    DastehJoorConstants.KEY_BLUFF_ENABLED to "false",
                    DastehJoorConstants.KEY_TURN_TIMER_SEC to "10",
                    DastehJoorConstants.KEY_TOTAL_ROUNDS to "5"
                )
            ),
            BuiltInGamePreset(
                tier = GamePresetTier.PRO,
                labelFa = "حرفه‌ای",
                hintFa = "بلوف فعال، ۷ دور، تایمر ۸ ثانیه — اوج هیجان و فریب!",
                configOverrides = mapOf(
                    DastehJoorConstants.KEY_MODE to DastehJoorMode.CLASSIC.wireCode,
                    DastehJoorConstants.KEY_BLUFF_ENABLED to "true",
                    DastehJoorConstants.KEY_TURN_TIMER_SEC to "8",
                    DastehJoorConstants.KEY_TOTAL_ROUNDS to "7"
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
        titleEn = "DastehJoor",
        descriptionEn = "High-adrenaline 3–8 player Persian Pig/Spoons category card-passing and silent slap game with HPKE A->B sealed card transfers, Classic/Fast/Bluff modes, custom categories, reaction bots, and multi-touch Pass-and-Play slap pad.",
        commandSchemaVersion = DastehJoorWireCodec.schemaVersion,
        requiresPrivateSealing = true
    )

    override val commandCodec: GameCommandCodec<DastehJoorCommand> = DastehJoorWireCodec

    override val hiddenStateSealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()

    override fun defaultConfig(): Map<String, String> = DastehJoorConfig().toRawConfigMap()

    override fun validateConfig(
        config: Map<String, String>,
        playerCount: Int
    ): ConfigValidationResult {
        val parsed = DastehJoorConfig.fromRawConfigMap(config).getOrElse {
            return ConfigValidationResult.Invalid(listOf("تنظیمات بازی «دسته‌جور» نامعتبر است."))
        }
        return parsed.validate(playerCount)
    }

    override fun createSessionStateMachine(
        rawConfig: Map<String, String>,
        participants: List<GameParticipantSnapshot>,
        matchSeed: ByteArray
    ): GameSessionStateMachine<DastehJoorState, DastehJoorCommand> {
        val parsed = DastehJoorConfig.fromRawConfigMap(rawConfig).getOrElse { DastehJoorConfig() }
        return DastehJoorStateMachine(
            config = parsed,
            initialParticipants = participants,
            matchSeed = matchSeed
        )
    }
}
