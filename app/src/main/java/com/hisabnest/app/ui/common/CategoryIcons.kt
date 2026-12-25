package com.hisabnest.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PedalBike
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SmokingRooms
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared icon system (redesign area 2).
 *
 * One place decides which Material icon + soft tint shade a category,
 * wallet or record gets, from its name (English, Bangla or common
 * Banglish) and type. Name matching runs specific-first, so
 * "Tea & Snacks" gets a coffee cup instead of the generic food icon
 * and "Rickshaw/CNG" gets a pedal bike instead of a car. When no
 * keyword matches, the stored icon key / colour the user picked is
 * honoured, so custom categories and wallets keep their own look.
 *
 * All icons are from material-icons-extended (already a dependency).
 * Tints are muted mid-tones: readable on the light chip background in
 * both light and dark themes, never harsh/neon.
 */
data class IconStyle(val icon: ImageVector, val tint: Color)

/** Soft tint shades, one per family. */
object IconTints {
    val Food = Color(0xFFC46A3B)
    val Tea = Color(0xFF8D6E63)
    val Grocery = Color(0xFF4E9276)
    val Tobacco = Color(0xFF757575)
    val Transport = Color(0xFF4A6FA5)
    val Bus = Color(0xFF3E7CB1)
    val Rickshaw = Color(0xFF2E8B72)
    val Fuel = Color(0xFFC05621)
    val Shopping = Color(0xFFA34A5E)
    val Health = Color(0xFFB85450)
    val Education = Color(0xFF7A6BB5)
    val Home = Color(0xFF0B6B5B)
    val Utilities = Color(0xFFB54708)
    val Salary = Color(0xFF067647)
    val Bank = Color(0xFF2F5D8A)
    val Card = Color(0xFF4F5FB8)
    val Cash = Color(0xFF1E7A55)
    val Savings = Color(0xFF0B7A70)
    val Loan = Color(0xFFB85450)
    val Emi = Color(0xFF8A6BB5)
    val Goal = Color(0xFFC77414)
    val Bills = Color(0xFFB54708)
    val Entertainment = Color(0xFF8A6BB5)
    val Travel = Color(0xFF3E7CB1)
    val Family = Color(0xFFB85C83)
    val Personal = Color(0xFF4A8A9B)
    val Gift = Color(0xFF4E9276)
    val Business = Color(0xFF0B4D55)
    val Investment = Color(0xFF7A4A8C)
    val Bkash = Color(0xFFB03060)
    val Nagad = Color(0xFFC85A17)
    val Rocket = Color(0xFF65459B)
    val MobileBanking = Color(0xFF2E6B7E)
    val Generic = Color(0xFF667085)
    val Transfer = Color(0xFF4A6FA5)
}

/** Lower-cased, punctuation flattened, space-padded for word checks.
 * Single pass, no Regex compile / intermediate lists: this runs for
 * every record row while scrolling. Output matches the previous
 * implementation for all inputs that contain a letter or digit. */
private fun norm(vararg parts: String?): String {
    val joined = parts.filterNotNull().joinToString(" ").lowercase()
    val out = StringBuilder(joined.length + 2)
    out.append(' ')
    var lastWasSpace = true
    for (ch in joined) {
        if (ch.isLetterOrDigit()) {
            out.append(ch)
            lastWasSpace = false
        } else if (!lastWasSpace) {
            out.append(' ')
            lastWasSpace = true
        }
    }
    if (!lastWasSpace) out.append(' ')
    return out.toString()
}

// Bounded result cache: the keyword scan below is dozens of
// substring checks, and the same category/note pairs recur for
// every row on every scroll pass. Keyed by the exact inputs, so
// results are identical to computing them fresh.
private val iconStyleCache = object : LinkedHashMap<String, IconStyle>(
    256, 0.75f, true
) {
    override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, IconStyle>
    ): Boolean = size > 256
}

private fun cachedIconStyle(key: String, compute: () -> IconStyle): IconStyle {
    synchronized(iconStyleCache) { iconStyleCache[key]?.let { return it } }
    val style = compute()
    synchronized(iconStyleCache) { iconStyleCache[key] = style }
    return style
}

/** True if any keyword appears (whole-word for short Latin words). */
private fun String.has(vararg keywords: String): Boolean = keywords.any { kw ->
    if (kw.length <= 3 && kw.all { it.code < 128 }) contains(" $kw ") else contains(kw)
}

