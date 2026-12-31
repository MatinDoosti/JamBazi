package com.example.game.dastehjoor

import com.example.game.esmfamil.PersianWordNormalizer
import java.security.MessageDigest

/**
 * کاتالوگ رسمی ۱۶ دسته × ۴ کارت (۶۴ کارت فارسی مصور) + پشتیبانی از ساخت تا ۸ دسته سفارشی.
 */
object DastehJoorCategoryCatalog {

    val builtInCategories: List<DastehJoorCategory> = listOf(
        DastehJoorCategory(
            id = "animals",
            titleFa = "حیوانات",
            iconKey = "paw",
            colorHex = 0xFFD97706L,
            itemsFa = listOf("شیر", "عقاب", "دلفین", "پاندا")
        ),
        DastehJoorCategory(
            id = "fruits",
            titleFa = "میوه‌ها",
            iconKey = "fruit",
            colorHex = 0xFFDC2626L,
            itemsFa = listOf("انار", "هندوانه", "توت‌فرنگی", "انبه")
        ),
        DastehJoorCategory(
            id = "jobs",
            titleFa = "مشاغل",
            iconKey = "briefcase",
            colorHex = 0xFF2563EBL,
            itemsFa = listOf("پزشک", "معمار", "خلبان", "آشپز")
        ),
        DastehJoorCategory(
            id = "cities",
            titleFa = "شهرهای ایران",
            iconKey = "city",
            colorHex = 0xFF0D9488L,
            itemsFa = listOf("اصفهان", "شیراز", "تبریز", "مشهد")
        ),
        DastehJoorCategory(
            id = "foods",
            titleFa = "غذاهای ایرانی",
            iconKey = "food",
            colorHex = 0xFFEA580CL,
            itemsFa = listOf("قورمه‌سبزی", "ته‌چین", "آش رشته", "کباب")
        ),
        DastehJoorCategory(
            id = "instruments",
            titleFa = "سازهای موسیقی",
            iconKey = "music",
            colorHex = 0xFF7C3AEDL,
            itemsFa = listOf("تار", "سنتور", "دف", "کمانچه")
        ),
        DastehJoorCategory(
            id = "sports",
            titleFa = "ورزش‌ها",
            iconKey = "sport",
            colorHex = 0xFF16A34AL,
            itemsFa = listOf("فوتبال", "والیبال", "شنا", "شطرنج")
        ),
        DastehJoorCategory(
            id = "nature",
            titleFa = "طبیعت",
            iconKey = "leaf",
            colorHex = 0xFF15803DL,
            itemsFa = listOf("کوه", "دریا", "جنگل", "بیابان")
        ),
        DastehJoorCategory(
            id = "vehicles",
            titleFa = "وسایل نقلیه",
            iconKey = "vehicle",
            colorHex = 0xFF0284C7L,
            itemsFa = listOf("قطار", "هواپیما", "کشتی", "دوچرخه")
        ),
        DastehJoorCategory(
            id = "home",
            titleFa = "لوازم خانه",
            iconKey = "home",
            colorHex = 0xFFB45309L,
            itemsFa = listOf("سماور", "قالیچه", "آباژور", "ساعت")
        ),
        DastehJoorCategory(
            id = "colors",
            titleFa = "رنگ‌های سنتی",
            iconKey = "palette",
            colorHex = 0xFFDB2777L,
            itemsFa = listOf("لاجوردی", "فیروزه‌ای", "زعفرانی", "یاقوتی")
        ),
        DastehJoorCategory(
            id = "landmarks",
            titleFa = "بناهای تاریخی",
            iconKey = "landmark",
            colorHex = 0xFF9333EAL,
            itemsFa = listOf("تخت‌جمشید", "نقش‌جهان", "برج آزادی", "ارگ بم")
        ),
        DastehJoorCategory(
            id = "clothing",
            titleFa = "لباس‌ها",
            iconKey = "shirt",
            colorHex = 0xFFE11D48L,
            itemsFa = listOf("شال", "کلاه", "پالتو", "گیوه")
        ),
        DastehJoorCategory(
            id = "tech",
            titleFa = "فناوری",
            iconKey = "cpu",
            colorHex = 0xFF4F46E5L,
            itemsFa = listOf("رایانه", "ماهواره", "ربات", "میکروسکوپ")
        ),
        DastehJoorCategory(
            id = "space",
            titleFa = "آسمان و فضا",
            iconKey = "star",
            colorHex = 0xFF334155L,
            itemsFa = listOf("خورشید", "ماه", "ستاره", "کهکشان")
        ),
        DastehJoorCategory(
            id = "tools",
            titleFa = "ابزارها",
            iconKey = "tool",
            colorHex = 0xFF65A30DL,
            itemsFa = listOf("چکش", "آچار", "قطب‌نما", "ذره‌بین")
        )
    )

