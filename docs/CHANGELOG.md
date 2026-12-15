# تاریخچه تغییرات (CHANGELOG)

## [0.4.1-phase4-audit] — ممیزی فنی فاز ۴ (دروازه پیش از فاز ۵)

### اصلاح‌شده و آزموده‌شده
- **اصلاح گارد عضویت پیش از تغییر دوره در `RaftNode` (§4.2.3 / §3.10):** جابه‌جایی بررسی `!clusterConfig.isVoter(nodeId) || !clusterConfig.isVoter(request.candidateId)` در `handleRequestVoteRequest` و `!clusterConfig.isVoter(nodeId) || !clusterConfig.isVoter(request.leaderId)` در `handleTimeoutNowRequest` به **پیش از** `stepDownToFollower`؛ بدین‌ترتیب گره حذف‌شده یا غیررأی‌دهنده با ارسال `RequestVoteRequest(isLeadershipTransfer = true)` یا `TimeoutNowRequest` با دوره بالاتر دیگر نمی‌تواند `currentTerm` را بالا ببرد یا رهبر سالم خوشه را برکنار کند.
- **۵ آزمون جدید ممیزی (مجموع ۱۱۹ آزمون موفق در دو اجرای متوالی بدون هشدار کامپایل):**
  - استقلال قطعی تایمرهای ۲۰ ثانیه و ۳۰ ثانیه `RoomGovernanceStateMachine` هنگام بازپخش لاگ واحد در دو آفست ساعت محلی متفاوت (`RoomGovernanceAndRaftIntegrationTest`).
  - بازپخش `isDurableStateMachine = false` همراه با `ActionId` تکراری تعهدشده در دو اندیس متفاوت لاگ + ترکیب `JBC1` و `JBG1` + رأی فعال و کول‌داون در بازگشایی کامل SQLite (`RoomRaftStorageRobolectricTest`).
  - رفت‌وبرگشت کامل پیکربندی متعهدشده `JBC1:` در `RaftSnapshotMetadata.configurationPlaceholder` پس از بستن و بازگشایی SQLite (`RoomRaftStorageRobolectricTest`).
  - اثبات عدم احتساب خود رهبر در اکثریت `C_new` هنگام خودحذفی رهبر (§4.2.2) در خوشه ۳ به ۲ گره‌ای (`RaftDynamicMembershipTest`).
  - آزمون گارد `isLeadershipTransfer = true` و `TimeoutNowRequest` در برابر گره حذف‌شده، غیررأی‌دهنده، دوره قدیمی و لاگ قدیمی §5.4.1 (`RaftLeadershipTransferTest`).

## [0.4.0-phase4] — فاز ۴: عضویت تک‌سروری (§4.1–4.2)، انتقال رهبری (§3.10) و حاکمیت اتاق

### افزوده‌شده
- **عضویت پویا تک‌سروری Raft (§4.1–4.2):** افزودن `RaftLogEntryType.CONFIGURATION`، کدگذار باینری `ClusterConfigCodec` (`JBC1`) داخل `VersionedPayloadEnvelope`، فعال‌سازی فوری هنگام append، بازگشت قطعی هنگام کوتاه‌سازی، پیش‌شرط تعهد `NO_OP` دوره جاری، رد تغییر هم‌زمان دوم (`ConcurrentChangeInProgress`)، همگام‌سازی غیررأی‌دهنده پیش از ارتقا (`AddNonVoter` -> `isLearnerCaughtUp` -> `PromoteToVoter`)، خروج ایمن رهبر (§4.2.2)، مهار رأی‌خواهی مزاحم گره حذف‌شده (§4.2.3) و اعمال سقف ۱۲ گره.
- **انتقال رهبری (§3.10):** افزودن `TimeoutNowRequest/Response`، `transferLeadership(targetId)` با توقف موقت پیشنهادها، همگام‌سازی سریع هدف، دور زدن کنترل‌شده `PreVote` و انصراف تمیز در تایم‌اوت.
- **لایه حاکمیت اتاق خالص و قطعی (`com.example.governance`):** `RoomGovernanceModels`، `RoomGovernanceCommand` + کدگذار باینری `RoomGovernanceCodec` (`JBG1`)، `RoomGovernanceStateMachine` و `RoomGovernanceCoordinator` با جداسازی رهبر فنی Raft از میزبان انسانی، حالت الف (Ready-Lock)، حالت ب (ارتقای قطعی میزبان با `min(joinOrder)` / `min(playerId)`)، اتصال مجدد، خروج باوقار رهبر و رأی‌گیری اکثریت قاطع پایان زودهنگام (مهلت ۲۰ ثانیه، انتظار ۳۰ ثانیه و بازمحاسبه پویا در قطع بازیکن).
- **گسترش شبیه‌ساز و راستی‌آزمای ایمنی:** پشتیبانی از `addNode` و تزریق ماشین وضعیت در `DeterministicRaftCluster` و ارتقای `RaftSafetyInvariantChecker` به ۱۰ ناوردای ایمنی (شامل اکثریت پویا و ایمنی انتقال تک‌سروری §4.1).
- **۲۴ آزمون جدید فاز ۴ (مجموع ۱۱۴ آزمون موفق در دو اجرای متوالی بدون هشدار کامپایل):** `RaftDynamicMembershipTest` (۱۰ آزمون)، `RaftLeadershipTransferTest` (۴ آزمون)، `RoomGovernanceAndRaftIntegrationTest` (۸ آزمون شامل آشوب ۳ بذری) و ۲ آزمون جدید کرش SQLite واقعی در `RoomRaftStorageRobolectricTest`.
- **مستندات:** افزودن `docs/GOVERNANCE.md` و به‌روزرسانی `RAFT.md`، `ARCHITECTURE.md`، `TEST_PLAN.md`، `BUGS.md`، `CHANGELOG.md` و `PHASES.md`.

