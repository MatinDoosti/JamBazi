package com.example.game.takhtehgachi

import com.example.game.esmfamil.PersianWordNormalizer
import java.security.MessageDigest
import kotlin.random.Random

/**
 * بانک غنی ۴۳۰+ واژه، ضرب‌المثل، فیلم و مفهوم فارسی ویژه بازی «تخته گچی».
 * شامل ۸ دسته متعادل در ۳ سطح سختی (آسان / متوسط / سخت) به همراه مترادف‌ها برای موتور حدس هوشمند.
 */
object TakhtehGachiWordBank {

    private fun w(
        id: String,
        textFa: String,
        category: TakhtehGachiCategory,
        difficulty: TakhtehGachiDifficulty,
        vararg synonyms: String
    ): TakhtehGachiWord = TakhtehGachiWord(
        id = id,
        textFa = textFa,
        category = category,
        difficulty = difficulty,
        synonymsFa = synonyms.toList(),
        hintTagFa = category.titleFa
    )

    private val E = TakhtehGachiDifficulty.EASY
    private val M = TakhtehGachiDifficulty.MEDIUM
    private val H = TakhtehGachiDifficulty.HARD

    private val animals = listOf(
        w("an01", "گربه", TakhtehGachiCategory.ANIMALS, E, "پیشی"),
        w("an02", "سگ", TakhtehGachiCategory.ANIMALS, E, "هاپو"),
        w("an03", "ماهی", TakhtehGachiCategory.ANIMALS, E),
        w("an04", "پرنده", TakhtehGachiCategory.ANIMALS, E, "گنجشک"),
        w("an05", "فیل", TakhtehGachiCategory.ANIMALS, E),
        w("an06", "زرافه", TakhtehGachiCategory.ANIMALS, E),
        w("an07", "خرگوش", TakhtehGachiCategory.ANIMALS, E),
        w("an08", "لاک‌پشت", TakhtehGachiCategory.ANIMALS, E, "لاک پشت"),
        w("an09", "پروانه", TakhtehGachiCategory.ANIMALS, E),
        w("an10", "زنبور", TakhtehGachiCategory.ANIMALS, E, "زنبور عسل"),
        w("an11", "عنکبوت", TakhtehGachiCategory.ANIMALS, E),
        w("an12", "شیر", TakhtehGachiCategory.ANIMALS, E),
        w("an13", "اسب", TakhtehGachiCategory.ANIMALS, E),
        w("an14", "گاو", TakhtehGachiCategory.ANIMALS, E),
        w("an15", "گوسفند", TakhtehGachiCategory.ANIMALS, E, "بره"),
        w("an16", "مرغ", TakhtehGachiCategory.ANIMALS, E),
        w("an17", "خروس", TakhtehGachiCategory.ANIMALS, E),
        w("an18", "اردک", TakhtehGachiCategory.ANIMALS, E),
        w("an19", "قورباغه", TakhtehGachiCategory.ANIMALS, E),
        w("an20", "مار", TakhtehGachiCategory.ANIMALS, E),
        w("an21", "پنگوئن", TakhtehGachiCategory.ANIMALS, M),
        w("an22", "دلفین", TakhtehGachiCategory.ANIMALS, M),
        w("an23", "کوسه", TakhtehGachiCategory.ANIMALS, M),
        w("an24", "هشت‌پا", TakhtehGachiCategory.ANIMALS, M, "اختاپوس", "هشت پا"),
        w("an25", "کانگورو", TakhtehGachiCategory.ANIMALS, M),
        w("an26", "پاندا", TakhtehGachiCategory.ANIMALS, M),
        w("an27", "کوالا", TakhtehGachiCategory.ANIMALS, M),
        w("an28", "طاووس", TakhtehGachiCategory.ANIMALS, M),
        w("an29", "فلامینگو", TakhtehGachiCategory.ANIMALS, M),
        w("an30", "جغد", TakhtehGachiCategory.ANIMALS, M),
        w("an31", "عقاب", TakhtehGachiCategory.ANIMALS, M),
        w("an32", "شتر", TakhtehGachiCategory.ANIMALS, M),
        w("an33", "شترمرغ", TakhtehGachiCategory.ANIMALS, M, "شتر مرغ"),
        w("an34", "تمساح", TakhtehGachiCategory.ANIMALS, M, "کروکودیل"),
        w("an35", "کرگدن", TakhtehGachiCategory.ANIMALS, M),
        w("an36", "اسب آبی", TakhtehGachiCategory.ANIMALS, M),
        w("an37", "سنجاب", TakhtehGachiCategory.ANIMALS, M),
        w("an38", "جوجه‌تیغی", TakhtehGachiCategory.ANIMALS, M, "خارپشت", "جوجه تیغی"),
        w("an39", "خفاش", TakhtehGachiCategory.ANIMALS, M),
        w("an40", "آفتاب‌پرست", TakhtehGachiCategory.ANIMALS, H, "آفتاب پرست"),
        w("an41", "پلاتیپوس", TakhtehGachiCategory.ANIMALS, H, "نوک اردکی"),
        w("an42", "اسب دریایی", TakhtehGachiCategory.ANIMALS, H),
        w("an43", "عروس دریایی", TakhtehGachiCategory.ANIMALS, H),
        w("an44", "مورچه‌خوار", TakhtehGachiCategory.ANIMALS, H, "مورچه خوار"),
        w("an45", "تنبل", TakhtehGachiCategory.ANIMALS, H),
        w("an46", "فک دریایی", TakhtehGachiCategory.ANIMALS, H, "فک"),
        w("an47", "گراز", TakhtehGachiCategory.ANIMALS, H),
        w("an48", "سمور", TakhtehGachiCategory.ANIMALS, H),
        w("an49", "راسو", TakhtehGachiCategory.ANIMALS, H),
        w("an50", "لک‌لک", TakhtehGachiCategory.ANIMALS, H, "لک لک"),
        w("an51", "دارکوب", TakhtehGachiCategory.ANIMALS, H),
        w("an52", "مرغ مگس‌خوار", TakhtehGachiCategory.ANIMALS, H, "مرغ مگس"),
        w("an53", "خرچنگ", TakhtehGachiCategory.ANIMALS, M),
        w("an54", "ستاره دریایی", TakhtehGachiCategory.ANIMALS, M),
        w("an55", "کرم ابریشم", TakhtehGachiCategory.ANIMALS, H),
        w("an56", "ملخ", TakhtehGachiCategory.ANIMALS, M),
        w("an57", "سنجاقک", TakhtehGachiCategory.ANIMALS, M),
        w("an58", "کفشدوزک", TakhtehGachiCategory.ANIMALS, M),
        w("an59", "گورخر", TakhtehGachiCategory.ANIMALS, E),
        w("an60", "روباه", TakhtehGachiCategory.ANIMALS, E)
    )

