package com.akheeyy.spendwise.domain

/** Default expense categories: name, muted brand-safe color (ARGB), icon key. */
object CategoryDefaults {

    data class Default(val name: String, val colorHex: Long, val iconKey: String)

    val LIST: List<Default> = listOf(
        Default("Food & Dining", 0xFFE67E22, "restaurant"),
        Default("Groceries", 0xFF2E9E5B, "cart"),
        Default("Travel", 0xFF3B82C4, "flight"),
        Default("Transport", 0xFF4A90D9, "car"),
        Default("Shopping", 0xFFD65A9E, "bag"),
        Default("Bills & Recharge", 0xFF7C5CBF, "receipt"),
        Default("Health", 0xFFD6455B, "heart"),
        Default("Education", 0xFF2A9DB5, "book"),
        Default("Entertainment", 0xFFE8A33D, "movie"),
        Default("Rent", 0xFF8A6D3B, "home"),
        Default("Fuel", 0xFF5B7C99, "fuel"),
        Default("Family & Gifts", 0xFFE06C75, "gift"),
        Default("Personal Care", 0xFF9B7EBD, "cut"),
        Default("Personal", 0xFFC27BA0, "star"),
        Default("Loan / EMI", 0xFF546E7A, "card"),
        Default("Other", 0xFF8A8F98, "dots")
    )

    /** Icon choices offered in the category creator (keys map to Material vectors in UI). */
    val ICON_KEYS: List<String> = listOf(
        "restaurant", "cart", "car", "flight", "bag", "receipt", "heart", "book", "movie",
        "home", "fuel", "gift", "people", "cut", "card", "star", "laptop", "chart", "dots"
    )

    /** Default income categories. */
    val INCOME_LIST: List<Default> = listOf(
        Default("Salary", 0xFF2E9E5B, "card"),
        Default("Business", 0xFF3B82C4, "bag"),
        Default("Freelance", 0xFF2A9DB5, "laptop"),
        Default("Investment Returns", 0xFF7C5CBF, "chart"),
        Default("Gift", 0xFFE06C75, "gift"),
        Default("Other Income", 0xFF8A8F98, "dots")
    )

    /** Swatches offered in the category creator (ARGB). */
    val COLOR_SWATCHES: List<Long> = LIST.map { it.colorHex }.distinct() + listOf(0xFF0E8A4D, 0xFF2F6BB3)

    const val FALLBACK_COLOR: Long = 0xFF8A8F98
}