/**
 * Keyword rules, most specific first. Returns null when nothing
 * matches so callers can fall back to the stored icon/colour.
 */
private fun styleForName(text: String): IconStyle? = when {
    // Tobacco / consumables first: a cigarette note must not become food.
    text.has(
        "cigarette", "sigaret", "tobacco", "smoking", "bidi", "সিগারেট", "তামাক"
    ) -> IconStyle(Icons.Filled.SmokingRooms, IconTints.Tobacco)

    // Tea & snacks before generic food.
    text.has(
        "tea", "cha", "coffee", "snack", "nasta", "biscuit", "চা", "নাস্তা", "কফি"
    ) -> IconStyle(Icons.Filled.Coffee, IconTints.Tea)

    // Groceries / bazaar before shopping and food.
    text.has(
        "grocer", "bazar", "bazaar", "mudi", "মুদি", "বাজার", "সবজি", "vegetable",
        "fish market", "meat", "মাংস", "মাছ"
    ) -> IconStyle(Icons.Filled.LocalGroceryStore, IconTints.Grocery)

    text.has(
        "delivery", "foodpanda", "pathao food", "ডেলিভারি"
    ) -> IconStyle(Icons.Filled.TwoWheeler, IconTints.Food)

    text.has(
        "restaurant", "food", "dining", "biryani", "burger", "pizza", "lunch",
        "dinner", "breakfast", "khabar", "hotel khabar", "খাবার", "রেস্তোরাঁ",
        "ডাইনিং"
    ) -> IconStyle(Icons.Filled.Restaurant, IconTints.Food)

    text.has("fastfood", "fast food") ->
        IconStyle(Icons.Filled.Fastfood, IconTints.Food)

    // Transport, specific vehicle first.
    text.has(
        "rickshaw", "riksha", "রিকশা", "van gari", "pedal"
    ) -> IconStyle(Icons.Filled.PedalBike, IconTints.Rickshaw)

    text.has("cng", "auto rickshaw", "সিএনজি", "অটো") ->
        IconStyle(Icons.Filled.TwoWheeler, IconTints.Rickshaw)

    text.has(
        "bus", "বাস", "public transport", "গণপরিবহন", "metro", "মেট্রো"
    ) -> IconStyle(Icons.Filled.DirectionsBus, IconTints.Bus)

    text.has(
        "ride share", "rideshare", "uber", "pathao", "taxi", "রাইড", "ট্যাক্সি"
    ) -> IconStyle(Icons.Filled.LocalTaxi, IconTints.Transport)

    text.has("train", "rail", "ট্রেন") ->
        IconStyle(Icons.Filled.Train, IconTints.Transport)

    text.has("launch", "boat", "ferry", "নৌকা", "লঞ্চ") ->
        IconStyle(Icons.Filled.DirectionsBoat, IconTints.Transport)

    text.has(
        "fuel", "gas station", "petrol", "diesel", "octane", "জ্বালানি", "পেট্রোল", "ডিজেল"
    ) -> IconStyle(Icons.Filled.LocalGasStation, IconTints.Fuel)

    text.has("parking", "পার্কিং") ->
        IconStyle(Icons.Filled.LocalParking, IconTints.Transport)

    text.has(
        "transport", "পরিবহন", "car", "gari", "গাড়ি", "bike", "motorcycle"
    ) -> IconStyle(Icons.Filled.DirectionsCar, IconTints.Transport)

    // Utilities, specific first (mobile recharge before generic bills).
    text.has(
        "mobile recharge", "recharge", "flexiload", "মোবাইল রিচার্জ", "রিচার্জ"
    ) -> IconStyle(Icons.Filled.Smartphone, IconTints.Utilities)

    text.has("internet", "wifi", "broadband", "ইন্টারনেট") ->
        IconStyle(Icons.Filled.Wifi, IconTints.Utilities)

    text.has("electric", "বিদ্যুৎ", "current bill", "desco", "dpdc", "nesco") ->
        IconStyle(Icons.Filled.Bolt, IconTints.Utilities)

    text.has("water", "wasa", "পানি") ->
        IconStyle(Icons.Filled.WaterDrop, IconTints.Utilities)

    text.has("gas bill", "gas", "titas", "গ্যাস") ->
        IconStyle(Icons.Filled.LocalFireDepartment, IconTints.Utilities)

    text.has("tv", "television", "dish", "টিভি") ->
        IconStyle(Icons.Filled.Tv, IconTints.Utilities)

    text.has("light", "bulb") ->
        IconStyle(Icons.Filled.Lightbulb, IconTints.Utilities)

    // Housing.
    text.has(
        " rent ", "bhara", "vara", "ভাড়া", "house rent", "basa bhara"
    ) -> IconStyle(Icons.Filled.Home, IconTints.Home)

    text.has("furniture", "আসবাব") ->
        IconStyle(Icons.Filled.Chair, IconTints.Home)

    text.has("maintenance", "repair", "রক্ষণাবেক্ষণ", "মেরামত") ->
        IconStyle(Icons.Filled.Build, IconTints.Home)

    text.has(
        "housing", "home", "বাসস্থান", "বাসা", "household", "গৃহস্থালি"
    ) -> IconStyle(Icons.Filled.Home, IconTints.Home)

    // Shopping.
    text.has("cloth", "dress", "shirt", "পোশাক", "কাপড়", "shoes", "জুতা") ->
        IconStyle(Icons.Filled.Checkroom, IconTints.Shopping)

    text.has(
        "electronic", "gadget", "phone kin", "laptop kin", "ইলেকট্রনিক্স"
    ) -> IconStyle(Icons.Filled.Devices, IconTints.Shopping)

    text.has("online", "daraz", "অনলাইন") ->
        IconStyle(Icons.Filled.ShoppingBag, IconTints.Shopping)

    text.has(
        "shopping", "shop", "কেনাকাটা", "market", "mall"
    ) -> IconStyle(Icons.Filled.ShoppingBag, IconTints.Shopping)

    // Health.
    text.has(
        "medicine", "oshudh", "pharmacy", "ওষুধ", "ফার্মেসি"
    ) -> IconStyle(Icons.Filled.Medication, IconTints.Health)

    text.has("doctor", "hospital", "clinic", "ডাক্তার", "হাসপাতাল") ->
        IconStyle(Icons.Filled.LocalHospital, IconTints.Health)

    text.has("test", "pathology", "পরীক্ষা নিরীক্ষা", "diagnostic") ->
        IconStyle(Icons.Filled.Science, IconTints.Health)

    text.has("insurance", "বিমা") ->
        IconStyle(Icons.Filled.Shield, IconTints.Health)

    text.has("health", "স্বাস্থ্য", "fitness", "gym", "জিম") ->
        IconStyle(Icons.Filled.Favorite, IconTints.Health)

    // Education.
    text.has("book", "বই") ->
        IconStyle(Icons.Filled.MenuBook, IconTints.Education)

    text.has("exam", "পরীক্ষার ফি") ->
        IconStyle(Icons.Filled.Assignment, IconTints.Education)

    text.has(
        "education", "tuition", "school", "college", "course", "শিক্ষা",
        "টিউশন", "স্কুল", "কোর্স", "coaching"
    ) -> IconStyle(Icons.Filled.School, IconTints.Education)

    // Entertainment.
    text.has("movie", "cinema", "সিনেমা", "film") ->
        IconStyle(Icons.Filled.Movie, IconTints.Entertainment)

    text.has("game", "gaming", "গেম") ->
        IconStyle(Icons.Filled.SportsEsports, IconTints.Entertainment)

    text.has("streaming", "netflix", "youtube premium", "স্ট্রিমিং") ->
        IconStyle(Icons.Filled.Tv, IconTints.Entertainment)

    text.has("music", "গান", "concert") ->
        IconStyle(Icons.Filled.MusicNote, IconTints.Entertainment)

    text.has(
        "entertainment", "বিনোদন", "outing", "ঘোরাঘুরি", "picnic", "পিকনিক"
    ) -> IconStyle(Icons.Filled.Park, IconTints.Entertainment)

    // Travel.
    text.has(
        "travel", "flight", "ভ্রমণ", "tour", "ট্যুর", "air ticket", "বিমান"
    ) -> IconStyle(Icons.Filled.Flight, IconTints.Travel)

    text.has("hotel stay", "resort", "হোটেল") ->
        IconStyle(Icons.Filled.Hotel, IconTints.Travel)

    text.has("beach", "cox", "সৈকত") ->
        IconStyle(Icons.Filled.BeachAccess, IconTints.Travel)

    // Debt / EMI / DPS / goals / bills.
    text.has("emi", "কিস্তি") ->
        IconStyle(Icons.Filled.CalendarMonth, IconTints.Emi)

    text.has("dps", "deposit pension", "ডিপিএস") ->
        IconStyle(Icons.Filled.AccountBalance, IconTints.Bank)

    text.has(
        "loan", "rin", "ঋণ", "debt", "borrow", "ধার"
    ) -> IconStyle(Icons.Filled.Handshake, IconTints.Loan)

    text.has("interest", "সুদ") ->
        IconStyle(Icons.Filled.Percent, IconTints.Loan)

    text.has("goal", "লক্ষ্য", "target savings") ->
        IconStyle(Icons.Filled.Flag, IconTints.Goal)

    text.has(
        "bill", "বিল", "utility", "utilities", "ইউটিলিটি"
    ) -> IconStyle(Icons.Filled.ReceiptLong, IconTints.Bills)

    text.has("subscription", "সাবস্ক্রিপশন") ->
        IconStyle(Icons.Filled.Subscriptions, IconTints.Entertainment)

    text.has("tax", "কর", "vat", "fee", "ফি", "fees") ->
        IconStyle(Icons.Filled.ReceiptLong, IconTints.Generic)

    // Family / personal / gifts / charity / pets.
    text.has("zakat", "জাকাত", "sadaqah", "সাদাকা") ->
        IconStyle(Icons.Filled.Favorite, IconTints.Gift)

    text.has("gift", "উপহার", "eid salami", "সালামি") ->
        IconStyle(Icons.Filled.CardGiftcard, IconTints.Family)

    text.has("charity", "দান", "donation") ->
        IconStyle(Icons.Filled.Favorite, IconTints.Gift)

    text.has(
        "family", "পরিবার", "kids", "baby", "শিশু", "বাচ্চা"
    ) -> IconStyle(Icons.Filled.FamilyRestroom, IconTints.Family)

    text.has("childcare", "daycare") ->
        IconStyle(Icons.Filled.ChildCare, IconTints.Family)

    text.has(
        "personal care", "salon", "haircut", "ব্যক্তিগত", "চুল কাটা"
    ) -> IconStyle(Icons.Filled.ContentCut, IconTints.Personal)

    text.has("spa", "beauty", "cosmetic", "makeup") ->
        IconStyle(Icons.Filled.Spa, IconTints.Personal)

    text.has("pet", "pets", "dog", "পোষা") ->
        IconStyle(Icons.Filled.Pets, IconTints.Fuel)

    // Income.
    text.has(
        "salary", "beton", "বেতন", "payroll", "wage", "মজুরি"
    ) -> IconStyle(Icons.Filled.Payments, IconTints.Salary)

    text.has("business", "ব্যবসা", "shop income", "sales") ->
        IconStyle(Icons.Filled.Business, IconTints.Business)

    text.has("freelance", "ফ্রিল্যান্স", "fiverr", "upwork") ->
        IconStyle(Icons.Filled.Laptop, IconTints.Transport)

    text.has(
        "investment", "বিনিয়োগ", "stock", "share market", "dividend", "sanchaypatra",
        "সঞ্চয়পত্র"
    ) -> IconStyle(Icons.Filled.ShowChart, IconTints.Investment)

    text.has("refund", "ফেরত", "cashback") ->
        IconStyle(Icons.Filled.CurrencyExchange, IconTints.Personal)

    text.has("rental income", "ভাড়ার আয়") ->
        IconStyle(Icons.Filled.Home, IconTints.Utilities)

    text.has("allowance", "ভাতা", "pocket money", "হাত খরচ") ->
        IconStyle(Icons.Filled.AccountBalanceWallet, IconTints.Food)

    text.has("work", "job", "চাকরি") ->
        IconStyle(Icons.Filled.Work, IconTints.Salary)

    else -> null
}

