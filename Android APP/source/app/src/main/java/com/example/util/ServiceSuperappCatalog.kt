package com.example.util

import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.TechnicianEntity
import kotlin.math.ln
import kotlin.math.roundToLong

enum class SuperappCategoryGroup(val key: String, val persianLabel: String) {
    ALL("ALL", "همه خدمات"),
    BUILDING_TECH("BUILDING_TECH", "فنی و ساختمان"),
    CLEANING_HOME("CLEANING_HOME", "نظافت و لوازم خانگی"),
    RENOVATION_MOVING("RENOVATION_MOVING", "بازسازی و حمل‌بار"),
    AUTO_LIFESTYLE("AUTO_LIFESTYLE", "خودرو، سلامت و روزمره")
}

data class SuperappSubService(
    val id: String,
    val categoryKey: String,
    val title: String,
    val shortHint: String,
    val minPriceToman: Long,
    val maxPriceToman: Long,
    val baseWageLabel: String = "اجرت پایه شفاف",
    val recommendedScope: String = RepairOrderScope.PRIVATE_UNIT,
    val defaultIntervalDays: Int? = null,
    val warrantyDays: Int = 30,
    val isInsured: Boolean = true,
    val isPopular: Boolean = false,
    val allowInHandymanBundle: Boolean = true,
    val keywords: List<String> = emptyList()
)

data class SuperappCategoryMeta(
    val key: String,
    val title: String,
    val subtitle: String,
    val group: SuperappCategoryGroup,
    val defaultScope: String,
    val warrantyDays: Int,
    val isInsured: Boolean,
    val insuranceSummary: String,
    val subServices: List<SuperappSubService>
)

data class HandymanBundleEstimate(
    val items: List<SuperappSubService>,
    val urgency: String,
    val rawMin: Long,
    val rawMax: Long,
    val discountPercent: Int,
    val discountedMin: Long,
    val discountedMax: Long,
    val suggestedEstimatedCost: Long,
    val warrantyDays: Int,
    val isInsured: Boolean,
    val isHandymanBundle: Boolean
)

data class MatchedTechnicianRecommendation(
    val technician: TechnicianEntity,
    val score: Int,
    val matchReasons: List<String>
)

data class SuperappOrderMetadata(
    val isHandymanBundle: Boolean = false,
    val bundleItemsCount: Int = 0,
    val warrantyDays: Int = 0,
    val isInsured: Boolean = false,
    val estimatedMin: Long = 0L,
    val estimatedMax: Long = 0L
)

/**
 * کاتالوگ جامع سوپراپ خدمات P-Home با الهام از achareh.co/superapp.
 * شامل ۱۴ دسته اصلی، ۵۶ زیرخدمت تخصصی، پکیج آچار فرانسه، موتور برآورد شفاف هزینه،
 * برچسب بیمه و ضمانت کیفیت و موتور تطبیق هوشمند متخصصین تأییدشده.
 */
object ServiceSuperappCatalog {

    private const val META_TAG_HANDYMAN = "آچار فرانسه"
    private const val META_TAG_INSURED = "بیمه و ضمانت"
    private const val META_REGEX_WARRANTY = """ضمانت\s*([۰-۹0-9]+)\s*روزه"""