    private val objects = listOf(
        w("ob01", "چتر", TakhtehGachiCategory.OBJECTS, E),
        w("ob02", "دوچرخه", TakhtehGachiCategory.OBJECTS, E),
        w("ob03", "ساعت مچی", TakhtehGachiCategory.OBJECTS, E, "ساعت"),
        w("ob04", "عینک", TakhtehGachiCategory.OBJECTS, E),
        w("ob05", "کلید", TakhtehGachiCategory.OBJECTS, E),
        w("ob06", "قفل", TakhtehGachiCategory.OBJECTS, E),
        w("ob07", "قیچی", TakhtehGachiCategory.OBJECTS, E),
        w("ob08", "مداد", TakhtehGachiCategory.OBJECTS, E),
        w("ob09", "کتاب", TakhtehGachiCategory.OBJECTS, E),
        w("ob10", "چکش", TakhtehGachiCategory.OBJECTS, E),
        w("ob11", "نردبان", TakhtehGachiCategory.OBJECTS, E),
        w("ob12", "شمع", TakhtehGachiCategory.OBJECTS, E),
        w("ob13", "لامپ", TakhtehGachiCategory.OBJECTS, E),
        w("ob14", "چراغ قوه", TakhtehGachiCategory.OBJECTS, E),
        w("ob15", "تلفن", TakhtehGachiCategory.OBJECTS, E, "گوشی"),
        w("ob16", "دوربین", TakhtehGachiCategory.OBJECTS, E),
        w("ob17", "کوله‌پشتی", TakhtehGachiCategory.OBJECTS, E, "کوله پشتی", "کیف مدرسه"),
        w("ob18", "مسواک", TakhtehGachiCategory.OBJECTS, E),
        w("ob19", "شانه", TakhtehGachiCategory.OBJECTS, E),
        w("ob20", "قوری", TakhtehGachiCategory.OBJECTS, E),
        w("ob21", "سماور", TakhtehGachiCategory.OBJECTS, M),
        w("ob22", "تلسکوپ", TakhtehGachiCategory.OBJECTS, M),
        w("ob23", "میکروسکوپ", TakhtehGachiCategory.OBJECTS, M),
        w("ob24", "قطب‌نما", TakhtehGachiCategory.OBJECTS, M, "قطب نما"),
        w("ob25", "ساعت شنی", TakhtehGachiCategory.OBJECTS, M),
        w("ob26", "هدفون", TakhtehGachiCategory.OBJECTS, M),
        w("ob27", "میکروفون", TakhtehGachiCategory.OBJECTS, M),
        w("ob28", "گیتار", TakhtehGachiCategory.OBJECTS, M),
        w("ob29", "ویولن", TakhtehGachiCategory.OBJECTS, M),
        w("ob30", "پیانو", TakhtehGachiCategory.OBJECTS, M),
        w("ob31", "تار", TakhtehGachiCategory.OBJECTS, M),
        w("ob32", "داف", TakhtehGachiCategory.OBJECTS, M, "دف"),
        w("ob33", "ترازو", TakhtehGachiCategory.OBJECTS, M),
        w("ob34", "بادبزن", TakhtehGachiCategory.OBJECTS, M),
        w("ob35", "چمدان", TakhtehGachiCategory.OBJECTS, M),
        w("ob36", "اسکیت برد", TakhtehGachiCategory.OBJECTS, M, "اسکیت‌برد"),
        w("ob37", "چرخ‌خیاطی", TakhtehGachiCategory.OBJECTS, H, "چرخ خیاطی"),
        w("ob38", "ماشین تحریر", TakhtehGachiCategory.OBJECTS, H),
        w("ob39", "گرامافون", TakhtehGachiCategory.OBJECTS, H),
        w("ob40", "کapsول آتش‌نشانی", TakhtehGachiCategory.OBJECTS, H, "کپسول آتش نشانی", "خاموش‌کننده"),
        w("ob41", "زیرآبی", TakhtehGachiCategory.OBJECTS, H, "پریسکوپ"),
        w("ob42", "ذره بین", TakhtehGachiCategory.OBJECTS, M, "ذره‌بین"),
        w("ob43", "فلاسک", TakhtehGachiCategory.OBJECTS, M),
        w("ob44", "گیره کاغذ", TakhtehGachiCategory.OBJECTS, H, "سنجاق"),
        w("ob45", "منگنه", TakhtehGachiCategory.OBJECTS, H),
        w("ob46", "تخته شاسی", TakhtehGachiCategory.OBJECTS, H),
        w("ob47", "بادبادک", TakhtehGachiCategory.OBJECTS, E),
        w("ob48", "طناب", TakhtehGachiCategory.OBJECTS, E),
        w("ob49", "سوت", TakhtehGachiCategory.OBJECTS, M),
        w("ob50", "دزدگیر", TakhtehGachiCategory.OBJECTS, H),
        w("ob51", "قندیل", TakhtehGachiCategory.OBJECTS, H),
        w("ob52", "آچار فرانسه", TakhtehGachiCategory.OBJECTS, M, "آچار"),
        w("ob53", "پیچ‌گوشتی", TakhtehGachiCategory.OBJECTS, M, "پیچ گوشتی"),
        w("ob54", "بیل", TakhtehGachiCategory.OBJECTS, E),
        w("ob55", "جاروبرقی", TakhtehGachiCategory.OBJECTS, M, "جارو برقی"),
        w("ob56", "اتو", TakhtehGachiCategory.OBJECTS, M),
        w("ob57", "سشوار", TakhtehGachiCategory.OBJECTS, M),
        w("ob58", "لوستر", TakhtehGachiCategory.OBJECTS, H),
        w("ob59", "تابلو فرش", TakhtehGachiCategory.OBJECTS, H, "فرش"),
        w("ob60", "چرتکه", TakhtehGachiCategory.OBJECTS, H)
    ).map { if (it.id == "ob40") it.copy(textFa = "کپسول آتش‌نشانی") else it }