/**
 * Icon + tint for a category. Name (EN/BN) wins so default
 * sub-categories that inherited the parent icon key still get their
 * own icon (Groceries, Tea & Snacks, Rickshaw/CNG, EMI...). Falls
 * back to the stored icon key and stored colour, then to a generic
 * chip tinted by income/expense type.
 */
fun categoryIconStyle(
    name: String?,
    nameBn: String? = null,
    type: String? = null,
    storedKey: String? = null,
    storedColorHex: String? = null
): IconStyle = cachedIconStyle(
    "c\u0000$name\u0000$nameBn\u0000$type\u0000$storedKey\u0000$storedColorHex"
) {
    categoryIconStyleUncached(name, nameBn, type, storedKey, storedColorHex)
}

private fun categoryIconStyleUncached(
    name: String?,
    nameBn: String?,
    type: String?,
    storedKey: String?,
    storedColorHex: String?
): IconStyle {
    styleForName(norm(name, nameBn))?.let { return it }
    val storedTint = storedColorHex?.let { parseColorHex(it, IconTints.Generic) }
    if (!storedKey.isNullOrBlank() && storedKey != "category") {
        return IconStyle(iconForKey(storedKey), storedTint ?: IconTints.Generic)
    }
    return IconStyle(
        Icons.Filled.Category,
        storedTint ?: if (type == "INCOME") IconTints.Salary else IconTints.Generic
    )
}