    val customColorPalette: List<Long> = listOf(
        0xFF0E7490L,
        0xFFA21CAFL,
        0xFFBE123CL,
        0xFFCA8A04L,
        0xFF4338CAL,
        0xFF0F766EL,
        0xFF9A3412L,
        0xFF475569L
    )

    fun allAvailableCategories(config: DastehJoorConfig): List<DastehJoorCategory> =
        builtInCategories + config.customCategories

    fun selectCategoriesForMatch(
        config: DastehJoorConfig,
        playerCount: Int,
        matchSeed: ByteArray,
        roundIndex: Int
    ): List<DastehJoorCategory> {
        val pool = allAvailableCategories(config)
        val filtered = if (config.enabledCategoryIds.isNotEmpty()) {
            val wanted = config.enabledCategoryIds.toSet()
            val picked = pool.filter { it.id in wanted }
            if (picked.size >= playerCount) picked else pool
        } else {
            pool
        }
        val ranked = filtered.sortedBy { cat ->
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(matchSeed)
            digest.update(byteArrayOf((roundIndex ushr 8).toByte(), roundIndex.toByte()))
            digest.update(cat.id.toByteArray(Charsets.UTF_8))
            val h = digest.digest()
            ((h[0].toInt() and 0xFF) shl 24) or
                ((h[1].toInt() and 0xFF) shl 16) or
                ((h[2].toInt() and 0xFF) shl 8) or
                (h[3].toInt() and 0xFF)
        }
        return ranked.take(playerCount.coerceIn(DastehJoorConstants.MIN_PLAYERS, DastehJoorConstants.MAX_PLAYERS))
    }

    fun buildDeckCodes(categories: List<DastehJoorCategory>): List<String> {
        val codes = ArrayList<String>(categories.size * DastehJoorConstants.CARDS_PER_CATEGORY)
        for (cat in categories) {
            repeat(DastehJoorConstants.CARDS_PER_CATEGORY) { idx ->
                codes += "${cat.id}:$idx"
            }
        }
        return codes
    }

    fun resolveCard(
        cardCode: String,
        customCategories: List<DastehJoorCategory> = emptyList()
    ): DastehJoorCard {
        val parsed = DastehJoorCard.parseCode(cardCode)
        val catId = parsed?.first ?: cardCode
        val idx = parsed?.second ?: 0
        val category = builtInCategories.firstOrNull { it.id == catId }
            ?: customCategories.firstOrNull { it.id == catId }
        if (category != null) {
            return DastehJoorCard(
                cardCode = cardCode,
                categoryId = category.id,
                variantIndex = idx,
                titleFa = category.itemsFa[idx],
                categoryTitleFa = category.titleFa,
                iconKey = category.iconKey,
                colorHex = category.colorHex
            )
        }
        return DastehJoorCard(
            cardCode = cardCode,
            categoryId = catId,
            variantIndex = idx,
            titleFa = "کارت ${idx + 1}",
            categoryTitleFa = catId,
            iconKey = "star",
            colorHex = 0xFF0F766EL
        )
    }