    private val food = listOf(
        w("fd01", "سیب", TakhtehGachiCategory.FOOD, E),
        w("fd02", "موز", TakhtehGachiCategory.FOOD, E),
        w("fd03", "هندوانه", TakhtehGachiCategory.FOOD, E),
        w("fd04", "پیتزا", TakhtehGachiCategory.FOOD, E),
        w("fd05", "همبرگر", TakhtehGachiCategory.FOOD, E, "برگر"),
        w("fd06", "بستنی", TakhtehGachiCategory.FOOD, E),
        w("fd07", "کیک", TakhtehGachiCategory.FOOD, E),
        w("fd08", "نان", TakhtehGachiCategory.FOOD, E, "بربری", "سنگک"),
        w("fd09", "تخم‌مرغ", TakhtehGachiCategory.FOOD, E, "تخم مرغ"),
        w("fd10", "هویج", TakhtehGachiCategory.FOOD, E),
        w("fd11", "ذرت", TakhtehGachiCategory.FOOD, E, "بلال"),
        w("fd12", "آناناس", TakhtehGachiCategory.FOOD, E),
        w("fd13", "توت‌فرنگی", TakhtehGachiCategory.FOOD, E, "توت فرنگی"),
        w("fd14", "گیلاس", TakhtehGachiCategory.FOOD, E),
        w("fd15", "انگور", TakhtehGachiCategory.FOOD, E),
        w("fd16", "قارچ", TakhtehGachiCategory.FOOD, E),
        w("fd17", "کباب کوبیده", TakhtehGachiCategory.FOOD, M, "کباب"),
        w("fd18", "قورمه‌سبزی", TakhtehGachiCategory.FOOD, M, "قرمه سبزی"),
        w("fd19", "آبگوشت", TakhtehGachiCategory.FOOD, M, "دیزی"),
        w("fd20", "آش رشته", TakhtehGachiCategory.FOOD, M, "آش"),
        w("fd21", "فلافل", TakhtehGachiCategory.FOOD, M),
        w("fd22", "سوشی", TakhtehGachiCategory.FOOD, M),
        w("fd23", "ماکارونی", TakhtehGachiCategory.FOOD, M, "اسپاگتی"),
        w("fd24", "سوپ", TakhtehGachiCategory.FOOD, E),
        w("fd25", "سیب‌زمینی سرخ‌کرده", TakhtehGachiCategory.FOOD, M, "سیب زمینی"),
        w("fd26", "دونات", TakhtehGachiCategory.FOOD, M),
        w("fd27", "کروسان", TakhtehGachiCategory.FOOD, H),
        w("fd28", "زولبیا و بامیه", TakhtehGachiCategory.FOOD, H, "زولبیا بامیه"),
        w("fd29", "باقلوا", TakhtehGachiCategory.FOOD, H),
        w("fd30", "پشمک", TakhtehGachiCategory.FOOD, M),
        w("fd31", "ذغال‌اخته", TakhtehGachiCategory.FOOD, H),
        w("fd32", "بادمجان", TakhtehGachiCategory.FOOD, E),
        w("fd33", "کلم بروکلی", TakhtehGachiCategory.FOOD, M, "بروکلی"),
        w("fd34", "فلفل دلمه‌ای", TakhtehGachiCategory.FOOD, M, "فلفل دلمه"),
        w("fd35", "سیر", TakhtehGachiCategory.FOOD, E),
        w("fd36", "پیاز", TakhtehGachiCategory.FOOD, E),
        w("fd37", "لیموترش", TakhtehGachiCategory.FOOD, E, "لیمو"),
        w("fd38", "انار", TakhtehGachiCategory.FOOD, E),
        w("fd39", "خرما", TakhtehGachiCategory.FOOD, M),
        w("fd40", "پسته", TakhtehGachiCategory.FOOD, M),
        w("fd41", "چای نبات", TakhtehGachiCategory.FOOD, M, "چای"),
        w("fd42", "قهوه ترک", TakhtehGachiCategory.FOOD, M, "قهوه"),
        w("fd43", "شربت سکنجبین", TakhtehGachiCategory.FOOD, H, "سکنجبین"),
        w("fd44", "دوغ", TakhtehGachiCategory.FOOD, M),
        w("fd45", "ته‌دیگ", TakhtehGachiCategory.FOOD, H, "ته دیگ"),
        w("fd46", "میرزاقاسمی", TakhtehGachiCategory.FOOD, H, "میرزا قاسمی"),
        w("fd47", "فسنجان", TakhtehGachiCategory.FOOD, H),
        w("fd48", "حلیم", TakhtehGachiCategory.FOOD, M),
        w("fd49", "شله‌زرد", TakhtehGachiCategory.FOOD, H, "شله زرد"),
        w("fd50", "فالوده", TakhtehGachiCategory.FOOD, H),
        w("fd51", "پاپ‌کورن", TakhtehGachiCategory.FOOD, E, "ذرت بو داده", "پاپ کورن"),
        w("fd52", "پنیر پیتزا", TakhtehGachiCategory.FOOD, M, "پنیر"),
        w("fd53", "عسل", TakhtehGachiCategory.FOOD, E),
        w("fd54", "نوتلا", TakhtehGachiCategory.FOOD, M),
        w("fd55", "سمبوسه", TakhtehGachiCategory.FOOD, M)
    )

