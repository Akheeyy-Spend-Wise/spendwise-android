# Spend Wise

Android expense app for ordinary people. Answers one question: **“How much can I spend today?”**

- Kotlin + Jetpack Compose + Room + WorkManager
- Works fully offline. No login, no ads, no tracking — data stays on the phone.
- Money stored as whole paise (`Long`). Currency: ₹ INR.
- Package: `com.akheeyy.spendwise` · Min SDK 26 · Target SDK 35

## Features (V1)

1. **Setup** – banks/cash with balances, salary bank, fixed monthly payday, bills, per-period savings target.
2. **Home** – every account, spendable & savings totals, today's limit and amount left today, one-tap Add buttons.
3. **Add income** – salary goes to the salary bank by default; payday asks you to confirm the amount that arrived (recorded on arrival date). Extra income affects the limit from tomorrow.
4. **Add expense** – two taps: amount → Save (category/account preselected from last use). Optional note.
5. **Transfer** – bank-to-bank, ATM withdrawal (bank → cash), move to savings. Transfers are not expenses.
6. **Accounts** – any number of banks + cash, any can be savings, rename, hide (history kept), correct balance (adjustment entry; today's limit recalculates immediately).
7. **History** – view, edit, delete everything.
8. **Bills** – one-off or repeat monthly, due dates, reminders, overdue bills stay reserved until paid or deleted.
9. **Summary** – monthly totals by category, net savings movement, CSV export via share sheet.

### Daily limit

```
moneyLeft   = non-savings balances − unpaid bills due before payday − savings target not yet moved this period
todayLimit  = moneyLeft at start of today / days until payday (including today)
leftToday   = todayLimit − spent today (bill payments not counted)
```

If money left is negative, the limit is ₹0 and the overspent amount is shown.

Pure logic lives in `domain/DailyLimit.kt` with unit tests (`DailyLimitTest`) covering payday clamping (31 → month-end), midnight/payday boundaries, overdue bills and savings targets.

## Build

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug builds use applicationId suffix `.debug`.

## Releases & signing

Push a tag to build a signed APK + AAB and publish a GitHub Release:

```bash
git tag v0.1.0 && git push origin v0.1.0
```

Release signing is configured in CI from GitHub Secrets (`SIGNING_KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). For local release builds, create a
git-ignored `keystore.properties` (see `app/build.gradle.kts`) or set the same-named
environment variables. **Back up the keystore and passwords offline** — losing the
key means existing installs/Play listings can never be updated again.

Testers can follow releases via [Obtainium](https://obtainium.imranr.dev/) pointing at
this repository's releases. Public distribution via Play Store closed testing → production.

## Not in V1

Cloud sync, ads, SMS reading, bank linking, bill photos, credit cards.
