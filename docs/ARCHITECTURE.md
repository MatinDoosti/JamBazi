# معماری فنی «جمع‌بازی» (JamBazi)

این سند منبع زنده معماری پروژه است و تصمیم‌های نهایی‌شده در فاز ۰ را همراه با مرز پیاده‌سازی هر فاز مستند می‌کند.

## ۱. هویت محصول و اصول پایه

- **نام رسمی فارسی برنامه:** جمع‌بازی (`app_name = جمع‌بازی`)
- **زبان و چیدمان:** تماماً فارسی (بدون رابط کاربری انگلیسی و بدون دکمه تغییر زبان)، با چیدمان راست‌به‌چپ اجباری (`LocalLayoutDirection provides LayoutDirection.Rtl`) مستقل از تنظیمات زبان دستگاه.
- **عملکرد کاملاً آفلاین:** بدون وابستگی به اینترنت، سرور ابری، حساب کاربری یا دانلود فونت و تصویر از شبکه. فونت فارسی `Vazirmatn` و دارایی‌های گرافیکی WebP به‌صورت محلی در APK قرار می‌گیرند.
- **سقف ظرفیت اتاق:** حداکثر **۱۲ بازیکن** (شامل سازنده اتاق و هماهنگ‌کننده فنی نامرئی). هر بازی می‌تواند سقف پایین‌تری درون بازه `۲..۱۲` تعریف کند.
- **پلتفرم هدف:** Android native با Kotlin، Jetpack Compose و Material 3 (`minSdk = 24`, `targetSdk = 36`, `namespace = com.example`, `applicationId = com.aistudio.jambazi.kqvmpx`).

## ۲. ساختار پیاده‌سازی‌شده در فاز ۱

در فاز ۱ تنها پوسته پایه فارسی و قرارداد ماژولار پلاگین‌ها پیاده‌سازی شده است:

- `com.example.core.util.PersianDigits`: تبدیل ارقام لاتین به ارقام فارسی (`۰-۹`) و قالب‌بندی بازه تعداد بازیکنان.
- `com.example.core.gameapi`:
  - `GameConstants`: سقف ۱۲ بازیکن، حداقل ۲ بازیکن، نسخه قرارداد پلاگین (`CORE_PLUGIN_CONTRACT_VERSION = 1`) و الگوی شناسه فنی بازی.
  - `GameCategory`: دسته‌بندی فارسی بازی‌ها.
  - `GameMetadata`, `PlayerLimitSpec`, `GameGuideFa`, `GameSettingSpec`, `SettingControlType`, `PluginCapability`, `PluginReleaseStatus`.
  - `GamePlugin`: قرارداد ماژولار پلاگین (فراداده، تنظیمات پیش‌فرض، اعتبارسنجی تنظیمات، مهاجرت نسخه پیکربندی، توصیفگر جایگاه‌های UI و قلاب‌های چرخه حیات).
  - `DrawableResourceValidator`: رابط مستقل از UI برای بررسی وجود واقعی منبع drawable کارت بازی در لایه اندروید (`AndroidDrawableResourceValidator`).
  - `PluginVerifier`: اعتبارسنج سخت‌گیرانه قرارداد پلاگین (بررسی شناسه، نسخه قرارداد، بازه ۲ تا ۱۲ نفر، تکمیل بودن راهنما و تنظیمات فارسی، بررسی وجود منبع تصویر از طریق `DrawableResourceValidator` در صورت تزریق، و بررسی اعتبار تنظیمات پیش‌فرض برای **تمامی** تعداد بازیکنان پشتیبانی‌شده از `minPlayers` تا `maxPlayers` با گزارش دقیق `affectedPlayerCount`).
  - `GameRegistry` و `DefaultGameRegistry`: ثبت اعتبارسنجی‌شده، جلوگیری از شناسه تکراری و فیلتر کردن فهرست عمومی فقط برای پلاگین‌های `PRODUCTION_READY`.
- `com.example.core.resources.AndroidDrawableResourceValidator`: بررسی ایمن وجود و نوع واقعی `drawable` بدون ایجاد کرش در زمان اجرا.
- `com.example.ui`:
  - `theme/`: پالت رنگی روشن و تیره، فونت ایستای تک‌وزنی محلی `Vazirmatn` (`R.font.vazirmatn` با `OS/2 usWeightClass = 400` و ثبت صادقانه تنها برای `FontWeight.Normal`)، شکل‌ها و `JamBaziTheme` با قفل RTL.
  - `components/`: `PhaseBoundaryDialog` و `SafeGameArtworkImage` (نمایش ایمن تصویر بازی همراه با جایگزین گرافیکی در صورت نامعتبر بودن شناسه منبع).
  - `home/`: `HomeUiState`، `HomeViewModel` و `HomeScreen` (بنر محلی WebP، دکمه‌های «ساخت اتاق» و «پیوستن به اتاق» با دیالوگ شفاف‌ساز فاز ۱، فهرست پویا و وضعیت خالی استاندارد).
  - `settings/`: `SettingsScreen` (انتخاب پوسته روشن/تیره/سیستم و اطلاعات آفلاین، بدون تغییر زبان، همراه با `BackHandler`).
  - `gamedetail/`: `GameDetailScreen` (صفحه خودتوصیف قوانین و تنظیمات فارسی آماده برای پلاگین‌های آینده).