    private val jobs = listOf(
        w("jb01", "دکتر", TakhtehGachiCategory.JOBS, E, "پزشک"),
        w("jb02", "آتش‌نشان", TakhtehGachiCategory.JOBS, E, "آتش نشان"),
        w("jb03", "پلیس", TakhtehGachiCategory.JOBS, E),
        w("jb04", "معلم", TakhtehGachiCategory.JOBS, E, "آموزگار"),
        w("jb05", "آشپز", TakhtehGachiCategory.JOBS, E, "سرآشپز"),
        w("jb06", "نانوا", TakhtehGachiCategory.JOBS, E),
        w("jb07", "کشاورز", TakhtehGachiCategory.JOBS, E),
        w("jb08", "نقاش", TakhtehGachiCategory.JOBS, E),
        w("jb09", "خلبان", TakhtehGachiCategory.JOBS, E),
        w("jb10", "فضانورد", TakhtehGachiCategory.JOBS, M),
        w("jb11", "دندان‌پزشک", TakhtehGachiCategory.JOBS, M, "دندانپزشک"),
        w("jb12", "پرستار", TakhtehGachiCategory.JOBS, E),
        w("jb13", "نجار", TakhtehGachiCategory.JOBS, M),
        w("jb14", "آهنگر", TakhtehGachiCategory.JOBS, M),
        w("jb15", "خیاط", TakhtehGachiCategory.JOBS, E),
        w("jb16", "آرایشگر", TakhtehGachiCategory.JOBS, M),
        w("jb17", "عکاس", TakhtehGachiCategory.JOBS, M),
        w("jb18", "خبرنگار", TakhtehGachiCategory.JOBS, M),
        w("jb19", "قاضی", TakhtehGachiCategory.JOBS, M),
        w("jb20", "وکیل", TakhtehGachiCategory.JOBS, H),
        w("jb21", "معمار", TakhtehGachiCategory.JOBS, H),
        w("jb22", "مهندس", TakhtehGachiCategory.JOBS, M),
        w("jb23", "برنامه‌نویس", TakhtehGachiCategory.JOBS, M, "برنامه نویس"),
        w("jb24", "غواص", TakhtehGachiCategory.JOBS, M),
        w("jb25", "ماهیگیر", TakhtehGachiCategory.JOBS, E),
        w("jb26", "کوهنورد", TakhtehGachiCategory.JOBS, M),
        w("jb27", "خواننده", TakhtehGachiCategory.JOBS, E),
        w("jb28", "نوازنده", TakhtehGachiCategory.JOBS, M),
        w("jb29", "بازیگر", TakhtehGachiCategory.JOBS, M),
        w("jb30", "کارگردان", TakhtehGachiCategory.JOBS, H),
        w("jb31", "شعبده‌باز", TakhtehGachiCategory.JOBS, M, "جادوگر", "شعبده باز"),
        w("jb32", "دلقک", TakhtehGachiCategory.JOBS, E),
        w("jb33", "راننده تاکسی", TakhtehGachiCategory.JOBS, M, "راننده"),
        w("jb34", "پستچی", TakhtehGachiCategory.JOBS, M, "نامه رسان"),
        w("jb35", "کتابدار", TakhtehGachiCategory.JOBS, H),
        w("jb36", "باستان‌شناس", TakhtehGachiCategory.JOBS, H, "باستان شناس"),
        w("jb37", "ستاره‌شناس", TakhtehGachiCategory.JOBS, H, "منجم"),
        w("jb38", "شیمیدان", TakhtehGachiCategory.JOBS, H, "دانشمند"),
        w("jb39", "دامپزشک", TakhtehGachiCategory.JOBS, M),
        w("jb40", "نان‌سفری", TakhtehGachiCategory.JOBS, H, "شیرینی‌پز"),
        w("jb41", "باغبان", TakhtehGachiCategory.JOBS, E),
        w("jb42", "سنگتراش", TakhtehGachiCategory.JOBS, H, "مجسمه‌ساز"),
        w("jb43", "کوزه‌گر", TakhtehGachiCategory.JOBS, H, "سفالگر"),
        w("jb44", "فرش‌باف", TakhtehGachiCategory.JOBS, H, "قالیباف"),
        w("jb45", "کارآگاه", TakhtehGachiCategory.JOBS, M),
        w("jb46", "سرباز", TakhtehGachiCategory.JOBS, E),
        w("jb47", "داور فوتبال", TakhtehGachiCategory.JOBS, M, "داور"),
        w("jb48", "مربی", TakhtehGachiCategory.JOBS, H),
        w("jb49", "ناخدا", TakhtehGachiCategory.JOBS, M, "کاپیتان کشتی"),
        w("jb50", "چوپان", TakhtehGachiCategory.JOBS, M)
    ).map { if (it.id == "jb40") it.copy(textFa = "قناد", synonymsFa = listOf("شیرینی‌پز", "شیرینی پز")) else it }

