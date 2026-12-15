# ثبت اشکالات، محدودیت‌ها و بدهی‌های فنی (BUGS)

## اشکالات باز (Open Bugs)

- در پایان ممیزی فاز ۴.۱ هیچ اشکال مسدودکننده شناخته‌شده‌ای در ساخت یا آزمون‌های خودکار (`119/119` در دو اجرای متوالی) وجود ندارد.

## اشکالات برطرف‌شده در فاز ۳، ممیزی ۳.۱، فاز ۴ و ممیزی ۴.۱

- **اختلال گره حذف‌شده/غیررأی‌دهنده با `isLeadershipTransfer = true` در `RaftNode` (ممیزی ۴.۱):** در `handleRequestVoteRequest` و `handleTimeoutNowRequest`، فراخوانی `stepDownToFollower(newTerm = request.term)` پیش از بررسی رأی‌دهنده بودن کاندیدا/رهبر فرستنده انجام می‌شد، بنابراین گره حذف‌شده یا غیررأی‌دهنده با `isLeadershipTransfer = true` و دوره بالاتر می‌توانست دوره خوشه را افزایش دهد و رهبر سالم را برکنار کند. با انتقال گارد عضویت رأی‌دهنده به پیش از `stepDownToFollower` برطرف و با آزمون هدفمند در `RaftLeadershipTransferTest` تأیید شد.
- **تایم‌اوت گاه‌به‌گاه `ThemePersistenceIntegrationTest` روی Robolectric:** استفاده از `runBlocking` مسدودکننده روی رشته اصلی Robolectric پس از کلیک تنظیمات گاهی مانع اجرای چرخه `MainLooper` برای `viewModelScope.launch` می‌شد؛ با پمپاژ `Shadows.shadowOf(Looper.getMainLooper()).idle()` داخل `composeRule.waitUntil` بدون تضعیف هیچ ادعایی برطرف شد.
- **بازپخش تکراری `delegate` پایدار در کرش بین اعمال فرمان و پیشروی `lastApplied`:** در ممیزی ۳.۱ مشخص شد مجموعه `appliedActionIds` در `IdempotentActionExecutor` صرفاً حافظه‌ای بود؛ با افزودن جدول پایدار `raft_applied_actions` (`RaftLogDatabase` نسخه ۲ + `MIGRATION_1_2`) و اجرای اتمیک `delegate` و ثبت شناسه درون `storage.runAtomically` برطرف و با آزمون SQLite واقعی تأیید شد. در فاز ۴ پرچم `RaftStateMachine.isDurableStateMachine` اضافه شد تا ماشین‌های وضعیت بازپخش‌شونده درون‌حافظه‌ای (`false`) در ری‌استارت کامل بازسازی شوند در حالی که ماشین‌های وضعیت پایدار (`true`) حفاظت دقیق پنجره 2B را حفظ می‌کنند.
- **رد نسخه ناشناخته در `PayloadEnvelopeCodec`:** در ممیزی ۳.۱ بررسی محدوده نسخه پشتیبانی‌شده (`1..2`) و متد ایمن `decodeResult` اضافه شد تا نسخه‌های آینده ناشناخته (مانند `99`) به‌صورت تمیز با `PayloadEnvelopeCodecException` رد شوند.

## محدودیت‌های محیطی و موارد باقی‌مانده شناخته‌شده

1. **محدودیت استخر اتصال SQLite اندروید و مرز دوام سخت‌افزاری:** `DurableWalSQLiteOpenHelperFactory` وضعیت `WAL` و `PRAGMA synchronous = FULL` را در `onConfigure`، پس از `onOpen` و هنگام دریافت `writableDatabase` / `readableDatabase` خارج از تراکنش اعمال می‌کند (هم در `JamBaziDatabase` و هم در `RaftLogDatabase`). با این حال، `SQLiteConnectionPool` اندروید callback عمومی مجزایی برای اتصال‌های خواندن داخلی استخر ندارد (نوشتن و checkpoint از اتصال نوشتن اصلی می‌گذرد)، و `PRAGMA synchronous = FULL` تضمینی در برابر خرابی سخت‌افزاری، کش فلش معیوب، فساد فایل‌سیستم یا سیستم‌عامل آسیب‌دیده ارائه نمی‌دهد.
2. **قرار گرفتن `app/schemas/` در `debug` assets برای `MigrationTestHelper` در Robolectric:** به‌دلیل نحوه خواندن `AssetManager` در آزمون‌های واحد Robolectric روی AGP `9.1.1`، پوشه `app/schemas` به `debug` و `test` assets افزوده شده است (در بسته `release` گنجانده نمی‌شود).
3. **پیکربندی `debugConfig` در خروجی ZIP مستقل روی ویندوز/محلی:** بخش `signingConfigs` در `app/build.gradle.kts` به‌دلیل الزام سازگاری محیط میزبان بدون تغییر مانده و `debug.keystore` در `.gitignore` قرار دارد. در ساخت مستقل خارج از محیط میزبان باید `debug.keystore` محلی کنار ریشه قرار گیرد.
4. **اجرای مستقیم `gradlew.bat` روی ویندوز و آزمون‌های Instrumented (`androidTest`):** فایل‌های رسمی Gradle `9.3.1` Wrapper کامل‌اند، اما `gradlew.bat` روی ویندوز و آزمون‌های `androidTest` روی دستگاه فیزیکی/شبیه‌ساز در این محیط لینوکسی بدون ADB اجرا نشده‌اند.
5. **وزن واحد فونت `Vazirmatn`:** فایل محلی `app/src/main/res/font/vazirmatn.ttf` تنها وزن ایستای عادی (`400`) را دارد؛ وزن‌های ایستای مجزای `Medium`، `SemiBold` و `Bold` هنوز بسته‌بندی نشده‌اند.
6. **مرز فاز ۴ (عضویت پویا، انتقال رهبری و حاکمیت اتاق خالص بدون شبکه/رمزنگاری/UI):** هسته Raft (§4.1–4.2، §3.10، §6.2، §9.6) و حاکمیت اتاق کاملاً در شبیه‌ساز قطعی و روی SQLite واقعی آزموده شده‌اند، اما فشرده‌سازی کامل لاگ و `InstallSnapshot` چندتکه‌ای (مرز معوق)، امنیت `AndroidKeyStore`/Tink/SAS (فاز ۵)، بازی‌های واقعی (فاز ۶+)، UI لابی/اتاق و انتقال شبکه واقعی (فاز ۷) در فازهای بعدی پیاده‌سازی می‌شوند.