### عمداً خارج از این نسخه (فازهای ۵ تا ۸)
- بدون شبکه واقعی (LAN/Hotspot/Wi-Fi Direct/Nearby/Bluetooth)، بدون رمزنگاری Tink/SAS، بدون نصب جریانی `InstallSnapshot`، بدون UI تولیدی لابی/اتاق و بدون بازی‌های واقعی.

## [0.3.1-phase3-hardening] — ممیزی و سخت‌سازی فنی فاز ۳ (دروازه پیش از فاز ۴)

### افزوده‌شده و سخت‌سازی‌شده
- **یکتایی‌سازی پایدار در پنجره کرش بین Commit و Apply:** افزودن جدول `raft_applied_actions` (`RaftAppliedActionEntity`)، ارتقای `RaftLogDatabase` به نسخه ۲ همراه با مهاجرت صریح و غیرمخرب `MIGRATION_1_2` (`1.json -> 2.json`)، اجرای اتمیک `delegate.apply` + ثبت `ActionId` در `IdempotentActionExecutor` از طریق `RaftStorage.runAtomically`، و تراکنش‌های صریح `database.runInTransaction` در `RoomRaftStorage`.
- **`CheckQuorum` (§6.2):** پایش پیوسته تازگی تماس اکثریت در `RaftNode.tick()` و عقب‌نشینی خودکار رهبر منزوی در بازه `minElectionTimeoutMs` برای جلوگیری از اقتدار کهنه رهبر.
- **`PreVote` (§9.6):** افزودن نقش `PRE_CANDIDATE` و پیام‌های `PreVoteRequest`/`PreVoteResponse` با گارد تماس فعال رهبر تا گره جداشده هنگام بازگشت دوره رهبر سالم را مختل نکند.
- **سخت‌سازی `PayloadEnvelopeCodec`:** افزودن `PayloadEnvelopeCodecException`، محدوده نسخه پشتیبانی‌شده (`1..2`)، رد صریح نسخه‌های ناشناخته/بایت اضافی/ناقص و متد ایمن `decodeResult`.
- **۷ آزمون جدید سخت‌سازی (مجموع ۹۰ آزمون موفق در دو اجرای متوالی بدون هشدار کامپایل):** `RaftCheckQuorumAndPreVoteTest` (۴ آزمون) و ۳ آزمون جدید در `RoomRaftStorageRobolectricTest` (مهاجرت `1->2` و هر دو پنجره کرش بین `durableCommitIndex` و `lastApplied` روی SQLite واقعی).

## [0.3.0-phase3] — فاز ۳: موتور خالص اجماع Raft و شبیه‌ساز قطعی خطا

