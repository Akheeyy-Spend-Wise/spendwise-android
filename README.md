# Spend Wise

A simple expense tracker for ordinary people. No login, no ads, works fully offline —
your money data never leaves the phone.

- **Bank · Savings · Cash** — your money places, shown as three simple cards.
- **Expense** — add in seconds: amount → category → save. Optional note.
- **Categories** — 14 defaults (Food & Dining, Groceries, Travel, Shopping, Bills & Recharge,
  Health, Education, Entertainment, Rent, Fuel, Family & Gifts, Personal Care, Loan / EMI, Other),
  each with its own color + icon. Create your own (name, icon, color), edit or archive any
  category under More → Expense categories; archiving keeps history intact.
- **Add money** per account (salary, top-ups), **move money** between accounts
  (transfers are not expenses).
- **History** — plain date-grouped list; tap to edit, swipe-free delete button.
- Money stored as whole paise (`Long`). Currency: ₹ INR.
- Package `com.akheeyy.spendwise` · Min SDK 26 · Target SDK 35
- Kotlin + Jetpack Compose + Room + WorkManager

## Build

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug builds use applicationId suffix `.debug`.

## Releases & signing

Push a version tag to build a signed APK + AAB and publish a GitHub Release:

```bash
git tag v0.4.0 && git push origin v0.4.0
```

Release files are named `SpendWise-vX.Y.Z.apk` / `.aab`. Installed release builds check
this repository's latest GitHub Release (daily, or manually via More → Check for updates),
download the APK, verify package + version + signing certificate, then open the Android
installer. The repository is public so update checks need no token; the signing key itself
never leaves GitHub Secrets. Testers can equally follow releases with Obtainium.

Release signing comes from GitHub Secrets in CI (`SIGNING_KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). For local release builds set the
same environment variables or a git-ignored `keystore.properties`.
**Back up the keystore and passwords offline** — losing the key means existing
installs/Play listings can never be updated again.

Launcher and store icons are generated from `spend_wise_icon.png` (1080×1080);
`store-icon-512.png` is the Play Store 512×512 icon.