/**
 * Icon + tint for a wallet, from its name first (bKash/Nagad/Rocket
 * and other mobile banking get a phone in a brand-ish shade), then
 * its type, then the stored icon key.
 */
fun walletIconStyle(
    name: String?,
    type: String? = null,
    storedKey: String? = null
): IconStyle = cachedIconStyle("w\u0000$name\u0000$type\u0000$storedKey") {
    walletIconStyleUncached(name, type, storedKey)
}

private fun walletIconStyleUncached(
    name: String?,
    type: String?,
    storedKey: String?
): IconStyle {
    val text = norm(name)
    val byName = when {
        text.has("bkash", "বিকাশ") ->
            IconStyle(Icons.Filled.PhoneAndroid, IconTints.Bkash)
        text.has("nagad", "নগদ") ->
            IconStyle(Icons.Filled.PhoneAndroid, IconTints.Nagad)
        text.has("rocket", "রকেট", "dbbl mobile") ->
            IconStyle(Icons.Filled.PhoneAndroid, IconTints.Rocket)
        text.has("upay", "উপায়", "cellfin", "tap", "surecash", "mcash") ->
            IconStyle(Icons.Filled.PhoneAndroid, IconTints.MobileBanking)
        text.has("dps", "ডিপিএস") ->
            IconStyle(Icons.Filled.AccountBalance, IconTints.Bank)
        text.has("savings", "সঞ্চয়", "sanchay") ->
            IconStyle(Icons.Filled.Savings, IconTints.Savings)
        text.has("credit card", "debit card", "কার্ড") ->
            IconStyle(Icons.Filled.CreditCard, IconTints.Card)
        text.has("bank", "ব্যাংক") ->
            IconStyle(Icons.Filled.AccountBalance, IconTints.Bank)
        text.has("cash", "নগদ টাকা", "pocket", "মানিব্যাগ", "wallet") ->
            IconStyle(Icons.Filled.Payments, IconTints.Cash)
        else -> null
    }
    if (byName != null) return byName
    return when (type) {
        "CASH" -> IconStyle(Icons.Filled.Payments, IconTints.Cash)
        "BANK" -> IconStyle(Icons.Filled.AccountBalance, IconTints.Bank)
        "MFS" -> IconStyle(Icons.Filled.PhoneAndroid, IconTints.MobileBanking)
        "CARD" -> IconStyle(Icons.Filled.CreditCard, IconTints.Card)
        "SAVINGS" -> IconStyle(Icons.Filled.Savings, IconTints.Savings)
        "INVESTMENT" -> IconStyle(Icons.Filled.ShowChart, IconTints.Investment)
        else -> if (!storedKey.isNullOrBlank() && storedKey != "wallet") {
            IconStyle(iconForKey(storedKey), IconTints.Generic)
        } else {
            IconStyle(Icons.Filled.AccountBalanceWallet, IconTints.Cash)
        }
    }
}