    /**
     * اعتبارسنجی یک دسته سفارشی با نرمال‌سازی حروف فارسی (`PersianWordNormalizer`).
     */
    fun validateCustomCategory(
        titleFa: String,
        itemsFa: List<String>,
        existingCategories: List<DastehJoorCategory>,
        editingId: String? = null
    ): Result<DastehJoorCategory> {
        val cleanTitle = titleFa.trim()
        if (cleanTitle.length < 2) {
            return Result.failure(IllegalArgumentException("نام دسته باید حداقل ۲ حرف باشد."))
        }
        val normTitle = PersianWordNormalizer.normalize(cleanTitle)
        val duplicateTitle = existingCategories.any {
            it.id != editingId && PersianWordNormalizer.normalize(it.titleFa) == normTitle
        }
        if (duplicateTitle) {
            return Result.failure(IllegalArgumentException("دسته‌ای با نام «$cleanTitle» از قبل وجود دارد."))
        }
        val cleanItems = itemsFa.map { it.trim() }
        if (cleanItems.size != DastehJoorConstants.CARDS_PER_CATEGORY || cleanItems.any { it.isBlank() }) {
            return Result.failure(IllegalArgumentException("هر دسته باید دقیقاً ۴ کارت غیرخالی داشته باشد."))
        }
        val normItems = cleanItems.map { PersianWordNormalizer.normalize(it) }
        if (normItems.distinct().size != DastehJoorConstants.CARDS_PER_CATEGORY) {
            return Result.failure(IllegalArgumentException("نام ۴ کارت درون یک دسته نباید تکراری باشد."))
        }
        val customCount = existingCategories.count { it.isCustom && it.id != editingId }
        if (editingId == null && customCount >= DastehJoorConstants.MAX_CUSTOM_CATEGORIES) {
            return Result.failure(IllegalArgumentException("حداکثر ۸ دسته سفارشی مجاز است."))
        }
        val id = editingId ?: nextCustomId(existingCategories)
        val color = customColorPalette[id.hashCode().and(0x7FFF_FFFF) % customColorPalette.size]
        return Result.success(
            DastehJoorCategory(
                id = id,
                titleFa = cleanTitle,
                iconKey = "custom",
                colorHex = color,
                itemsFa = cleanItems,
                isCustom = true
            )
        )
    }

    private fun nextCustomId(existing: List<DastehJoorCategory>): String {
        val used = existing.map { it.id }.toSet()
        for (i in 0 until 64) {
            val candidate = "custom_$i"
            if (candidate !in used) return candidate
        }
        return "custom_${existing.size}"
    }

    /**
     * رمزگذاری امن و فشرده دسته‌های سفارشی برای نگهداری در `config: Map<String, String>`.
     * فرمت: هر دسته با `\n` جدا می‌شود: `id|title|colorHex|item0~item1~item2~item3`
     */
    fun encodeCustomCategories(categories: List<DastehJoorCategory>): String {
        if (categories.isEmpty()) return ""
        return categories.take(DastehJoorConstants.MAX_CUSTOM_CATEGORIES).joinToString("\n") { cat ->
            val safeTitle = sanitizeField(cat.titleFa)
            val safeItems = cat.itemsFa.joinToString("~") { sanitizeField(it) }
            "${sanitizeField(cat.id)}|$safeTitle|${cat.colorHex.toString(16)}|$safeItems"
        }
    }

    fun decodeCustomCategories(raw: String): List<DastehJoorCategory> {
        if (raw.isBlank()) return emptyList()
        val result = ArrayList<DastehJoorCategory>()
        for (line in raw.lineSequence()) {
            val parts = line.split("|")
            if (parts.size != 4) continue
            val id = parts[0].trim()
            val title = parts[1].trim()
            val color = parts[2].trim().toLongOrNull(16) ?: customColorPalette[result.size % customColorPalette.size]
            val items = parts[3].split("~").map { it.trim() }.filter { it.isNotEmpty() }
            if (id.isNotEmpty() && title.isNotEmpty() && items.size == DastehJoorConstants.CARDS_PER_CATEGORY) {
                result += DastehJoorCategory(
                    id = id,
                    titleFa = title,
                    iconKey = "custom",
                    colorHex = color,
                    itemsFa = items,
                    isCustom = true
                )
            }
            if (result.size >= DastehJoorConstants.MAX_CUSTOM_CATEGORIES) break
        }
        return result
    }

    private fun sanitizeField(value: String): String =
        value.replace("|", " ").replace("~", " ").replace("\n", " ").replace("\r", " ").trim()
}
