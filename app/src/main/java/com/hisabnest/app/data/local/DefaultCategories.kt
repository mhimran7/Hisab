package com.hisabnest.app.data.local

/** Default categories from kit Part 4.1 / 4.2, with Bangla names. */
object DefaultCategories {

    private data class Spec(
        val id: String,
        val name: String,
        val nameBn: String,
        val icon: String,
        val colorHex: String,
        val children: List<Spec> = emptyList()
    )

    private fun child(id: String, name: String, nameBn: String) =
        Spec(id, name, nameBn, "category", "#5B6B67")

    private val expense = listOf(
        Spec("cat_exp_food", "Food & Dining", "খাবার ও ডাইনিং", "restaurant", "#C46A3B", listOf(
            child("cat_exp_food_groceries", "Groceries", "মুদি বাজার"),
            child("cat_exp_food_restaurants", "Restaurants", "রেস্তোরাঁ"),
            child("cat_exp_food_tea", "Tea & Snacks", "চা ও নাস্তা"),
            child("cat_exp_food_delivery", "Delivery", "ডেলিভারি")
        )),
        Spec("cat_exp_transport", "Transport", "পরিবহন", "car", "#4A6FA5", listOf(
            child("cat_exp_transport_fuel", "Fuel", "জ্বালানি"),
            child("cat_exp_transport_rickshaw", "Rickshaw/CNG", "রিকশা/সিএনজি"),
            child("cat_exp_transport_rideshare", "Ride-share", "রাইড-শেয়ার"),
            child("cat_exp_transport_public", "Public transport", "গণপরিবহন"),
            child("cat_exp_transport_parking", "Parking", "পার্কিং")
        )),
        Spec("cat_exp_bills", "Bills & Utilities", "বিল ও ইউটিলিটি", "receipt", "#B54708", listOf(
            child("cat_exp_bills_electricity", "Electricity", "বিদ্যুৎ"),
            child("cat_exp_bills_gas", "Gas", "গ্যাস"),
            child("cat_exp_bills_water", "Water", "পানি"),
            child("cat_exp_bills_internet", "Internet", "ইন্টারনেট"),
            child("cat_exp_bills_mobile", "Mobile recharge", "মোবাইল রিচার্জ"),
            child("cat_exp_bills_tv", "TV", "টিভি")
        )),
        Spec("cat_exp_housing", "Housing", "বাসস্থান", "home", "#0B4D55", listOf(
            child("cat_exp_housing_rent", "Rent", "ভাড়া"),
            child("cat_exp_housing_maintenance", "Maintenance", "রক্ষণাবেক্ষণ"),
            child("cat_exp_housing_furniture", "Furniture", "আসবাবপত্র")
        )),
        Spec("cat_exp_shopping", "Shopping", "কেনাকাটা", "shopping", "#A34A5E", listOf(
            child("cat_exp_shopping_clothes", "Clothes", "পোশাক"),
            child("cat_exp_shopping_electronics", "Electronics", "ইলেকট্রনিক্স"),
            child("cat_exp_shopping_household", "Household", "গৃহস্থালি"),
            child("cat_exp_shopping_online", "Online", "অনলাইন")
        )),
        Spec("cat_exp_health", "Health", "স্বাস্থ্য", "health", "#067647", listOf(
            child("cat_exp_health_medicine", "Medicine", "ওষুধ"),
            child("cat_exp_health_doctor", "Doctor", "ডাক্তার"),
            child("cat_exp_health_tests", "Tests", "পরীক্ষা"),
            child("cat_exp_health_insurance", "Insurance", "বিমা")
        )),
        Spec("cat_exp_education", "Education", "শিক্ষা", "school", "#7A6BB5", listOf(
            child("cat_exp_education_tuition", "Tuition", "টিউশন"),
            child("cat_exp_education_books", "Books", "বই"),
            child("cat_exp_education_courses", "Courses", "কোর্স"),
            child("cat_exp_education_exam", "Exam fees", "পরীক্ষার ফি")
        )),
        Spec("cat_exp_entertainment", "Entertainment", "বিনোদন", "movie", "#8A6BB5", listOf(
            child("cat_exp_entertainment_movies", "Movies", "সিনেমা"),
            child("cat_exp_entertainment_games", "Games", "গেম"),
            child("cat_exp_entertainment_streaming", "Streaming", "স্ট্রিমিং"),
            child("cat_exp_entertainment_outings", "Outings", "ঘোরাঘুরি")
        )),
        Spec("cat_exp_family", "Family & Kids", "পরিবার ও শিশু", "family", "#B85C83"),
        Spec("cat_exp_personal", "Personal Care", "ব্যক্তিগত যত্ন", "person", "#4A8A9B"),
        Spec("cat_exp_gifts", "Gifts & Charity", "উপহার ও দান", "gift", "#4E9276", listOf(
            child("cat_exp_gifts_zakat", "Zakat", "জাকাত"),
            child("cat_exp_gifts_sadaqah", "Sadaqah", "সাদাকা"),
            child("cat_exp_gifts_gifts", "Gifts", "উপহার")
        )),
        Spec("cat_exp_travel", "Travel", "ভ্রমণ", "flight", "#4A6FA5"),
        Spec("cat_exp_debt", "Debt & Loans", "ঋণ", "loan", "#B42318", listOf(
            child("cat_exp_debt_emi", "EMI", "EMI"),
            child("cat_exp_debt_interest", "Interest", "সুদ"),
            child("cat_exp_debt_fees", "Fees", "ফি"),
            child("cat_exp_debt_payment", "Loan payment", "ঋণ পরিশোধ")
        )),
        Spec("cat_exp_subscriptions", "Subscriptions", "সাবস্ক্রিপশন", "subscriptions", "#7A6BB5"),
        Spec("cat_exp_taxes", "Taxes & Fees", "কর ও ফি", "tax", "#475467"),
        Spec("cat_exp_pets", "Pets", "পোষা প্রাণী", "pets", "#B45309"),
        Spec("cat_exp_other", "Other", "অন্যান্য", "category", "#667085")
    )