## ۲.۱ سیاست پشتیبان‌گیری اندروید (Android Backup Policy — STRICT_PRIVACY)

پیش از ورود به فاز ۲ (ذخیره‌سازی محلی Room/DataStore) و فازهای امنیتی بعدی، سیاست «عدم پشتیبان‌گیری پیش‌فرض» روی تمام نسخه‌های پشتیبانی‌شده اندروید (`API 24..36`) اعمال شده است:

- **مانیفست (`AndroidManifest.xml`):** ویژگی `android:allowBackup="false"` فعال شده و فایل‌های صریح `@xml/backup_rules` و `@xml/data_extraction_rules` به برنامه متصل هستند.
- **اندروید ۷ تا ۱۱ (`res/xml/backup_rules.xml`):** تمامی دامنه‌ها (`root`، `file`، `database`، `sharedpref` و `external`) از پشتیبان‌گیری خودکار ابری مستثنا (`<exclude>`) شده‌اند.
- **اندروید ۱۲ به بالا (`res/xml/data_extraction_rules.xml`):** تمامی دامنه‌ها (`root`، `file`، `database`، `sharedpref` و `external`) هم در `<cloud-backup>` و هم در `<device-transfer>` مستثنا شده‌اند تا انتقال مستقیم بین دستگاه‌ها نیز داده‌های حساس را کپی نکند.
- **داده‌های محافظت‌شده (از فازهای ۲ به بعد):** پایگاه‌داده‌های Room، پیش‌نویس‌های خصوصی بازیکن، وضعیت مخفی بازی، کلیدها و keysetهای رمزنگاری و مواد امنیتی اتاق هرگز وارد پشتیبان ابری یا انتقال مستقیم دستگاه نمی‌شوند.
- **مرز امنیتی:** سیاست پشتیبان‌گیری اندروید صرفاً از استخراج خودکار از طریق سرویس‌های Backup و Device-to-Device Transfer جلوگیری می‌کند و **در برابر دستگاه‌های روت‌شده، دسترسی فیزیکی عمیق یا سیستم‌عامل آسیب‌دیده محافظت ایجاد نمی‌کند**.

## ۲.۲ پیش‌نیازهای ساخت و Gradle Wrapper

- پوشه ریشه شامل مجموعه کامل Wrapper رسمی Gradle `9.3.1` است: `gradlew` (اجرایی)، `gradlew.bat` (ویندوز)، `gradle/wrapper/gradle-wrapper.jar` و `gradle/wrapper/gradle-wrapper.properties`.
- پیکربندی `signingConfigs` در `app/build.gradle.kts` (`debugConfig` و `release`) به‌دلیل الزام سازگاری محیط میزبان بدون تغییر حفظ شده است؛ در ساخت‌های مستقل محلی بیرون از محیط میزبان، وجود فایل `debug.keystore` در ریشه پروژه (یا استفاده از پیکربندی امضای دیباگ محلی توسعه‌دهنده) مورد نیاز است. کلیدهای خصوصی و keystoreها هرگز در Git کامیت نمی‌شوند.

## ۲.۳ لایه ذخیره‌سازی آفلاین پیاده‌سازی‌شده در فاز ۲

جزئیات کامل در `docs/PERSISTENCE.md` آمده است. خلاصه اجزای اضافه‌شده در فاز ۲:

- **Room (`2.7.0`) + KSP (`2.3.14`):** پایگاه‌داده `JamBaziDatabase` (`version = 1`, `exportSchema = true`, صدور طرح به `app/schemas/com.example.data.local.database.JamBaziDatabase/1.json`) با سه جدول پایه: `local_player_profile`، `saved_game_config_presets` و `saved_game_config_entries` (با کلید خارجی `ON DELETE CASCADE` و ایندکس یکتا).
- **دوام SQLite:** کارخانه `DurableWalSQLiteOpenHelperFactory` همراه با `JournalMode.WRITE_AHEAD_LOGGING` برای اعمال پایدار `WAL`، `PRAGMA synchronous = FULL` و `PRAGMA foreign_keys = ON` روی چرخه اتصال و تأیید اجرایی از طریق `readDurabilityStatus()`.
- **مهاجرت غیرمخرب:** `JamBaziDatabaseMigrations` بدون هیچ `fallbackToDestructiveMigration()` و آزمون کامل با `MigrationTestHelper`.
- **DataStore Preferences (`1.1.7`):** `jambazi_app_preferences` (singleton) برای `theme_mode`، `sound_effects_enabled` و `haptics_enabled` با ادغام پایدار انتخاب پوسته در `HomeViewModel` و `SettingsScreen`.
- **تزریق وابستگی سبک:** `AppContainer` / `DefaultAppContainer` در `JamBaziApplication` با تفکیک کامل `domain/model`، `domain/repository` و `data/repository`.

