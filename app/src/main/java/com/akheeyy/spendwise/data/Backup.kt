package com.akheeyy.spendwise.data

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ParsedBackup(
    val accounts: List<Account>,
    val categories: List<Category>,
    val txns: List<Txn>,
    val budgets: List<Budget>,
    val paymentMethods: List<PaymentMethod>,
    val themeMode: String?,
    val dateFormat: String?,
    val firstDayOfWeek: Int?,
    val language: String?
)

/** Offline backup (JSON) + CSV/Excel/PDF exports. No network involved. */
object BackupManager {

    private const val FORMAT = "spendwise-backup"
    private const val VERSION = 1

    fun buildBackupJson(
        accounts: List<Account>,
        categories: List<Category>,
        txns: List<Txn>,
        budgets: List<Budget>,
        paymentMethods: List<PaymentMethod>,
        settings: Settings?
    ): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("exportedAtEpochMs", System.currentTimeMillis())
        root.put("themeMode", settings?.themeMode ?: "SYSTEM")
        root.put("dateFormat", settings?.dateFormat ?: "DMY_TEXT")
        root.put("firstDayOfWeek", settings?.firstDayOfWeek ?: 1)
        root.put("language", settings?.language ?: "en")

        val accArr = JSONArray()
        accounts.forEach { a ->
            accArr.put(JSONObject().apply {
                put("id", a.id); put("name", a.name); put("type", a.type)
                put("isSavings", a.isSavings); put("isHidden", a.isHidden)
                put("openingPaise", a.openingPaise); put("sortOrder", a.sortOrder); put("createdAt", a.createdAt)
            })
        }
        root.put("accounts", accArr)

        val catArr = JSONArray()
        categories.forEach { c ->
            catArr.put(JSONObject().apply {
                put("id", c.id); put("name", c.name); put("kind", c.kind)
                put("colorHex", c.colorHex); put("iconKey", c.iconKey)
                put("isArchived", c.isArchived); put("sortOrder", c.sortOrder)
            })
        }
        root.put("categories", catArr)

        val txnArr = JSONArray()
        txns.forEach { t ->
            txnArr.put(JSONObject().apply {
                put("id", t.id); put("type", t.type); put("amountPaise", t.amountPaise)
                put("accountId", t.accountId)
                if (t.toAccountId != null) put("toAccountId", t.toAccountId)
                if (t.categoryId != null) put("categoryId", t.categoryId)
                put("note", t.note); put("dateEpochDay", t.dateEpochDay)
                if (t.billId != null) put("billId", t.billId)
                put("isSalary", t.isSalary)
                if (t.paymentMethodId != null) put("paymentMethodId", t.paymentMethodId)
                put("paymentMethodName", t.paymentMethodName)
                put("createdAt", t.createdAt)
            })
        }
        root.put("transactions", txnArr)

        val budArr = JSONArray()
        budgets.forEach { b ->
            budArr.put(JSONObject().apply {
                put("id", b.id); put("categoryId", b.categoryId); put("amountPaise", b.amountPaise)
            })
        }
        root.put("budgets", budArr)