/**
 * Deep card shade for a wallet (Home stack, Wallets list, wallet
 * detail hero, quick-add pills), so every wallet family reads as
 * its own colour instead of all sharing the default emerald:
 * Cash emerald, bKash rose, Nagad burnt orange, Rocket violet,
 * Bank steel blue, Savings teal, Credit indigo. Shades are rich
 * but soft (muted, not neon) and dark enough for white card text.
 *
 * A colour the user picked themselves in the wallet editor is
 * honoured (only darkened if too light for white text); the type
 * palette applies when the stored colour is still the app
 * default. Known mobile-banking brands keep their brand shade,
 * as before. Name matching covers English and Bangla spellings.
 */
fun walletCardColor(name: String?, type: String?, storedHex: String?): Color {
    val text = norm(name)
    val brand = when {
        text.has("bkash", "বিকাশ") -> Color(0xFFA92C5C)
        // "নগদ টাকা" means cash in hand, not Nagad.
        text.has("nagad") ||
            (text.has("নগদ") && !text.has("নগদ টাকা")) ->
            Color(0xFFB65316)
        text.has("rocket", "রকেট", "dbbl mobile") -> Color(0xFF5F4396)
        text.has("upay", "উপায়", "cellfin", "tap", "surecash", "mcash") ->
            Color(0xFF2E6B7E)
        else -> null
    }
    if (brand != null) return brand
    val custom = storedHex?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals("#0F6B5B", ignoreCase = true) }
    if (custom != null) {
        val picked = parseColorHex(custom)
        // White card text needs a sufficiently dark shade.
        return if (picked.luminance() > 0.16f) {
            lerp(picked, Color.Black, 0.28f)
        } else {
            picked
        }
    }
    return when {
        text.has("savings", "সঞ্চয়", "sanchay", "dps", "ডিপিএস") ->
            Color(0xFF0B6E68)
        text.has("credit card", "debit card", "কার্ড") ->
            Color(0xFF46539E)
        text.has("bank", "ব্যাংক") -> Color(0xFF2C5480)
        else -> when (type) {
            "CASH" -> Color(0xFF176B4D)
            "BANK" -> Color(0xFF2C5480)
            "MFS" -> Color(0xFF2E6B7E)
            "CARD" -> Color(0xFF46539E)
            "SAVINGS" -> Color(0xFF0B6E68)
            "INVESTMENT" -> Color(0xFF6E4585)
            else -> Color(0xFF3D5A54)
        }
    }
}

