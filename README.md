# Spend Wise

A simple, completely offline expense tracker for ordinary people. No login, no ads,
no cloud sync, no tracking — all data stays on the phone. Currency fixed to ₹ INR.

Download & share page: <https://akheeyy-spend-wise.github.io/spendwise-android/> (source in `docs/`)

- **Bank · Savings · Cash** accounts with ledger-derived balances; transfers between
  accounts are not expenses.
- **Dashboard** — total balance, income/expenses this month, today's expenses,
  monthly budget progress, 6-month income-vs-expense bar chart, top spending
  categories, recent transactions, quick Add Expense / Add Income actions.
- **Transactions** — add/edit/delete income & expenses (amount, category, account,
  payment method, date, note), with search, filters (type, date range incl. custom,
  category) and sorting (date/amount). Delete always asks first.
- **Categories** — 16 expense defaults (Food & Dining, Groceries, Travel, Transport,
  Shopping, Bills & Recharge, Health, Education, Entertainment, Rent, Fuel,
  Family & Gifts, Personal Care, Personal, Loan/EMI, Other) and income defaults
  (Salary, Business, Freelance, Investment Returns, Gift, Other Income), each with
  color + icon. Create, edit, archive or delete custom categories.
- **Payment methods** — Cash, UPI, Debit Card, Credit Card, Net Banking,
  Bank Transfer, Other by default; add/edit/archive/delete your own.
- **Budget** — monthly total + category-wise budgets with progress bars and
  over-budget warnings. Remaining = Budget − Spent.
- **Reports** — daily / weekly / monthly / yearly / custom-range reports with bar
  chart (income vs expenses), donut chart (category split), spending-trend line
  chart, insights (highest category, month comparison, average daily spend,
  total savings = income − expenses).
- **Backup & restore** — full JSON backup export/import with validation and
  overwrite confirmation; transactions export to CSV, Excel (.xls) and PDF.
  Preserves accounts, transactions, categories, payments, budgets and settings.
- **Settings** — Light/Dark/System theme, date format, first day of week,
  manage categories & payment methods, GitHub update check, clear all data,
  app & privacy information.
- **Navigation** — Home · Transactions · Budget · Reports · Settings, with a
  center **+** quick-add button (expense / income / move money).

Data model: Kotlin + Jetpack Compose + Room (offline SQLite, additive migrations —
existing installs keep their data). Package `com.akheeyy.spendwise`,
min SDK 26, target SDK 35.

## Build (GitHub Actions only)

Pushes to `main` run unit tests + debug build on GitHub Actions. Tagging builds the
signed release:

```bash
git tag v1.0.0 && git push origin v1.0.0
```

Release files are named `SpendWise-vX.Y.Z.apk` / `.aab`. Installed release builds check
this repository's latest GitHub Release (hourly on app open, or manually via
Settings → Check for updates), download the APK, verify package + version + signing
certificate, then open the Android installer. The repository is public so update checks
need no token; the release signing key lives only in GitHub Secrets.

Launcher and store icons are generated from `spend_wise_icon.png` (1080×1080);
`store-icon-512.png` is the Play Store 512×512 icon.