## ۲.۴ موتور اجماع Raft و شبیه‌ساز قطعی خطا پیاده‌سازی‌شده در فاز ۳

جزئیات کامل در `docs/RAFT.md` مستند شده است. خلاصه اجزای اضافه‌شده در فاز ۳:

- **موتور خالص و مستقل از اندروید (`com.example.raft.*`):** پیاده‌سازی استاندارد Raft شامل نقش‌های `FOLLOWER`/`CANDIDATE`/`LEADER`، انتخابات با قید §5.4.1، قانون تعهد دوره جاری §5.4.2 و ثبت `NO_OP` در ابتدای رهبری، جایگزینی اتمیک پسوند متعارض، مرز صلاحیت رأی‌دهی (`voters` در برابر `nonVoters`)، یکتایی‌سازی فرمان‌ها (`ActionId` و `IdempotentActionExecutor`)، کدگذار باینری صریح `PayloadEnvelopeCodec`، و مرزهای صریح معوق `MembershipChangeBoundary` و `InstallSnapshot`.
- **ذخیره‌سازی دوگانه (`RaftStorage`):**
  - `InMemoryRaftStorage` (خالص Kotlin) همراه با ممیزی رخدادهای پایدارسازی و تزریق کرش پس از نوشتن.
  - پایگاه‌داده اختصاصی `RaftLogDatabase` (`jambazi_raft_log.db`, Room `version = 1`, `exportSchema = true`, صدور طرح به `app/schemas/com.example.data.local.raft.RaftLogDatabase/1.json`) و `RoomRaftStorage` با بازاستفاده از `DurableWalSQLiteOpenHelperFactory` فاز ۲ (`WAL` + `PRAGMA synchronous = FULL` + `foreign_keys = ON`) بدون دستکاری `JamBaziDatabase` فاز ۲.
- **شبیه‌ساز قطعی و راستی‌آزمای ایمنی (`com.example.raft.testing`):** `InMemoryFaultyTransport`، `DeterministicRaftCluster` و `RaftSafetyInvariantChecker` (پوشش ۹ ناوردای ایمنی در ۳۰ سناریوی هدفمند، آزمون‌های آشوب بذرپذیر ۳، ۵ و ۱۲ گره‌ای، و آزمون دوام/بازیابی Room WAL).

## ۲.۵ عضویت پویا (§4.1–4.2)، انتقال رهبری (§3.10) و حاکمیت اتاق پیاده‌سازی‌شده در فاز ۴

جزئیات کامل در `docs/RAFT.md` و `docs/GOVERNANCE.md` مستند شده است. خلاصه اجزای اضافه‌شده در فاز ۴:

- **تغییر عضویت تک‌سروری Raft (§4.1–4.2):** افزودن نوع مدخل `CONFIGURATION` و کدگذار باینری `ClusterConfigCodec` (`JBC1`) داخل `VersionedPayloadEnvelope`، فعال‌سازی فوری پس از append و بازگشت قطعی پس از کوتاه‌سازی، قید حداکثر یک تغییر تعهدنشده و پیش‌شرط تعهد `NO_OP` دوره جاری، جریان دو مرحله‌ای `AddNonVoter` -> همگام‌سازی (`isLearnerCaughtUp`) -> `PromoteToVoter`، خروج ایمن رهبر (§4.2.2)، مهار رأی‌خواهی مزاحم (§4.2.3) و اعمال سقف ۱۲ گره.
- **انتقال رهبری (§3.10):** افزودن `TimeoutNowRequest/Response` و `transferLeadership(targetId)` با توقف موقت پیشنهادها، همگام‌سازی سریع هدف، دور زدن کنترل‌شده `PreVote` و انصراف تمیز در تایم‌اوت.
- **حاکمیت اتاق خالص و قطعی (`com.example.governance`):** پیاده‌سازی `RoomGovernanceModels`، `RoomGovernanceCommand` + کدگذار باینری `RoomGovernanceCodec` (`JBG1`)، ماشین وضعیت قطعی `RoomGovernanceStateMachine` و هماهنگ‌کننده `RoomGovernanceCoordinator` با تفکیک کامل `technicalRaftLeaderId` از `humanHostPlayerId`، حالت الف (Ready-Lock)، حالت ب (ارتقای قطعی میزبان بر اساس `min(joinOrder)` / `min(playerId)`)، اتصال مجدد و رأی‌گیری اکثریت قاطع پایان زودهنگام (۲۰ ثانیه مهلت، ۳۰ ثانیه انتظار و بازمحاسبه پویا در خروج بازیکن).