/**
 * Icon + tint for a record row. Sub-category name is the most
 * specific signal, then category name; when both are generic
 * (e.g. "Other") the note is checked so a "cigarette" or "cha"
 * record still gets its proper icon. Transfers and splits keep
 * their own symbols.
 */
fun recordIconStyle(
    categoryName: String?,
    subCategoryName: String? = null,
    type: String? = null,
    note: String? = null,
    splitCount: Int = 0
): IconStyle = cachedIconStyle(
    "r\u0000$categoryName\u0000$subCategoryName\u0000$type" +
        "\u0000$note\u0000$splitCount"
) {
    recordIconStyleUncached(
        categoryName, subCategoryName, type, note, splitCount
    )
}

private fun recordIconStyleUncached(
    categoryName: String?,
    subCategoryName: String?,
    type: String?,
    note: String?,
    splitCount: Int
): IconStyle {
    if (type == "TRANSFER") return IconStyle(Icons.Filled.SwapHoriz, IconTints.Transfer)
    if (splitCount > 0) return IconStyle(Icons.Filled.CallSplit, IconTints.Investment)
    styleForName(norm(subCategoryName))?.let { return it }
    styleForName(norm(categoryName))?.let { return it }
    styleForName(norm(note))?.let { return it }
    return IconStyle(
        Icons.Filled.Category,
        if (type == "INCOME") IconTints.Salary else IconTints.Generic
    )
}

/**
 * The standard tinted icon chip: soft tinted rounded square with
 * the icon in the full shade. Same shape everywhere so record,
 * category and wallet rows read as one system.
 */
@Composable
fun TintedIconChip(
    style: IconStyle,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    corner: Dp = 12.dp
) {
    val chipShape = remember(corner) { RoundedCornerShape(corner) }
    val chipColor = remember(style.tint) { style.tint.copy(alpha = 0.16f) }
    Box(
        modifier = modifier
            .size(size)
            .clip(chipShape)
            .background(chipColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.tint,
            modifier = Modifier.size(iconSize)
        )
    }
}