    val categories: List<SuperappCategoryMeta> = listOf(
        SuperappCategoryMeta(
            key = RepairServiceCategory.ELEVATOR,
            title = "آسانسور",
            subtitle = "سرویس دوره‌ای، برد، درب و امداد",
            group = SuperappCategoryGroup.BUILDING_TECH,
            defaultScope = RepairOrderScope.COMMON_AREA,
            warrantyDays = 90,
            isInsured = true,
            insuranceSummary = "تحت پوشش بیمه مسئولیت و ضمانت ۹۰ روزه قطعات",
            subServices = listOf(
                SuperappSubService("elv_periodic", RepairServiceCategory.ELEVATOR, "سرویس و نگهداری ماهانه آسانسور", "چکاپ ایمنی، روغن‌کاری و تنظیم لول", 850_000, 1_800_000, "قرارداد ماهانه", RepairOrderScope.COMMON_AREA, 30, 90, true, true, false, listOf("سرویس", "ماهانه", "استاندارد")),
                SuperappSubService("elv_door", RepairServiceCategory.ELEVATOR, "تنظیم و تعمیر درب و سنسور کابین", "رفع گیرکردن درب و خطای فتوسل", 600_000, 1_900_000, "اجرت + قطعه", RepairOrderScope.COMMON_AREA, null, 60, true, false, true, listOf("درب", "سنسور", "فتوسل")),
                SuperappSubService("elv_board", RepairServiceCategory.ELEVATOR, "عیب‌یابی تابلو فرمان و برد آسانسور", "رفع ارور توقف و نوسان برق", 1_200_000, 4_500_000, "تخصصی", RepairOrderScope.COMMON_AREA, null, 90, true, false, false, listOf("برد", "تابلو", "ارور")),
                SuperappSubService("elv_ups", RepairServiceCategory.ELEVATOR, "تست و تعویض باتری سیستم نجات اضطراری", "بررسی UPS و بلک‌اوت آسانسور", 700_000, 2_200_000, "اجرت بازدید", RepairOrderScope.COMMON_AREA, 180, 90, true, false, false, listOf("باتری", "ups", "نجات"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.PLUMBING,
            title = "تأسیسات و آب",
            subtitle = "لوله‌کشی، نشت‌یابی، پمپ و شیرآلات",
            group = SuperappCategoryGroup.BUILDING_TECH,
            defaultScope = RepairOrderScope.COMMON_AREA,
            warrantyDays = 45,
            isInsured = true,
            insuranceSummary = "بیمه خسارت نشت آب و ضمانت ۴۵ روزه نصب",
            subServices = listOf(
                SuperappSubService("plb_faucet", RepairServiceCategory.PLUMBING, "نصب و تعمیر شیرآلات و سیفون", "تعویض مغزی، شلنگ و آب‌بندی", 350_000, 900_000, "هر مورد", RepairOrderScope.PRIVATE_UNIT, null, 30, true, true, true, listOf("شیر", "سیفون", "آب‌بندی")),
                SuperappSubService("plb_leak", RepairServiceCategory.PLUMBING, "تشخیص و رفع نشتی لوله آب و فاضلاب", "تست فشار و رفع نم سقف و دیوار", 750_000, 2_400_000, "دستگاهی", RepairOrderScope.PRIVATE_UNIT, null, 60, true, true, true, listOf("نشتی", "نم", "لوله")),
                SuperappSubService("plb_drain", RepairServiceCategory.PLUMBING, "لوله‌بازکنی و رفع گرفتگی فاضلاب", "فنرزنی برقی بهداشتی بدون تخریب", 450_000, 1_100_000, "اجرت فنر", RepairOrderScope.PRIVATE_UNIT, null, 15, true, true, true, listOf("لوله‌بازکنی", "گرفتگی", "فاضلاب")),
                SuperappSubService("plb_pump", RepairServiceCategory.PLUMBING, "سرویس و تعمیر پمپ آب و منبع تحت فشار", "تنظیم ست‌کنترل، دیافراگم و بوستر", 800_000, 2_800_000, "تأسیسات", RepairOrderScope.COMMON_AREA, 90, 60, true, false, false, listOf("پمپ", "ست کنترل", "منبع"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.ELECTRICAL,
            title = "برق و روشنایی",
            subtitle = "سیم‌کشی، کلید و پریز، آیفون و لوستر",
            group = SuperappCategoryGroup.BUILDING_TECH,
            defaultScope = RepairOrderScope.COMMON_AREA,
            warrantyDays = 45,
            isInsured = true,
            insuranceSummary = "تأییدیه ایمنی برق و ضمانت ۴۵ روزه کار",
            subServices = listOf(
                SuperappSubService("elc_socket", RepairServiceCategory.ELECTRICAL, "نصب و تعویض کلید، پریز و محافظ", "ایمن‌سازی اتصالات و تعویض روکار/توکار", 280_000, 750_000, "هر نقطه", RepairOrderScope.PRIVATE_UNIT, null, 30, true, true, true, listOf("کلید", "پریز", "فیوز")),
                SuperappSubService("elc_chandelier", RepairServiceCategory.ELECTRICAL, "نصب لوستر، چراغ سقفی و هالوژن", "نورپردازی واحد و لابی", 450_000, 1_400_000, "هر عدد", RepairOrderScope.PRIVATE_UNIT, null, 30, true, false, true, listOf("لوستر", "چراغ", "روشنایی")),
                SuperappSubService("elc_intercom", RepairServiceCategory.ELECTRICAL, "تعمیر آیفون تصویری و دوربین مداربسته", "رفع قطع صدا/تصویر و کابل‌کشی", 550_000, 1_850_000, "عیب‌یابی", RepairOrderScope.COMMON_AREA, null, 60, true, true, true, listOf("آیفون", "دوربین", "مداربسته")),
                SuperappSubService("elc_panel", RepairServiceCategory.ELECTRICAL, "رفع اتصالی و بازبینی تابلو برق ساختمان", "تست فیوز مینیاتوری و کنتاکتور", 700_000, 2_500_000, "ایمنی", RepairOrderScope.COMMON_AREA, 180, 60, true, false, false, listOf("تابلو", "اتصالی", "برق"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.HVAC,
            title = "موتورخانه و تهویه",
            subtitle = "پکیج، کولر گازی/آبی، چیلر و رادیاتور",
            group = SuperappCategoryGroup.BUILDING_TECH,
            defaultScope = RepairOrderScope.COMMON_AREA,
            warrantyDays = 60,
            isInsured = true,
            insuranceSummary = "ضمانت ۶۰ روزه سرویس و تست نشتی گاز",
            subServices = listOf(
                SuperappSubService("hvac_package", RepairServiceCategory.HVAC, "سرویس و رسوب‌زدایی پکیج و آبگرمکن", "هواگیری، شستشوی مبدل و تست فشار", 750_000, 1_900_000, "سرویس کامل", RepairOrderScope.PRIVATE_UNIT, 180, 60, true, true, true, listOf("پکیج", "آبگرمکن", "شوفاژ")),
                SuperappSubService("hvac_split", RepairServiceCategory.HVAC, "سرویس و شارژ گاز کولر گازی (اسپلیت)", "شستشو، تست آمپر و وکیوم", 850_000, 2_600_000, "به‌ازای واحد", RepairOrderScope.PRIVATE_UNIT, 180, 60, true, true, true, listOf("کولر گازی", "اسپلیت", "شارژ گاز")),
                SuperappSubService("hvac_water", RepairServiceCategory.HVAC, "سرویس دوره‌ای کولر آبی", "تعویض پوشال، تسمه و روغن‌کاری", 450_000, 1_100_000, "فصلی", RepairOrderScope.PRIVATE_UNIT, 180, 30, true, false, true, listOf("کولر آبی", "پوشال", "تسمه")),
                SuperappSubService("hvac_boiler", RepairServiceCategory.HVAC, "تنظیم و تعمیر بویلر و موتورخانه مرکزی", "سرویس مشعل، پمپ سیرکولاتور و شیرآلات", 1_500_000, 4_200_000, "مشاعات", RepairOrderScope.COMMON_AREA, 90, 60, true, false, false, listOf("موتورخانه", "بویلر", "مشعل", "چیلر"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.PARKING_GATE,
            title = "پارکینگ و جک",
            subtitle = "درب ریموتی، کرکره برقی و ریموت",
            group = SuperappCategoryGroup.BUILDING_TECH,
            defaultScope = RepairOrderScope.COMMON_AREA,
            warrantyDays = 60,
            isInsured = true,
            insuranceSummary = "ضمانت ۶۰ روزه برد و کورس حرکتی درب",
            subServices = listOf(
                SuperappSubService("pkg_jack", RepairServiceCategory.PARKING_GATE, "تعمیر جک بازویی و رگلاژ درب پارکینگ", "تنظیم تایم، روغن هیدرولیک و چشمی", 650_000, 2_100_000, "بازدید و تنظیم", RepairOrderScope.COMMON_AREA, 90, 60, true, true, true, listOf("جک", "پارکینگ", "درب")),
                SuperappSubService("pkg_shutter", RepairServiceCategory.PARKING_GATE, "تعمیر کرکره برقی و موتور توبلار", "رفع گیر تیغه و سرویس خلاص‌کن", 800_000, 2_800_000, "تخصصی", RepairOrderScope.COMMON_AREA, null, 60, true, false, false, listOf("کرکره", "موتور", "تیغه")),
                SuperappSubService("pkg_remote", RepairServiceCategory.PARKING_GATE, "کپی و کددهی ریموت و تنظیم چشمی", "پاک‌کردن حافظه و تعریف ریموت جدید", 250_000, 650_000, "هر ریموت", RepairOrderScope.COMMON_AREA, null, 30, true, false, true, listOf("ریموت", "چشمی", "کددهی"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.GENERAL,
            title = "تعمیرات عمومی و آچار فرانسه",
            subtitle = "خرده‌کاری منزل، قفل، پرده و نصب",
            group = SuperappCategoryGroup.BUILDING_TECH,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 30,
            isInsured = true,
            insuranceSummary = "بیمه حوادث حین کار و ضمانت ۳۰ روزه خرده‌کاری",
            subServices = listOf(
                SuperappSubService("gen_lock", RepairServiceCategory.GENERAL, "تعمیر و تعویض قفل و دستگیره درب", "قفل ضدسرقت، لولا و آرام‌بند", 350_000, 950_000, "هر درب", RepairOrderScope.PRIVATE_UNIT, null, 30, true, true, true, listOf("قفل", "دستگیره", "لولا")),
                SuperappSubService("gen_mount", RepairServiceCategory.GENERAL, "نصب شلف، آینه، تلویزیون و پرده", "دریل‌کاری تمیز و ترازبندی", 300_000, 850_000, "هر نصب", RepairOrderScope.PRIVATE_UNIT, null, 30, true, true, true, listOf("نصب", "شلف", "تلویزیون", "پرده")),
                SuperappSubService("gen_door_closer", RepairServiceCategory.GENERAL, "نصب و تنظیم آرام‌بند درب لابی", "تنظیم سرعت بسته شدن و ضربه‌گیر", 400_000, 1_100_000, "مشاعات", RepairOrderScope.COMMON_AREA, null, 45, true, false, true, listOf("آرام‌بند", "لابی", "درب"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.CLEANING,
            title = "نظافت و شستشو",
            subtitle = "نظافت منزل، راه‌پله، مبل‌شویی و سمپاشی",
            group = SuperappCategoryGroup.CLEANING_HOME,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 14,
            isInsured = true,
            insuranceSummary = "نیروی احرازهویت‌شده با بیمه و ضمانت کیفیت نظافت",
            subServices = listOf(
                SuperappSubService("cln_home", RepairServiceCategory.CLEANING, "نظافت منزل و داخل واحد (عادی / ویژه)", "نیروی خانم یا آقا، سرویس ۴ تا ۸ ساعته", 650_000, 1_600_000, "به‌ازای شیفت", RepairOrderScope.PRIVATE_UNIT, 14, 7, true, true, false, listOf("نظافت", "منزل", "نظافتچی")),
                SuperappSubService("cln_stairs", RepairServiceCategory.CLEANING, "نظافت راه‌پله، پارکینگ و مشاعات", "تی‌کشی، گردگیری نرده و شستشوی حیاط", 700_000, 1_900_000, "بر اساس طبقات", RepairOrderScope.COMMON_AREA, 7, 7, true, true, false, listOf("راه‌پله", "مشاعات", "پارکینگ")),
                SuperappSubService("cln_sofa", RepairServiceCategory.CLEANING, "مبل‌شویی، موکت‌شویی و فرش‌شویی در محل", "دستگاه اکسترکتور و مواد نانو", 850_000, 2_400_000, "دست مبل/متر", RepairOrderScope.PRIVATE_UNIT, 180, 14, true, true, false, listOf("مبل", "فرش", "موکت", "شستشو")),
                SuperappSubService("cln_pest", RepairServiceCategory.CLEANING, "سمپاشی تخصصی واحد و مشاعات", "ضد سوسک، موریانه و حشرات موذی", 900_000, 2_600_000, "با ضمانت", RepairOrderScope.COMMON_AREA, 180, 90, true, false, false, listOf("سمپاشی", "حشرات", "سوسک")),
                SuperappSubService("cln_catering", RepairServiceCategory.CLEANING, "پذیرایی مراسم و نیروی خدماتی مجتمع", "چیدمان و پذیرایی جلسات و مهمانی", 750_000, 1_800_000, "به‌ازای شیفت", RepairOrderScope.PRIVATE_UNIT, null, 7, true, false, false, listOf("پذیرایی", "مراسم", "مهمانی"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.APPLIANCES,
            title = "لوازم خانگی",
            subtitle = "یخچال، لباسشویی، ظرفشویی و جاروبرقی",
            group = SuperappCategoryGroup.CLEANING_HOME,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 90,
            isInsured = true,
            insuranceSummary = "قطعات اصلی با ضمانت ۹۰ روزه تعمیرگاه مجاز",
            subServices = listOf(
                SuperappSubService("app_fridge", RepairServiceCategory.APPLIANCES, "تعمیر یخچال و فریزر (ساید / معمولی)", "رفع برفک، شارژ گاز و تعمیر برد", 900_000, 3_200_000, "در محل", RepairOrderScope.PRIVATE_UNIT, null, 90, true, true, false, listOf("یخچال", "فریزر", "ساید")),
                SuperappSubService("app_washer", RepairServiceCategory.APPLIANCES, "تعمیر ماشین لباسشویی", "تعویض بلبرینگ، پمپ تخلیه و لاستیک دور", 750_000, 2_700_000, "در محل", RepairOrderScope.PRIVATE_UNIT, null, 90, true, true, false, listOf("لباسشویی", "تخلیه", "برد")),
                SuperappSubService("app_dish", RepairServiceCategory.APPLIANCES, "تعمیر ماشین ظرفشویی", "رفع خطای نشت، المنت و جرم‌گیری", 800_000, 2_800_000, "در محل", RepairOrderScope.PRIVATE_UNIT, null, 90, true, false, false, listOf("ظرفشویی", "جرم‌گیری", "المنت")),
                SuperappSubService("app_vac_micro", RepairServiceCategory.APPLIANCES, "تعمیر جاروبرقی، مایکروویو و تلویزیون", "عیب‌یابی موتور، مگنترون و بک‌لایت", 550_000, 2_100_000, "اجرت پایه", RepairOrderScope.PRIVATE_UNIT, null, 60, true, false, true, listOf("جاروبرقی", "مایکروویو", "تلویزیون"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.RENOVATION,
            title = "بازسازی و دکوراسیون",
            subtitle = "نقاشی، کاغذ دیواری، کابینت و نجاری",
            group = SuperappCategoryGroup.RENOVATION_MOVING,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 90,
            isInsured = true,
            insuranceSummary = "قرارداد شفاف اجرا و ضمانت ۹۰ روزه کیفیت",
            subServices = listOf(
                SuperappSubService("ren_paint", RepairServiceCategory.RENOVATION, "نقاشی ساختمان و رنگ‌آمیزی واحد/راه‌پله", "اکریلیک، پلاستیک، روغنی و بتونه‌کاری", 2_500_000, 12_000_000, "برآورد متری", RepairOrderScope.PRIVATE_UNIT, null, 90, true, true, false, listOf("نقاشی", "رنگ", "بتونه")),
                SuperappSubService("ren_wallpaper", RepairServiceCategory.RENOVATION, "نصب کاغذ دیواری، پوستر و دیوارپوش", "زیرسازی و اجرای بدون درز", 1_400_000, 4_800_000, "هر رول", RepairOrderScope.PRIVATE_UNIT, null, 60, true, false, false, listOf("کاغذ دیواری", "پوستر", "دیوارپوش")),
                SuperappSubService("ren_cabinet", RepairServiceCategory.RENOVATION, "کابینت‌سازی، کمد دیواری و نجاری سیار", "رگلاژ درب، تعویض لولا، ریل و ساخت", 600_000, 3_500_000, "خرده‌کاری/متر", RepairOrderScope.PRIVATE_UNIT, null, 90, true, true, true, listOf("کابینت", "نجاری", "کمد", "چوب")),
                SuperappSubService("ren_tile", RepairServiceCategory.RENOVATION, "کاشی‌کاری، سرامیک، گچ‌کاری و بنایی جزئی", "ترمیم کف، سقف و ایزوگام", 1_200_000, 6_500_000, "بازدید حضوری", RepairOrderScope.COMMON_AREA, null, 90, true, false, false, listOf("کاشی", "سرامیک", "گچ", "بنایی", "کناف"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.MOVING,
            title = "اسباب‌کشی و حمل‌بار",
            subtitle = "باربری، خاور/وانت، بسته‌بندی و کارگر",
            group = SuperappCategoryGroup.RENOVATION_MOVING,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 7,
            isInsured = true,
            insuranceSummary = "بیمه‌نامه کامل بار و اثاثیه در حین جابه‌جایی",
            subServices = listOf(
                SuperappSubService("mov_truck", RepairServiceCategory.MOVING, "باربری درون‌شهری با خاور، کامیونت و وانت", "خودرو مسقف و پتوپیچ ایمن", 1_400_000, 4_500_000, "به‌ازای سرویس", RepairOrderScope.PRIVATE_UNIT, null, 7, true, true, false, listOf("اسباب‌کشی", "باربری", "خاور", "وانت")),
                SuperappSubService("mov_pack", RepairServiceCategory.MOVING, "بسته‌بندی تخصصی اثاثیه منزل", "کارتن پنج‌لایه، بابل‌رپ و استرچ", 1_200_000, 3_800_000, "پکیج", RepairOrderScope.PRIVATE_UNIT, null, 7, true, false, false, listOf("بسته‌بندی", "کارتن", "اثاثیه")),
                SuperappSubService("mov_labor", RepairServiceCategory.MOVING, "کارگر جابه‌جایی و حمل بار سنگین", "جابه‌جایی یخچال ساید، گاوصندوق و پیانو", 550_000, 1_500_000, "به‌ازای نفر", RepairOrderScope.PRIVATE_UNIT, null, 7, true, false, true, listOf("کارگر", "حمل", "گاوصندوق", "پیانو"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.AUTO_CARE,
            title = "خودرو و کارواش سیار",
            subtitle = "کارواش نانو، صفرشویی، روغن و باتری",
            group = SuperappCategoryGroup.AUTO_LIFESTYLE,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 30,
            isInsured = true,
            insuranceSummary = "مواد نانو استاندارد بدون آسیب به رنگ و بیمه کار",
            subServices = listOf(
                SuperappSubService("aut_wash", RepairServiceCategory.AUTO_CARE, "کارواش سیار نانو / با آب در پارکینگ", "شستشوی بدنه، داخل و رینگ بدون ریزش آب", 320_000, 750_000, "بر اساس خودرو", RepairOrderScope.PRIVATE_UNIT, 14, 7, true, true, false, listOf("کارواش", "نانو", "خودرو", "پارکینگ")),
                SuperappSubService("aut_detail", RepairServiceCategory.AUTO_CARE, "صفرشویی، واکس، پولیش و سرامیک بدنه", "دیتیلینگ کامل داخل کابین و چراغ‌ها", 1_500_000, 6_500_000, "پکیج", RepairOrderScope.PRIVATE_UNIT, null, 30, true, false, false, listOf("صفرشویی", "پولیش", "سرامیک", "موتورشویی")),
                SuperappSubService("aut_oil", RepairServiceCategory.AUTO_CARE, "تعویض روغن، فیلتر، باتری و لنت در محل", "چکاپ سریع فنی و امداد باتری", 650_000, 2_800_000, "اجرت + مصرفی", RepairOrderScope.PRIVATE_UNIT, 180, 30, true, false, false, listOf("روغن", "باتری", "لنت", "مکانیکی"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.HEALTH_BEAUTY,
            title = "سلامت و زیبایی",
            subtitle = "پرستاری، تزریقات، زیبایی بانوان و پیرایش",
            group = SuperappCategoryGroup.AUTO_LIFESTYLE,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 7,
            isInsured = true,
            insuranceSummary = "متخصصان دارای مجوز و احرازهویت‌شده",
            subServices = listOf(
                SuperappSubService("hlb_nurse", RepairServiceCategory.HEALTH_BEAUTY, "تزریقات، سرم‌تراپی و تست فشار/قند در منزل", "اعزام پرستار مجاز و رعایت استریلیزاسیون", 350_000, 950_000, "هر ویزیت", RepairOrderScope.PRIVATE_UNIT, null, 7, true, true, false, listOf("تزریقات", "سرم", "پرستار", "پزشکی")),
                SuperappSubService("hlb_elderly", RepairServiceCategory.HEALTH_BEAUTY, "مراقبت از سالمند، بیمار و کودک", "اعزام نیروی مطمئن ساعتی یا شبانه‌روزی", 900_000, 2_400_000, "شیفتی", RepairOrderScope.PRIVATE_UNIT, null, 7, true, false, false, listOf("سالمند", "کودک", "مراقبت", "پرستاری")),
                SuperappSubService("hlb_women", RepairServiceCategory.HEALTH_BEAUTY, "خدمات زیبایی بانوان در منزل", "ناخن، اصلاح، کوتاهی، پوست و کراتینه", 450_000, 2_600_000, "به‌ازای خدمت", RepairOrderScope.PRIVATE_UNIT, 30, 7, true, true, false, listOf("زیبایی", "ناخن", "مو", "بانوان")),
                SuperappSubService("hlb_men", RepairServiceCategory.HEALTH_BEAUTY, "پیرایش آقایان و خدمات ماساژ/تندرستی", "اصلاح حرفه‌ای و مربی خصوصی در منزل", 350_000, 1_500_000, "هر جلسه", RepairOrderScope.PRIVATE_UNIT, 30, 7, true, false, false, listOf("پیرایش", "آقایان", "ماساژ", "ورزش"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.PET_CARE,
            title = "حیوانات خانگی",
            subtitle = "دامپزشکی در محل، گرومینگ و آموزش",
            group = SuperappCategoryGroup.AUTO_LIFESTYLE,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 7,
            isInsured = true,
            insuranceSummary = "پشتیبانی و حضور دامپزشکان و مربیان مجرب",
            subServices = listOf(
                SuperappSubService("pet_vet", RepairServiceCategory.PET_CARE, "چکاپ و واکسیناسیون دامپزشکی در محل", "معاینه، انگل‌زدایی و صدور شناسنامه", 650_000, 1_800_000, "ویزیت", RepairOrderScope.PRIVATE_UNIT, 180, 7, true, false, false, listOf("دامپزشکی", "واکسن", "چکاپ", "حیوانات")),
                SuperappSubService("pet_groom", RepairServiceCategory.PET_CARE, "شستشو، اصلاح مو و ناخن (گرومینگ)", "حمام آرام بدون استرس در خانه", 550_000, 1_400_000, "به‌ازای نژاد", RepairOrderScope.PRIVATE_UNIT, 30, 7, true, false, false, listOf("گرومینگ", "شستشو", "اصلاح")),
                SuperappSubService("pet_train", RepairServiceCategory.PET_CARE, "آموزش، پیاده‌روی و نگهداری حیوانات", "پانسیون مطمئن و اصلاح رفتار", 450_000, 1_300_000, "هر جلسه", RepairOrderScope.PRIVATE_UNIT, null, 7, true, false, false, listOf("پانسیون", "آموزش", "پیاده‌روی"))
            )
        ),
        SuperappCategoryMeta(
            key = RepairServiceCategory.TAILORING_EDU,
            title = "خیاطی و آموزش",
            subtitle = "تعمیرات لباس، کیف و کفش و تدریس",
            group = SuperappCategoryGroup.AUTO_LIFESTYLE,
            defaultScope = RepairOrderScope.PRIVATE_UNIT,
            warrantyDays = 14,
            isInsured = true,
            insuranceSummary = "ضمانت کیفیت دوخت و رضایت از جلسه آموزشی",
            subServices = listOf(
                SuperappSubService("tle_alter", RepairServiceCategory.TAILORING_EDU, "تعمیرات لباس و دوخت سفارشی", "کوتاه‌کردن، زیپ، تغییر سایز و رفوکاری", 250_000, 1_200_000, "تحویل درب واحد", RepairOrderScope.PRIVATE_UNIT, null, 14, true, false, true, listOf("خیاطی", "لباس", "زیپ", "دوخت")),
                SuperappSubService("tle_shoe", RepairServiceCategory.TAILORING_EDU, "تعمیر کیف، کفش و چمدان", "دوخت، رنگ‌کاری و تعویض زیپ و چرخ", 300_000, 1_100_000, "تحویل درب واحد", RepairOrderScope.PRIVATE_UNIT, null, 14, true, false, true, listOf("کیف", "کفش", "چمدان")),
                SuperappSubService("tle_tutor", RepairServiceCategory.TAILORING_EDU, "آموزش خصوصی و خدمات کامپیوتر/موبایل", "تدریس درسی، زبان و رفع مشکلات نرم‌افزار", 400_000, 1_400_000, "هر جلسه", RepairOrderScope.PRIVATE_UNIT, 7, 7, true, false, false, listOf("آموزش", "تدریس", "موبایل", "کامپیوتر"))
            )
        )
    )

    val allSubServices: List<SuperappSubService> = categories.flatMap { it.subServices }

    fun categoryMeta(categoryKey: String): SuperappCategoryMeta =
        categories.firstOrNull { it.key.equals(categoryKey, ignoreCase = true) }
            ?: categories.first { it.key == RepairServiceCategory.GENERAL }

    fun subServiceById(id: String): SuperappSubService? =
        allSubServices.firstOrNull { it.id == id }

    fun searchCatalog(
        query: String,
        group: SuperappCategoryGroup = SuperappCategoryGroup.ALL,
        popularOnly: Boolean = false,
        scopeFilter: String = "ALL"
    ): List<SuperappCategoryMeta> {
        val q = query.trim().lowercase()
        return categories.mapNotNull { cat ->
            if (group != SuperappCategoryGroup.ALL && cat.group != group) return@mapNotNull null
            val matchingSubs = cat.subServices.filter { sub ->
                val matchesPopular = !popularOnly || sub.isPopular
                val matchesScope = scopeFilter == "ALL" || sub.recommendedScope == scopeFilter
                val matchesQuery = q.isBlank() ||
                    cat.title.lowercase().contains(q) ||
                    cat.subtitle.lowercase().contains(q) ||
                    sub.title.lowercase().contains(q) ||
                    sub.shortHint.lowercase().contains(q) ||
                    sub.keywords.any { it.lowercase().contains(q) }
                matchesPopular && matchesScope && matchesQuery
            }
            if (matchingSubs.isEmpty()) null else cat.copy(subServices = matchingSubs)
        }
    }

    fun urgencyMultiplier(urgency: String): Double = when (urgency.uppercase()) {
        RepairUrgency.EMERGENCY -> 1.5
        RepairUrgency.HIGH -> 1.25
        else -> 1.0
    }

    fun estimateBundle(
        selectedItems: List<SuperappSubService>,
        fallbackCategoryKey: String,
        urgency: String
    ): HandymanBundleEstimate {
        val mult = urgencyMultiplier(urgency)
        if (selectedItems.isEmpty()) {
            val meta = categoryMeta(fallbackCategoryKey)
            val baseMin = meta.subServices.minOfOrNull { it.minPriceToman } ?: 350_000L
            val baseMax = meta.subServices.maxOfOrNull { it.maxPriceToman } ?: 1_200_000L
            val adjMin = ((baseMin * mult) / 10_000.0).roundToLong() * 10_000L
            val adjMax = ((baseMax * mult) / 10_000.0).roundToLong() * 10_000L
            return HandymanBundleEstimate(
                items = emptyList(),
                urgency = urgency,
                rawMin = adjMin,
                rawMax = adjMax,
                discountPercent = 0,
                discountedMin = adjMin,
                discountedMax = adjMax,
                suggestedEstimatedCost = (adjMin + adjMax) / 2L,
                warrantyDays = meta.warrantyDays,
                isInsured = meta.isInsured,
                isHandymanBundle = false
            )
        }

        val rawMin = (selectedItems.sumOf { it.minPriceToman } * mult).roundToLong()
        val rawMax = (selectedItems.sumOf { it.maxPriceToman } * mult).roundToLong()
        val discountPercent = when {
            selectedItems.size >= 3 -> 15
            selectedItems.size == 2 -> 10
            else -> 0
        }
        val factor = (100 - discountPercent) / 100.0
        val discMin = (((rawMin * factor) / 10_000.0).roundToLong() * 10_000L).coerceAtLeast(100_000L)
        val discMax = (((rawMax * factor) / 10_000.0).roundToLong() * 10_000L).coerceAtLeast(discMin)
        val warranty = selectedItems.maxOfOrNull { it.warrantyDays } ?: 30
        val insured = selectedItems.all { it.isInsured } || selectedItems.any { it.isInsured }
        return HandymanBundleEstimate(
            items = selectedItems,
            urgency = urgency,
            rawMin = rawMin,
            rawMax = rawMax,
            discountPercent = discountPercent,
            discountedMin = discMin,
            discountedMax = discMax,
            suggestedEstimatedCost = (discMin + discMax) / 2L,
            warrantyDays = warranty,
            isInsured = insured,
            isHandymanBundle = selectedItems.size >= 2
        )
    }

    /**
     * موتور تطبیق هوشمند: بر اساس تخصص دقیق، تأیید هویت، وضعیت آنلاین، امتیاز و سابقه کار
     * تا سقف maxResults متخصص برتر را همراه با دلیل پیشنهاد برمی‌گرداند.
     */
    fun matchTopTechnicians(
        technicians: List<TechnicianEntity>,
        categoryKeys: Set<String>,
        maxResults: Int = 3
    ): List<MatchedTechnicianRecommendation> {
        if (technicians.isEmpty()) return emptyList()
        val normalizedTargets = categoryKeys.map { it.trim().uppercase() }.filter { it.isNotBlank() }.toSet()
        return technicians.mapNotNull { tech ->
            val techSpecs = tech.specialtiesList().toSet()
            val exactMatches = normalizedTargets.count { it in techSpecs }
            val hasGeneralFallback = RepairServiceCategory.GENERAL in techSpecs && normalizedTargets.isNotEmpty()
            if (normalizedTargets.isNotEmpty() && exactMatches == 0 && !hasGeneralFallback) {
                return@mapNotNull null
            }

            var score = 0
            val reasons = mutableListOf<String>()
            if (exactMatches > 0) {
                score += 30 + ((exactMatches - 1) * 10).coerceAtMost(20)
                reasons += if (exactMatches >= 2) {
                    "تخصص چندگانه (${PersianDateUtil.formatInt(exactMatches)} مورد)"
                } else {
                    "تخصص دقیق"
                }
            } else if (hasGeneralFallback) {
                score += 12
                reasons += "آچار فرانسه / عمومی"
            }
            if (tech.isVerified) {
                score += 35
                reasons += "تأیید هویت شده"
            }
            if (tech.isOnline) {
                score += 25
                reasons += "آنلاین و آماده اعزام"
            }
            val ratingPts = (tech.ratingAverage.coerceIn(0.0, 5.0) * 4.0).toInt()
            score += ratingPts
            if (tech.ratingAverage >= 4.5) {
                reasons += "امتیاز عالی"
            }
            val expPts = (ln((tech.completedJobsCount.coerceAtLeast(0) + 1).toDouble()) * 4.0).toInt().coerceAtMost(15)
            score += expPts
            if (tech.completedJobsCount >= 5) {
                reasons += "تجربه ${PersianDateUtil.formatInt(tech.completedJobsCount)} کار"
            }
            MatchedTechnicianRecommendation(
                technician = tech,
                score = score,
                matchReasons = reasons.take(3)
            )
        }
            .sortedWith(
                compareByDescending<MatchedTechnicianRecommendation> { it.score }
                    .thenByDescending { it.technician.isVerified }
                    .thenByDescending { it.technician.isOnline }
                    .thenByDescending { it.technician.ratingAverage }
            )
            .take(maxResults)
    }

    /**
     * رمزگذاری فراداده سوپراپ (آچار فرانسه، بیمه، ضمانت و بازه هزینه) در شرح سفارش
     * تا بدون هیچ مهاجرت دیتابیس و با سازگاری کامل با Room و Firestore نمایش داده شود.
     */
    fun composeOrderDescription(
        userDescription: String,
        estimate: HandymanBundleEstimate,
        formatCurrency: (Long) -> String
    ): String = buildString {
        val cleanUser = userDescription.trim()
        if (cleanUser.isNotEmpty()) {
            append(cleanUser)
            append("\n\n")
        }
        if (estimate.isHandymanBundle) {
            append("• بسته $META_TAG_HANDYMAN (${PersianDateUtil.formatInt(estimate.items.size)} خدمت با ${PersianDateUtil.formatInt(estimate.discountPercent)}٪ تخفیف بسته‌ای):\n")
            estimate.items.forEachIndexed { idx, item ->
                append("  ${PersianDateUtil.formatInt(idx + 1)}. ${item.title}\n")
            }
        }
        append("• برآورد شفاف: ${formatCurrency(estimate.discountedMin)} تا ${formatCurrency(estimate.discountedMax)}\n")
        if (estimate.isInsured || estimate.warrantyDays > 0) {
            append("• پوشش: $META_TAG_INSURED کیفیت (ضمانت ${PersianDateUtil.formatInt(estimate.warrantyDays)} روزه P-Home)")
        }
    }.trim()

    fun parseOrderMetadata(order: RepairOrderEntity): SuperappOrderMetadata {
        val text = order.description
        val catMeta = categoryMeta(order.serviceCategory)
        val isBundle = text.contains(META_TAG_HANDYMAN)
        val bundleCountMatch = Regex("""$META_TAG_HANDYMAN\s*\(([۰-۹0-9]+)""").find(text)
        val bundleCount = bundleCountMatch?.groupValues?.getOrNull(1)
            ?.let { PersianDateUtil.toLatinDigits(it).toIntOrNull() } ?: if (isBundle) 2 else 0
        val warrantyMatch = Regex(META_REGEX_WARRANTY).find(text)
        val warrantyDays = warrantyMatch?.groupValues?.getOrNull(1)
            ?.let { PersianDateUtil.toLatinDigits(it).toIntOrNull() } ?: catMeta.warrantyDays
        val isInsured = text.contains(META_TAG_INSURED) || catMeta.isInsured
        return SuperappOrderMetadata(
            isHandymanBundle = isBundle,
            bundleItemsCount = bundleCount,
            warrantyDays = warrantyDays,
            isInsured = isInsured
        )
    }

    fun buildDefaultTitleForSelection(
        selectedItems: List<SuperappSubService>,
        categoryKey: String
    ): String = when {
        selectedItems.size >= 2 -> "پکیج آچار فرانسه (${PersianDateUtil.formatInt(selectedItems.size)} خدمت)"
        selectedItems.size == 1 -> selectedItems.first().title
        else -> categoryMeta(categoryKey).title
    }
}