    private val places = listOf(
        w("pl01", "مدرسه", TakhtehGachiCategory.PLACES, E),
        w("pl02", "بیمارستان", TakhtehGachiCategory.PLACES, E),
        w("pl03", "فرودگاه", TakhtehGachiCategory.PLACES, E),
        w("pl04", "ساحل", TakhtehGachiCategory.PLACES, E, "دریا"),
        w("pl05", "کوه", TakhtehGachiCategory.PLACES, E),
        w("pl06", "جنگل", TakhtehGachiCategory.PLACES, E),
        w("pl07", "کویر", TakhtehGachiCategory.PLACES, M, "بیابان"),
        w("pl08", "جزیره", TakhtehGachiCategory.PLACES, E),
        w("pl09", "آتشفشان", TakhtehGachiCategory.PLACES, M),
        w("pl10", "آبشار", TakhtehGachiCategory.PLACES, E),
        w("pl11", "غار", TakhtehGachiCategory.PLACES, M),
        w("pl12", "پارک", TakhtehGachiCategory.PLACES, E),
        w("pl13", "شهربازی", TakhtehGachiCategory.PLACES, M),
        w("pl14", "سینما", TakhtehGachiCategory.PLACES, E),
        w("pl15", "کتابخانه", TakhtehGachiCategory.PLACES, M),
        w("pl16", "موزه", TakhtehGachiCategory.PLACES, M),
        w("pl17", "رستوران", TakhtehGachiCategory.PLACES, E),
        w("pl18", "نانوایی", TakhtehGachiCategory.PLACES, M),
        w("pl19", "ورزشگاه", TakhtehGachiCategory.PLACES, M, "استادیوم"),
        w("pl20", "استخر", TakhtehGachiCategory.PLACES, E),
        w("pl21", "باغ وحش", TakhtehGachiCategory.PLACES, M, "باغ‌وحش"),
        w("pl22", "ایستگاه قطار", TakhtehGachiCategory.PLACES, M, "راه آهن"),
        w("pl23", "پمپ بنزین", TakhtehGachiCategory.PLACES, M),
        w("pl24", "فانوس دریایی", TakhtehGachiCategory.PLACES, M),
        w("pl25", "تخت جمشید", TakhtehGachiCategory.PLACES, H),
        w("pl26", "برج میلاد", TakhtehGachiCategory.PLACES, M),
        w("pl27", "برج آزادی", TakhtehGachiCategory.PLACES, M),
        w("pl28", "سی‌وسه‌پل", TakhtehGachiCategory.PLACES, H, "سی و سه پل"),
        w("pl29", "برج ایفل", TakhtehGachiCategory.PLACES, M),
        w("pl30", "اهرام مصر", TakhtehGachiCategory.PLACES, M, "هرم"),
        w("pl31", "دیوار چین", TakhtehGachiCategory.PLACES, H),
        w("pl32", "تاج محل", TakhtehGachiCategory.PLACES, H),
        w("pl33", "برج پیزا", TakhtehGachiCategory.PLACES, M),
        w("pl34", "مسجد", TakhtehGachiCategory.PLACES, E),
        w("pl35", "قلعه", TakhtehGachiCategory.PLACES, E),
        w("pl36", "زندان", TakhtehGachiCategory.PLACES, M),
        w("pl37", "مزرعه", TakhtehGachiCategory.PLACES, E),
        w("pl38", "کارخانه", TakhtehGachiCategory.PLACES, M),
        w("pl39", "بازار سنتی", TakhtehGachiCategory.PLACES, H, "بازار"),
        w("pl40", "قهوه‌خانه", TakhtehGachiCategory.PLACES, H, "چایخانه"),
        w("pl41", "بندر", TakhtehGachiCategory.PLACES, H, "اسکله"),
        w("pl42", "آسمان‌خراش", TakhtehGachiCategory.PLACES, M, "برج"),
        w("pl43", "کافه", TakhtehGachiCategory.PLACES, E),
        w("pl44", "آکواریوم", TakhtehGachiCategory.PLACES, M),
        w("pl45", "سیرک", TakhtehGachiCategory.PLACES, M),
        w("pl46", "پشت‌بام", TakhtehGachiCategory.PLACES, M, "پشت بام"),
        w("pl47", "ایستگاه فضایی", TakhtehGachiCategory.PLACES, H),
        w("pl48", "قطب شمال", TakhtehGachiCategory.PLACES, H),
        w("pl49", "آزمایشگاه", TakhtehGachiCategory.PLACES, M),
        w("pl50", "باشگاه ورزشی", TakhtehGachiCategory.PLACES, M, "باشگاه")
    )