        val payArr = JSONArray()
        paymentMethods.forEach { p ->
            payArr.put(JSONObject().apply {
                put("id", p.id); put("name", p.name); put("iconKey", p.iconKey)
                put("colorHex", p.colorHex); put("isArchived", p.isArchived); put("sortOrder", p.sortOrder)
            })
        }
        root.put("paymentMethods", payArr)
        return root.toString(2)
    }

    /** Validates fully before returning; throws IllegalArgumentException with a user-readable reason. */
    fun parseBackup(text: String): ParsedBackup {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IllegalArgumentException("This file is not a Spend Wise backup.")
        }
        if (root.optString("format") != FORMAT) {
            throw IllegalArgumentException("This file is not a Spend Wise backup.")
        }
        val version = root.optInt("version", 0)
        if (version < 1 || version > VERSION) {
            throw IllegalArgumentException("Unsupported backup version ($version). Update Spend Wise first.")
        }
        val accArr = root.optJSONArray("accounts")
            ?: throw IllegalArgumentException("Backup is missing accounts.")
        val txnArr = root.optJSONArray("transactions")
            ?: throw IllegalArgumentException("Backup is missing transactions.")

        val accounts = mutableListOf<Account>()
        for (i in 0 until accArr.length()) {
            val o = accArr.optJSONObject(i) ?: throw IllegalArgumentException("Invalid account entry in backup.")
            val name = o.optString("name", "")
            if (name.isBlank()) throw IllegalArgumentException("An account in the backup has no name.")
            accounts.add(
                Account(
                    id = o.optLong("id", 0),
                    name = name,
                    type = o.optString("type", "BANK"),
                    isSavings = o.optBoolean("isSavings", false),
                    isHidden = o.optBoolean("isHidden", false),
                    openingPaise = o.optLong("openingPaise", 0),
                    sortOrder = o.optInt("sortOrder", i),
                    createdAt = o.optLong("createdAt", 0)
                )
            )
        }
        val accountIds = accounts.map { it.id }.toSet()

        val categories = mutableListOf<Category>()
        val catArr = root.optJSONArray("categories") ?: JSONArray()
        for (i in 0 until catArr.length()) {
            val o = catArr.optJSONObject(i) ?: continue
            categories.add(
                Category(
                    id = o.optLong("id", 0),
                    name = o.optString("name", "Category"),
                    kind = o.optString("kind", "EXPENSE"),
                    colorHex = o.optLong("colorHex", 0),
                    iconKey = o.optString("iconKey", "dots"),
                    isArchived = o.optBoolean("isArchived", false),
                    sortOrder = o.optInt("sortOrder", i)
                )
            )
        }

        val txns = mutableListOf<Txn>()
        for (i in 0 until txnArr.length()) {
            val o = txnArr.optJSONObject(i) ?: throw IllegalArgumentException("Invalid transaction entry in backup.")
            if (!o.has("amountPaise") || !o.has("accountId")) {
                throw IllegalArgumentException("A transaction in the backup is incomplete.")
            }
            val accountId = o.optLong("accountId", 0)
            if (accountId !in accountIds) {
                throw IllegalArgumentException("A transaction refers to a missing account. Backup may be damaged.")
            }
            val type = o.optString("type", "")
            if (TxnType.values().none { it.name == type }) {
                throw IllegalArgumentException("Unknown transaction type '$type' in backup.")
            }
            txns.add(
                Txn(
                    id = o.optLong("id", 0),
                    type = type,
                    amountPaise = o.optLong("amountPaise", 0),
                    accountId = accountId,
                    toAccountId = if (o.has("toAccountId") && !o.isNull("toAccountId")) o.optLong("toAccountId") else null,
                    categoryId = if (o.has("categoryId") && !o.isNull("categoryId")) o.optLong("categoryId") else null,
                    note = o.optString("note", ""),
                    dateEpochDay = o.optLong("dateEpochDay", 0),
                    billId = if (o.has("billId") && !o.isNull("billId")) o.optLong("billId") else null,
                    isSalary = o.optBoolean("isSalary", false),
                    paymentMethodId = if (o.has("paymentMethodId") && !o.isNull("paymentMethodId")) o.optLong("paymentMethodId") else null,
                    paymentMethodName = o.optString("paymentMethodName", ""),
                    createdAt = o.optLong("createdAt", 0)
                )
            )
        }

        val budgets = mutableListOf<Budget>()
        val budArr = root.optJSONArray("budgets") ?: JSONArray()
        for (i in 0 until budArr.length()) {
            val o = budArr.optJSONObject(i) ?: continue
            budgets.add(Budget(o.optLong("id", 0), o.optLong("categoryId", 0), o.optLong("amountPaise", 0)))
        }

        val paymentMethods = mutableListOf<PaymentMethod>()
        val payArr = root.optJSONArray("paymentMethods") ?: JSONArray()
        for (i in 0 until payArr.length()) {
            val o = payArr.optJSONObject(i) ?: continue
            paymentMethods.add(
                PaymentMethod(
                    id = o.optLong("id", 0),
                    name = o.optString("name", "Method"),
                    iconKey = o.optString("iconKey", "dots"),
                    colorHex = o.optLong("colorHex", 0),
                    isArchived = o.optBoolean("isArchived", false),
                    sortOrder = o.optInt("sortOrder", i)
                )
            )
        }

        return ParsedBackup(
            accounts = accounts, categories = categories, txns = txns,
            budgets = budgets, paymentMethods = paymentMethods,
            themeMode = root.optString("themeMode", "").ifBlank { null },
            dateFormat = root.optString("dateFormat", "").ifBlank { null },
            firstDayOfWeek = if (root.has("firstDayOfWeek")) root.optInt("firstDayOfWeek", 1) else null,
            language = root.optString("language", "").ifBlank { null }
        )
    }

    // ---------- CSV / Excel / PDF exports ----------

    fun csvEsc(s: String): String =
        if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s

    fun xmlEsc(s: String): String = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun rowTexts(
        t: Txn,
        accountsById: Map<Long, Account>,
        categoriesById: Map<Long, Category>,
        billsById: Map<Long, Bill>
    ): List<String> {
        val amountInr = String.format(java.util.Locale.US, "%.2f", t.amountPaise / 100.0)
        return listOf(
            t.date.toString(),
            t.txnType.name,
            amountInr,
            accountsById[t.accountId]?.displayName ?: "",
            t.toAccountId?.let { accountsById[it]?.displayName } ?: "",
            t.categoryId?.let { categoriesById[it]?.name } ?: "",
            t.paymentMethodName,
            t.billId?.let { billsById[it]?.name } ?: "",
            t.note
        )
    }

    fun buildCsv(
        txns: List<Txn>,
        accountsById: Map<Long, Account>,
        categoriesById: Map<Long, Category>,
        billsById: Map<Long, Bill>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("date,type,amount_inr,account,to_account,category,payment_method,bill,note")
        for (t in txns.sortedBy { it.date }) {
            sb.appendLine(rowTexts(t, accountsById, categoriesById, billsById).joinToString(",") { csvEsc(it) })
        }
        return sb.toString()
    }

    /** Real Excel-readable .xls (SpreadsheetML XML). */
    fun buildExcelXls(
        txns: List<Txn>,
        accountsById: Map<Long, Account>,
        categoriesById: Map<Long, Category>,
        billsById: Map<Long, Bill>
    ): String {
        val header = listOf("Date", "Type", "Amount (INR)", "Account", "To account", "Category", "Payment method", "Bill", "Note")
        fun rowXml(cells: List<String>): String =
            "<Row>" + cells.joinToString("") { "<Cell><Data ss:Type=\"String\">${xmlEsc(it)}</Data></Cell>" } + "</Row>"
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<?mso-application progid=\"Excel.Sheet\"?>\n")
        sb.append("<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">\n")
        sb.append("<Worksheet ss:Name=\"Transactions\"><Table>\n")
        sb.append(rowXml(header)).append("\n")
        for (t in txns.sortedBy { it.date }) {
            sb.append(rowXml(rowTexts(t, accountsById, categoriesById, billsById))).append("\n")
        }
        sb.append("</Table></Worksheet>\n</Workbook>")
        return sb.toString()
    }

    /** Simple multi-page PDF statement using the Android PdfDocument API (no extra dependency). */
    fun writePdf(
        file: File,
        title: String,
        lines: List<String>
    ) {
        val doc = PdfDocument()
        val titlePaint = Paint().apply { textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val bodyPaint = Paint().apply { textSize = 11f }
        val linesPerPage = 38
        var pageNum = 1
        var index = 0
        while (true) {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawText(title, 40f, 50f, titlePaint)
            var y = 85f
            val end = minOf(index + linesPerPage, lines.size)
            while (index < end) {
                canvas.drawText(lines[index], 40f, y, bodyPaint)
                y += 20f
                index++
            }
            canvas.drawText("Page $pageNum", 40f, 810f, bodyPaint)
            doc.finishPage(page)
            pageNum++
            if (index >= lines.size) break
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
    }
}