### افزوده‌شده
- **هسته خالص و مستقل از اندروید Raft (`com.example.raft.*`):** مدل‌ها (`RaftNodeId`، `ActionId`، `RaftRole`، `RaftClusterConfig` با تفکیک `voters`/`nonVoters`، `MembershipChangeBoundary`، `VersionedPayloadEnvelope` + کدگذار باینری صریح `PayloadEnvelopeCodec`، `RaftLogEntry`، `RaftHardState`، `RaftSnapshotMetadata`، `RaftMessage`) و ماشین وضعیت کامل `RaftNode` (انتخابات §5.2، قید به‌روز بودن لاگ §5.4.1، قانون تعهد دوره جاری §5.4.2 و `NO_OP` ابتدای رهبری، جایگزینی اتمیک پسوند متعارض، ترتیب اجباری دوام و یکتایی‌سازی فرمان‌ها با `IdempotentActionExecutor`).
- **ذخیره‌سازی دوگانه (`RaftStorage`):** پیاده‌سازی خالص `InMemoryRaftStorage` (با ممیزی رخدادهای پایدارسازی و قلاب تزریق کرش) و آداپتور Room اختصاصی `RaftLogDatabase` (`jambazi_raft_log.db`, `version = 1`, `exportSchema = true`, طرح صادرشده در `app/schemas/com.example.data.local.raft.RaftLogDatabase/1.json`) + `RoomRaftStorage` با دوام `WAL` و `PRAGMA synchronous = FULL` بدون دستکاری `JamBaziDatabase` فاز ۲.
- **شبیه‌ساز قطعی خطا و راستی‌آزمای ۹ ناوردای ایمنی (`com.example.raft.testing`):** `InMemoryFaultyTransport`، `DeterministicRaftCluster` و `RaftSafetyInvariantChecker` برای آزمون قطعی بدون نخ/خواب واقعی.
- **۳۷ آزمون جدید فاز ۳ (مجموع ۸۳ آزمون موفق):** پوشش تمام ۳۰ سناریوی انتخابات، تکرار، §5.4.2، پارتیشن، کرش پس از پایدارسازی و خطاهای حمل‌ونقل، مرزهای کدگذار/اسنپ‌شات/غیررأی‌دهنده، دوام و بازیابی Room WAL، خوشه ۱۲ گره‌ای و آزمون‌های آشوب بذرپذیر (`1001`, `2002`, `3003`, `4004`, `5005`, `6006`, `1212`).
- **مستندات:** افزودن `docs/RAFT.md` و به‌روزرسانی `ARCHITECTURE.md`، `TEST_PLAN.md`، `BUGS.md`، `CHANGELOG.md` و `PHASES.md`.

### اصلاح‌شده
- رفع تایم‌اوت گاه‌به‌گاه ناشی از مسدود شدن `MainLooper` در `ThemePersistenceIntegrationTest` روی Robolectric بدون تغییر کد تولیدی یا تضعیف ادعاها.

### عمداً خارج از این نسخه (فازهای ۴ تا ۸)
- بدون شبکه واقعی (Wi-Fi LAN/Hotspot/Bluetooth/Nearby/Wi-Fi Direct)، بدون رمزنگاری Tink/SAS، بدون عضویت پویا (§4.1)، PreVote، CheckQuorum، انتقال رهبری، بدون Ready-Lock/ارتقای میزبان/پایان زودهنگام، بدون تغییر UI و بدون بازی واقعی.

## [0.2.0-phase2] — فاز ۲: زیرساخت ذخیره‌سازی آفلاین (Room، SQLite WAL و DataStore)

### افزوده‌شده
- **پایگاه‌داده Room (`2.7.0`) با KSP و صدور طرح:** ایجاد `JamBaziDatabase` (`version = 1`, `exportSchema = true`) و صدور فایل طرح `app/schemas/com.example.data.local.database.JamBaziDatabase/1.json`.
- **جداول پایه و روابط:** `local_player_profile` (`LocalPlayerProfileEntity`)، `saved_game_config_presets` (`SavedGameConfigPresetEntity` با ایندکس یکتا) و `saved_game_config_entries` (`SavedGameConfigEntryEntity` با کلید خارجی `ON DELETE CASCADE`) همراه با `LocalPlayerProfileDao` و `SavedGameConfigPresetDao` و تراکنش اتمیک `savePresetWithEntries`.
- **دوام SQLite WAL + `PRAGMA synchronous = FULL`:** پیاده‌سازی `DurableWalSQLiteOpenHelperFactory` و `DatabaseDurabilityStatus` برای اعمال مداوم `WAL`، `synchronous = FULL` و `foreign_keys = ON` و تأیید اجرایی از طریق `readDurabilityStatus()`.
- **مهاجرت صریح و غیرمخرب:** ایجاد `JamBaziDatabaseMigrations` بدون هیچ `fallbackToDestructiveMigration()` و آزمون کامل طرح و مسیر واقع‌گرایانه `1 -> 2` با `MigrationTestHelper`.
- **DataStore Preferences (`1.1.7`):** افزودن `AppPreferencesKeys`، `jamBaziPreferencesDataStore` (singleton)، `DataStoreAppPreferencesRepository` و ادغام پایدار حالت پوسته در `HomeViewModel` و `AppRoot`.
- **تزریق وابستگی و مخازن:** افزودن `AppContainer`، `DefaultAppContainer`، `JamBaziApplication` و مدل‌ها/مخازن مجزای لایه `domain` و `data`.
- **مستندات و آزمون‌ها:** افزودن `docs/PERSISTENCE.md`، به‌روزرسانی مستندات زنده و افزودن ۱۳ آزمون جدید برای Room، دوام، مهاجرت، DataStore و یکپارچگی پوسته (مجموع ۴۶ آزمون موفق).