    private val income = listOf(
        Spec("cat_inc_salary", "Salary", "বেতন", "work", "#067647"),
        Spec("cat_inc_business", "Business", "ব্যবসা", "business", "#0B4D55"),
        Spec("cat_inc_freelance", "Freelance", "ফ্রিল্যান্স", "laptop", "#4A6FA5"),
        Spec("cat_inc_gift", "Gift", "উপহার", "gift", "#B85C83"),
        Spec("cat_inc_interest", "Interest", "সুদ", "percent", "#4E9276"),
        Spec("cat_inc_investment", "Investment returns", "বিনিয়োগের আয়", "chart", "#7A6BB5"),
        Spec("cat_inc_refund", "Refund", "ফেরত", "refund", "#4A8A9B"),
        Spec("cat_inc_cashback", "Cashback", "ক্যাশব্যাক", "refund", "#4E9276"),
        Spec("cat_inc_rental", "Rental income", "ভাড়ার আয়", "home", "#B54708"),
        Spec("cat_inc_allowance", "Allowance", "ভাতা", "wallet", "#C46A3B"),
        Spec("cat_inc_loan", "Loan received", "ধার পাওয়া", "loan", "#4A7DFF"),
        Spec("cat_inc_other", "Other", "অন্যান্য", "category", "#667085")
    )

    fun build(now: Long): List<CategoryEntity> {
        val result = mutableListOf<CategoryEntity>()
        fun addAll(specs: List<Spec>, type: String) {
            specs.forEachIndexed { index, spec ->
                result += CategoryEntity(
                    id = spec.id,
                    name = spec.name,
                    nameBn = spec.nameBn,
                    type = type,
                    icon = spec.icon,
                    colorHex = spec.colorHex,
                    parentId = null,
                    isDefault = true,
                    sortOrder = index,
                    createdAt = now,
                    updatedAt = now
                )
                spec.children.forEachIndexed { childIndex, childSpec ->
                    result += CategoryEntity(
                        id = childSpec.id,
                        name = childSpec.name,
                        nameBn = childSpec.nameBn,
                        type = type,
                        icon = spec.icon,
                        colorHex = spec.colorHex,
                        parentId = spec.id,
                        isDefault = true,
                        sortOrder = childIndex,
                        createdAt = now,
                        updatedAt = now
                    )
                }
            }
        }
        addAll(expense, "EXPENSE")
        addAll(income, "INCOME")
        return result
    }
}