    private val proverbs = listOf(
        w("pr01", "شتر دیدی ندیدی", TakhtehGachiCategory.PROVERBS, H),
        w("pr02", "کاسه داغ‌تر از آش", TakhtehGachiCategory.PROVERBS, H, "کاسه داغ تر از آش"),
        w("pr03", "مار از پونه بدش می‌آید", TakhtehGachiCategory.PROVERBS, H),
        w("pr04", "گربه‌اش را دم حجله می‌کشد", TakhtehGachiCategory.PROVERBS, H, "گربه دم حجله"),
        w("pr05", "آسمان به زمین می‌آید", TakhtehGachiCategory.PROVERBS, H),
        w("pr06", "آب در هاون کوبیدن", TakhtehGachiCategory.PROVERBS, H),
        w("pr07", "تخم مرغ دزد شتر دزد می‌شود", TakhtehGachiCategory.PROVERBS, H),
        w("pr08", "پایش را توی یک کفش کرده", TakhtehGachiCategory.PROVERBS, H, "پا توی یک کفش"),
        w("pr09", "چوب دوسر طلا", TakhtehGachiCategory.PROVERBS, H),
        w("pr10", "سنگ مفت گنجشک مفت", TakhtehGachiCategory.PROVERBS, H),
        w("pr11", "خر برفت و خر برفت", TakhtehGachiCategory.PROVERBS, H),
        w("pr12", "دست روی دست گذاشتن", TakhtehGachiCategory.PROVERBS, M),
        w("pr13", "سر بی‌کلاه ماندن", TakhtehGachiCategory.PROVERBS, M),
        w("pr14", "آشپز که دوتا شد", TakhtehGachiCategory.PROVERBS, H),
        w("pr15", "از این گوش می‌گیرد از آن گوش در می‌کند", TakhtehGachiCategory.PROVERBS, H),
        w("pr16", "تیر خلاص", TakhtehGachiCategory.PROVERBS, M),
        w("pr17", "کلاه گذاشتن سر کسی", TakhtehGachiCategory.PROVERBS, M, "کلاه سر کسی"),
        w("pr18", "بادنجان بم آفت ندارد", TakhtehGachiCategory.PROVERBS, H),
        w("pr19", "ماهی را هر وقت از آب بگیری تازه است", TakhtehGachiCategory.PROVERBS, H),
        w("pr20", "یک دست صدا ندارد", TakhtehGachiCategory.PROVERBS, M),
        w("pr21", "کبک سرش را زیر برف می‌کند", TakhtehGachiCategory.PROVERBS, H, "کبک زیر برف"),
        w("pr22", "نوشدارو پس از مرگ سهراب", TakhtehGachiCategory.PROVERBS, H),
        w("pr23", "پسته بی‌مغز", TakhtehGachiCategory.PROVERBS, H),
        w("pr24", "گل بی‌خار", TakhtehGachiCategory.PROVERBS, M),
        w("pr25", "چشم و هم‌چشمی", TakhtehGachiCategory.PROVERBS, H),
        w("pr26", "فیل یاد هندوستان کرده", TakhtehGachiCategory.PROVERBS, H),
        w("pr27", "موش و گربه بازی", TakhtehGachiCategory.PROVERBS, M, "موش و گربه"),
        w("pr28", "آب از سرچشمه گل‌آلود است", TakhtehGachiCategory.PROVERBS, H),
        w("pr29", "زیر کاسه نیم‌کاسه است", TakhtehGachiCategory.PROVERBS, H),
        w("pr30", "دزد ناشی به کاهدان می‌زند", TakhtehGachiCategory.PROVERBS, H),
        w("pr31", "خروس بی‌محل", TakhtehGachiCategory.PROVERBS, M),
        w("pr32", "دو سر ندارد", TakhtehGachiCategory.PROVERBS, H),
        w("pr33", "نردبان موفقیت", TakhtehGachiCategory.PROVERBS, M),
        w("pr34", "نان به نرخ روز خوردن", TakhtehGachiCategory.PROVERBS, H),
        w("pr35", "آب از آسیاب افتادن", TakhtehGachiCategory.PROVERBS, H),
        w("pr36", "دل به دریا زدن", TakhtehGachiCategory.PROVERBS, M),
        w("pr37", "مگس پراندن", TakhtehGachiCategory.PROVERBS, M),
        w("pr38", "کلاغ پر", TakhtehGachiCategory.PROVERBS, M),
        w("pr39", "روباه مکار", TakhtehGachiCategory.PROVERBS, M),
        w("pr40", "آفتاب لب بام", TakhtehGachiCategory.PROVERBS, M),
        w("pr41", "چشم زدن", TakhtehGachiCategory.PROVERBS, M),
        w("pr42", "چهار چشمی مراقب بودن", TakhtehGachiCategory.PROVERBS, H),
        w("pr43", "گرگ باران‌دیده", TakhtehGachiCategory.PROVERBS, H),
        w("pr44", "نعل وارونه زدن", TakhtehGachiCategory.PROVERBS, H),
        w("pr45", "از کاه کوه ساختن", TakhtehGachiCategory.PROVERBS, M),
        w("pr46", "با یک تیر دو نشان زدن", TakhtehGachiCategory.PROVERBS, M, "یک تیر دو نشان"),
        w("pr47", "گوش تا گوش", TakhtehGachiCategory.PROVERBS, M),
        w("pr48", "شیر بی‌یال و دم", TakhtehGachiCategory.PROVERBS, H),
        w("pr49", "سوزن در انبار کاه", TakhtehGachiCategory.PROVERBS, H),
        w("pr50", "چشم‌انداز", TakhtehGachiCategory.PROVERBS, M)
    ).map { if (it.id == "pr50") it.copy(textFa = "سایه خودش می‌ترسد") else it }