### عمداً خارج از این نسخه (فازهای ۳ تا ۸)
- بدون Raft، بدون شبکه محلی/بلوتوث/Nearby/Wi-Fi Direct، بدون رمزنگاری Tink/SAS، بدون همگام‌سازی اتاق و بدون بازی واقعی.

## [0.1.1-phase1-stabilization] — تثبیت و اصلاحات کیفی فاز ۱

### اصلاح‌شده و بهبودیافته
- **Gradle Wrapper کامل (ویندوز و یونیکس):** بازیابی فایل رسمی `gradlew.bat` و هم‌ترازسازی کامل مجموعه Wrapper برای Gradle `9.3.1` (`gradlew` اجرایی، `gradlew.bat`، `gradle/wrapper/gradle-wrapper.jar`، `gradle/wrapper/gradle-wrapper.properties`).
- **اعتبارسنجی کامل تعداد بازیکنان در `PluginVerifier`:** بررسی `validateConfig(defaultConfig, playerCount)` برای **تمام** تعداد بازیکنان پشتیبانی‌شده از `minPlayers` تا `maxPlayers` به همراه گزارش دقیق `affectedPlayerCount` در خطا.
- **اعتبارسنجی ایمن منبع تصویر و جایگزین بدون کرش:** افزودن `DrawableResourceValidator` (مستقل از UI)، پیاده‌سازی اندرویدی `AndroidDrawableResourceValidator`، کد خطای `INVALID_CARD_IMAGE_RESOURCE` در `PluginVerifier` و کامپوننت `SafeGameArtworkImage` در `HomeScreen` و `GameDetailScreen`.
- **اصلاح صادقانه وزن فونت `Vazirmatn`:** حذف ثبت‌های تکراری غیرواقعی در `Type.kt` پس از بررسی هدر OpenType (`OS/2 usWeightClass = 400`، بدون `fvar`) و ثبت صرفاً `FontWeight.Normal`.
- **سیاست ایمن پشتیبان‌گیری اندروید (`STRICT_PRIVACY`):** تنظیم `android:allowBackup="false"` در `AndroidManifest.xml` و پیکربندی صریح `<exclude>` برای تمام دامنه‌ها در `backup_rules.xml` (API 24..30) و `data_extraction_rules.xml` (`cloud-backup` و `device-transfer` برای API 31+).
- **آزمون‌های رگرسیون و نقطه ذخیره Git:** افزودن آزمون‌های واحد و Robolectric برای تمام اصلاحات، تکمیل `.gitignore` و ایجاد نقطه ذخیره Git برای فاز ۱ تثبیت‌شده.

## [0.1.0-phase1] — فاز ۱: زیرساخت پایه و قرارداد ماژولار پلاگین

### افزوده‌شده
- هویت رسمی برنامه با نام «جمع‌بازی»، شناسه یکتا (`com.aistudio.jambazi.kqvmpx`) و آیکون تطبیقی اختصاصی با پس‌زمینه لاجوردی ایرانی (`#1B2A4A`).
- فونت محلی فارسی `Vazirmatn` (`res/font/vazirmatn.ttf`) و تصویر بنر محلی WebP (`res/drawable/img_hub_hero.webp`).
- پوسته Material 3 روشن و تیره با قفل دائمی چیدمان راست‌به‌چپ (`LayoutDirection.Rtl`) و ابزار تبدیل ارقام فارسی (`PersianDigits`).
- صفحه اصلی فارسی، صفحه تنظیمات بدون انتخابگر زبان، دیالوگ شفاف‌ساز محدوده فاز ۱ و صفحه خودتوصیف جزئیات بازی (`GameDetailScreen`).
- قرارداد کامل ماژولار پلاگین (`core/gameapi`): `GameConstants`، `GameCategory`، `GameMetadata`، `GamePlugin`، `PluginVerifier` و `GameRegistry`.
- یک پلاگین صرفاً آزمایشی (`TestOnlySampleGamePlugin`) در `src/test` همراه با آزمون‌های واحد و Robolectric.
- مستندات زنده پروژه در پوشه `/docs/` شامل `ARCHITECTURE.md`، `FEATURES.md`، `TEST_PLAN.md`، `BUGS.md`، `CHANGELOG.md` و `PHASES.md`.

### عمداً خارج از این نسخه (فازهای ۲ تا ۸)
- بدون Room/DataStore، بدون Raft، بدون شبکه محلی/بلوتوث/Nearby، بدون رمزنگاری Tink و بدون پیاده‌سازی بازی واقعی.