## ۳. تصمیم‌های مصوب معماری برای فازهای ۵ تا ۸ (در فاز ۴ پیاده‌سازی نشده‌اند)

این تصمیم‌ها در فاز ۰ نهایی شده‌اند و به‌عنوان قرارداد معماری فازهای بعدی محفوظ می‌مانند:

### ۳.۱ دو حالت اداره اتاق (Governance Modes)
- **حالت الف (بدون میزبان انسانی — Mode A):** هماهنگ‌کننده فنی به‌طور نامرئی انتخاب می‌شود. برای جلوگیری از تعارض تنظیمات لابی از سازوکار **قفل آمادگی (Ready-Lock)** استفاده می‌شود: هر تغییر تاییدشده (committed) در تنظیمات لابی، وضعیت «آماده» همه بازیکنان را بازنشانی می‌کند و شروع مسابقه مستلزم دستیابی مجدد به شرط آمادگی است.
- **حالت ب (میزبان بازیکن — Mode B):** میزبان انسانی یکی از ۱۲ صندلی اتاق را اشغال می‌کند و نقش اداری او (`adminPlayerId`) کاملاً از نقش هماهنگ‌کننده فنی (`raftLeaderId`) جدا است. در صورت خروج دائمی میزبان، بازیکن متصل بعدی به‌صورت قطعی بر اساس کمترین `joinOrder` (و شکست تساوی با کمترین `playerId`) به میزبانی ارتقا می‌یابد.

### ۳.۲ پایان زودهنگام مسابقه
- نیازمند **اکثریت قاطع (Strict Majority)** اعضای واجد رأی: `yesVotes >= floor(E / 2) + 1` که در آن `E = |VotingMembers|`.
- مهلت رأی‌گیری ۲۰ ثانیه و دوره انتظار (cooldown) میان پیشنهادها ۳۰ ثانیه است.

### ۳.۳ اجماع، پایداری و حریم خصوصی
- **الگوریتم اجماع (فازهای ۳ و ۴):** Raft استاندارد مطابق مقاله Ongaro & Ousterhout شامل §5.4.1 (Election Restriction)، §5.4.2 (تعهد غیرمستقیم مدخل‌های دوره قبلی فقط پس از ثبت و تعهد یک مدخل در دوره جاری از جمله `NO_OP`، بدون بازیابی مدخل‌های غایب در لاگ رهبر جدید)، §4.1 (Single-Server Membership Changes)، §4.2.1–4.2.3 (Catch-up و خروج رهبر)، §3.10 (Leadership Transfer) و §9.6 (PreVote).
- **زمان‌بندی‌های هم‌تراز:** `heartbeat = 1s`، `CheckQuorum / minElectionTimeout = 4s`، بازه `electionTimeout = 4.0s..6.5s`، و `checkpoint = 5s`.
- **ذخیره‌سازی دوام‌پذیر (زیرساخت فاز ۲ پیاده‌سازی شد؛ جداول Raft/بازی در فازهای ۳ تا ۶ اضافه می‌شوند):** SQLite با Room در حالت `WAL` و `PRAGMA synchronous = FULL` برای وضعیت پایدار و DataStore برای تنظیمات سبک کاربر.
- **حریم خصوصی سخت‌گیرانه (`STRICT_PRIVACY`):** تفکیک ۴ لایه داده (عمومی اجماعی، خصوصی بازیکن، پیش‌نویس محلی ۴ مرحله‌ای برای «اسم فامیل»، و محرمانه بازی در هماهنگ‌کننده با قانون بازنشانی دور در صورت از دست رفتن هماهنگ‌کننده دارای وضعیت مخفی).
- **امنیت محلی (فاز ۵):** کلید هویت دستگاه در `AndroidKeyStore` (ECDSA P-256)، رمزنگاری محموله‌های خصوصی با `Google Tink 1.16.0` (HPKE / AES256_GCM) و تأیید مستقل SAS در اتاق.
- **انتقال آفلاین (فاز ۷):** لایه ۷A شامل Wi-Fi LAN / Hotspot روی TCP و کشف mDNS/NSD، و لایه ۷B شامل Nearby Connections / Wi-Fi Direct / Bluetooth همراه با آزمون روی دستگاه‌های فیزیکی.