    private val movies = listOf(
        w("mv01", "تایتانیک", TakhtehGachiCategory.MOVIES, E),
        w("mv02", "مرد عنکبوتی", TakhtehGachiCategory.MOVIES, E, "اسپایدرمن"),
        w("mv03", "بتمن", TakhtehGachiCategory.MOVIES, E),
        w("mv04", "سوپرمن", TakhtehGachiCategory.MOVIES, E),
        w("mv05", "هری پاتر", TakhtehGachiCategory.MOVIES, M),
        w("mv06", "شیرشاه", TakhtehGachiCategory.MOVIES, E, "شیر شاه"),
        w("mv07", "تام و جری", TakhtehGachiCategory.MOVIES, E),
        w("mv08", "باب اسفنجی", TakhtehGachiCategory.MOVIES, E),
        w("mv09", "یخ‌زده", TakhtehGachiCategory.MOVIES, M, "فروزن"),
        w("mv10", "در جستجوی نمو", TakhtehGachiCategory.MOVIES, M, "نمو"),
        w("mv11", "شرک", TakhtehGachiCategory.MOVIES, E),
        w("mv12", "پاندای کونگ‌فوکار", TakhtehGachiCategory.MOVIES, M, "پاندای کونگ فو کار"),
        w("mv13", "داستان اسباب‌بازی", TakhtehGachiCategory.MOVIES, M),
        w("mv14", "ماتریکس", TakhtehGachiCategory.MOVIES, H),
        w("mv15", "جنگ ستارگان", TakhtehGachiCategory.MOVIES, M),
        w("mv16", "پارک ژوراسیک", TakhtehGachiCategory.MOVIES, M),
        w("mv17", "ارباب حلقه‌ها", TakhtehGachiCategory.MOVIES, H),
        w("mv18", "دزدان دریایی کارائیب", TakhtehGachiCategory.MOVIES, H),
        w("mv19", "کلاه قرمزی", TakhtehGachiCategory.MOVIES, E),
        w("mv20", "پسرخاله", TakhtehGachiCategory.MOVIES, M),
        w("mv21", "پایتخت", TakhtehGachiCategory.MOVIES, M),
        w("mv22", "شب‌های برره", TakhtehGachiCategory.MOVIES, H, "برره"),
        w("mv23", "اجاره‌نشین‌ها", TakhtehGachiCategory.MOVIES, H),
        w("mv24", "مارمولک", TakhtehGachiCategory.MOVIES, M),
        w("mv25", "جدایی نادر از سیمین", TakhtehGachiCategory.MOVIES, H),
        w("mv26", "بچه‌های آسمان", TakhtehGachiCategory.MOVIES, M),
        w("mv27", "کریم‌پور", TakhtehGachiCategory.MOVIES, H),
        w("mv28", "مترو", TakhtehGachiCategory.MOVIES, H),
        w("mv29", "قورباغه", TakhtehGachiCategory.MOVIES, H),
        w("mv30", "شکرستان", TakhtehGachiCategory.MOVIES, M),
        w("mv31", "پلنگ صورتی", TakhtehGachiCategory.MOVIES, E),
        w("mv32", "مینیون‌ها", TakhtehGachiCategory.MOVIES, E, "مینیون"),
        w("mv33", "راتاتویی", TakhtehGachiCategory.MOVIES, M, "موش سرآشپز"),
        w("mv34", "وال‌ای", TakhtehGachiCategory.MOVIES, H, "وال ای"),
        w("mv35", "بالا", TakhtehGachiCategory.MOVIES, M, "آپ"),
        w("mv36", "آواتار", TakhtehGachiCategory.MOVIES, M),
        w("mv37", "تلقین", TakhtehGachiCategory.MOVIES, H, "اینسپشن"),
        w("mv38", "میان ستاره‌ای", TakhtehGachiCategory.MOVIES, H, "اینتراستلار"),
        w("mv39", "جوکر", TakhtehGachiCategory.MOVIES, M),
        w("mv40", "آرواره‌ها", TakhtehGachiCategory.MOVIES, H, "آرواره ها"),
        w("mv41", "سیندرلا", TakhtehGachiCategory.MOVIES, M),
        w("mv42", "سفیدبرفی", TakhtehGachiCategory.MOVIES, E),
        w("mv43", "پینوکیو", TakhtehGachiCategory.MOVIES, E),
        w("mv44", "رابین هود", TakhtehGachiCategory.MOVIES, M),
        w("mv45", "علاءالدین", TakhtehGachiCategory.MOVIES, M),
        w("mv46", "زوتوپیا", TakhtehGachiCategory.MOVIES, M),
        w("mv47", "کوکو", TakhtehGachiCategory.MOVIES, M),
        w("mv48", "شیرهای دریایی", TakhtehGachiCategory.MOVIES, H),
        w("mv49", "فیلشاه", TakhtehGachiCategory.MOVIES, M),
        w("mv50", "ماشین‌ها", TakhtehGachiCategory.MOVIES, E)
    ).map {
        when (it.id) {
            "mv27" -> it.copy(textFa = "مختارنامه")
            "mv28" -> it.copy(textFa = "بریکینگ بد", synonymsFa = listOf("افسارگسیخته"))
            "mv29" -> it.copy(textFa = "شهرزاد")
            "mv48" -> it.copy(textFa = "سفر به ماه")
            else -> it
        }
    }

    private val actions = listOf(
        w("ac01", "شنا کردن", TakhtehGachiCategory.ACTIONS, E, "شنا"),
        w("ac02", "پریدن", TakhtehGachiCategory.ACTIONS, E),
        w("ac03", "خوابیدن", TakhtehGachiCategory.ACTIONS, E, "خواب"),
        w("ac04", "دویدن", TakhtehGachiCategory.ACTIONS, E),
        w("ac05", "گریه کردن", TakhtehGachiCategory.ACTIONS, E, "گریه"),
        w("ac06", "خندیدن", TakhtehGachiCategory.ACTIONS, E, "خنده"),
        w("ac07", "آشپزی", TakhtehGachiCategory.ACTIONS, E, "پخت و پز"),
        w("ac08", "ماهیگیری", TakhtehGachiCategory.ACTIONS, E),
        w("ac09", "کتاب خواندن", TakhtehGachiCategory.ACTIONS, E, "مطالعه"),
        w("ac10", "سلفی گرفتن", TakhtehGachiCategory.ACTIONS, E, "سلفی"),
        w("ac11", "عطسه کردن", TakhtehGachiCategory.ACTIONS, M, "عطسه"),
        w("ac12", "خمیازه", TakhtehGachiCategory.ACTIONS, M),
        w("ac13", "اسکی روی برف", TakhtehGachiCategory.ACTIONS, M, "اسکی"),
        w("ac14", "چتربازی", TakhtehGachiCategory.ACTIONS, M, "سقوط آزاد"),
        w("ac15", "قایقرانی", TakhtehGachiCategory.ACTIONS, M),
        w("ac16", "شطرنج بازی کردن", TakhtehGachiCategory.ACTIONS, M, "شطرنج"),
        w("ac17", "گل زدن", TakhtehGachiCategory.ACTIONS, M, "شوت زدن"),
        w("ac18", "بادکنک باد کردن", TakhtehGachiCategory.ACTIONS, M),
        w("ac19", "آدامس باد کردن", TakhtehGachiCategory.ACTIONS, M),
        w("ac20", "طناب زدن", TakhtehGachiCategory.ACTIONS, E),
        w("ac21", "ماشین شستن", TakhtehGachiCategory.ACTIONS, M),
        w("ac22", "لبخند", TakhtehGachiCategory.ACTIONS, E),
        w("ac23", "رویا پردازی", TakhtehGachiCategory.ACTIONS, H, "رویا", "خواب دیدن"),
        w("ac24", "دلتنگی", TakhtehGachiCategory.ACTIONS, H),
        w("ac25", "آزادی", TakhtehGachiCategory.ACTIONS, H),
        w("ac26", "عدالت", TakhtehGachiCategory.ACTIONS, H),
        w("ac27", "انرژی", TakhtehGachiCategory.ACTIONS, H),
        w("ac28", "جاذبه", TakhtehGachiCategory.ACTIONS, H),
        w("ac29", "اکسیژن", TakhtehGachiCategory.ACTIONS, H),
        w("ac30", "پژواک", TakhtehGachiCategory.ACTIONS, H, "اکو"),
        w("ac31", "خورشیدگرفتگی", TakhtehGachiCategory.ACTIONS, H, "کسوف"),
        w("ac32", "رنگین‌کمان", TakhtehGachiCategory.ACTIONS, E, "رنگین کمان"),
        w("ac33", "زلزله", TakhtehGachiCategory.ACTIONS, M),
        w("ac34", "رعد و برق", TakhtehGachiCategory.ACTIONS, E, "صاعقه"),
        w("ac35", "سفر در زمان", TakhtehGachiCategory.ACTIONS, H),
        w("ac36", "ترافیک", TakhtehGachiCategory.ACTIONS, M),
        w("ac37", "تولد", TakhtehGachiCategory.ACTIONS, E, "جشن تولد"),
        w("ac38", "فارغ‌التحصیلی", TakhtehGachiCategory.ACTIONS, H, "فارغ التحصیلی"),
        w("ac39", "ازدواج", TakhtehGachiCategory.ACTIONS, M, "عروسی"),
        w("ac40", "آشتی", TakhtehGachiCategory.ACTIONS, M),
        w("ac41", "مسابقه", TakhtehGachiCategory.ACTIONS, M),
        w("ac42", "خسته", TakhtehGachiCategory.ACTIONS, M, "خستگی"),
        w("ac43", "شگفت‌زده", TakhtehGachiCategory.ACTIONS, M, "تعجب"),
        w("ac44", "ترسیدن", TakhtehGachiCategory.ACTIONS, E, "ترس"),
        w("ac45", "کشف کردن", TakhtehGachiCategory.ACTIONS, H, "اکتشاف")
    )

