package com.akheeyy.spendwise.domain

/** Default payment methods: name, icon key, ARGB color. */
object PaymentDefaults {

    data class Default(val name: String, val iconKey: String, val colorHex: Long)

    val LIST: List<Default> = listOf(
        Default("Cash", "cash", 0xFF2E9E5B),
        Default("UPI", "upi", 0xFF3B82C4),
        Default("Debit Card", "card", 0xFF7C5CBF),
        Default("Credit Card", "card", 0xFFD65A9E),
        Default("Net Banking", "bank", 0xFF2A9DB5),
        Default("Bank Transfer", "transfer", 0xFF546E7A),
        Default("Other", "dots", 0xFF8A8F98)
    )

    val ICON_KEYS: List<String> = listOf("cash", "upi", "card", "bank", "transfer", "wallet", "dots")
}