    val allBuiltInWords: List<TakhtehGachiWord> =
        animals + objects + food + jobs + places + proverbs + movies + actions

    fun poolForConfig(config: TakhtehGachiConfig): List<TakhtehGachiWord> {
        val base = allBuiltInWords.filter { it.category in config.enabledCategories }
        val custom = config.customWords.mapIndexed { idx, raw ->
            val norm = PersianWordNormalizer.normalize(raw)
            val difficulty = when {
                norm.length <= 5 -> TakhtehGachiDifficulty.EASY
                norm.length <= 10 -> TakhtehGachiDifficulty.MEDIUM
                else -> TakhtehGachiDifficulty.HARD
            }
            TakhtehGachiWord(
                id = "custom_$idx",
                textFa = raw.trim(),
                category = TakhtehGachiCategory.CUSTOM,
                difficulty = difficulty,
                synonymsFa = emptyList(),
                hintTagFa = TakhtehGachiCategory.CUSTOM.titleFa
            )
        }
        return (base + custom).ifEmpty { allBuiltInWords }
    }

    /**
     * انتخاب قطعی ۳ واژه متمایز در سه سطح آسان / متوسط / سخت برای شروع هر نوبت.
     */
    fun drawThreeChoices(
        config: TakhtehGachiConfig,
        usedWordIds: Set<String>,
        seed: Long
    ): List<TakhtehGachiWord> {
        val rng = Random(seed)
        val pool = poolForConfig(config)
        val available = pool.filter { it.id !in usedWordIds }.ifEmpty { pool }
        val picked = ArrayList<TakhtehGachiWord>(3)
        val pickedIds = HashSet<String>()

        for (tier in listOf(
            TakhtehGachiDifficulty.EASY,
            TakhtehGachiDifficulty.MEDIUM,
            TakhtehGachiDifficulty.HARD
        )) {
            val tierPool = available.filter { it.difficulty == tier && it.id !in pickedIds }
                .ifEmpty { pool.filter { it.difficulty == tier && it.id !in pickedIds } }
                .ifEmpty { available.filter { it.id !in pickedIds } }
                .ifEmpty { pool }
            val chosen = tierPool[rng.nextInt(tierPool.size)]
            picked += chosen
            pickedIds += chosen.id
        }
        return picked
    }

    /**
     * انتخاب ۱ واژه جایگزین جدید هنگام استفاده از تنها امکان تعویض (`-10s`).
     */
    fun drawReplacementWord(
        config: TakhtehGachiConfig,
        preferredDifficulty: TakhtehGachiDifficulty,
        usedWordIds: Set<String>,
        seed: Long
    ): TakhtehGachiWord {
        val rng = Random(seed)
        val pool = poolForConfig(config)
        val candidates = pool.filter { it.id !in usedWordIds && it.difficulty == preferredDifficulty }
            .ifEmpty { pool.filter { it.id !in usedWordIds } }
            .ifEmpty { pool }
        return candidates[rng.nextInt(candidates.size)]
    }

    /**
     * ساخت بذری قطعی از SHA-256 برای انتخاب واژه یا حرف راهنمای ثانیه ۳۰.
     */
    fun deterministicSeedLong(vararg parts: String): Long {
        val md = MessageDigest.getInstance("SHA-256")
        parts.forEach { part ->
            val b = part.toByteArray(Charsets.UTF_8)
            md.update(b)
            md.update(0.toByte())
        }
        val d = md.digest()
        var out = 0L
        for (i in 0 until 8) {
            out = (out shl 8) or (d[i].toLong() and 0xFFL)
        }
        return out
    }

    /**
     * انتخاب قطعی یک اندیس حرف آشکارنشده و غیرفاصله برای راهنمای ثانیه ۳۰ / ۶۰.
     */
    fun pickHintIndex(
        matchId: String,
        turnNumber: Int,
        swapCount: Int,
        normalizedWord: String,
        alreadyRevealed: Set<Int>
    ): Int? {
        val eligible = ArrayList<Int>()
        for (i in normalizedWord.indices) {
            val ch = normalizedWord[i]
            if (!ch.isWhitespace() && i !in alreadyRevealed) {
                eligible += i
            }
        }
        if (eligible.isEmpty()) return null
        val seed = deterministicSeedLong("hint", matchId, turnNumber.toString(), swapCount.toString(), alreadyRevealed.size.toString())
        val idx = ((seed and Long.MAX_VALUE) % eligible.size.toLong()).toInt()
        return eligible[idx]
    }
}
