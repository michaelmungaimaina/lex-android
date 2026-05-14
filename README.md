# Lex Car & Carpet Cleaners — POS System v5.0

## Overview
Full-stack Android POS + Node.js backend for Lex Car & Carpet Cleaners.

- **Android**: Java, Room DB, Retrofit 2, ViewPager2, Material 3
- **Backend**: Node.js / Express / MySQL / Sequelize
- **Payments**: M-Pesa Daraja API (STK Push + Callbacks)
- **SMS**: Africa's Talking
- **Architecture**: Offline-first with UUID sync

---

## Quick Start

### Backend
```bash
cd lex-backend
npm install
cp .env.example .env          # fill in DB, JWT, M-Pesa, SMS keys
mysql -u root -p < database/schema.sql
mysql -u root -p lex_carwash_db < database/seed.sql
npm run dev                   # or: docker-compose up
```

**Default login**: phone `0700000000`, password `Admin@123`

### Android
1. Open `lex-android/` in Android Studio
2. Edit `app/build.gradle` → update `API_BASE_URL` to your server
3. Run on device or emulator (min SDK 24)

---

## Architecture

### Branches
| Branch | Carwash Paybill | Carpet Paybill |
|--------|----------------|----------------|
| Lower Kabete | 4168143 | 4141576 |
| Kamuti-ini | 41681431 | — |

### Roles
`DIRECTOR(5) > OPS_MANAGER(4) > PAYROLL_ADMIN(3) > SUPERVISOR(2) > ATTENDANT(1)`

---

## Android Modules

### Home Activity
- Central hub with **ViewPager2** — 4 swipeable tabs:
  - **POS** — vehicle transactions list, balance strips, FAB to add
  - **UNMATCHED** — M-Pesa callbacks awaiting matching
  - **CASH** — cash collections by vehicle or carpet
  - **COMMISSIONS** — per-attendant KPI cards (role-based)
- **Bottom Navigation** launches separate activities (Sales, Commissions, Dashboard)
- **FAB** opens `BottomSheetDialog` to choose vehicle or carpet

### Transaction (POS)
- Vehicle lookup by registration → shows outstanding balance / loyalty status
- Per-service attendant assignment (each service has its own attendant list)
- Commission = price × 25% ÷ number of attendants on that service
- Loyalty: every 10 washes earns a FREE wash
- Payment: Cash / M-Pesa / Card / Mixed
- Offline-first: saves to Room DB → syncs when connected

### Carpet Jobs
- Multi-carpet per client (add as many carpets as needed)
- Each carpet: type (Normal KES 30/sqm | Fluffy KES 35/sqm), dimensions, photo
- **Client Offer Amount**: if offer < calculated price → discount calculated automatically
  - Discount stored as `DISCOUNT_PENDING` in notes
  - Director/OpsManager approves by long-pressing carpet in list
- Commission per carpet calculated independently

### Services Management
- Full CRUD for services from within the app
- Per-vehicle-model pricing grid
- Carwash / Carpet filter
- Export to PDF or Excel

### Users / Attendants
- Full user management (Create, Read, Update, Deactivate)
- Role assignment with colour-coded badges
- Reset password from app
- View attendant ledger

### Payroll
- Create payroll runs (select branch + period)
- View commissions (CLEARED → ready for payroll), deductions
- Approve → Mark Paid flow
- Auto-deductions from savings on payroll payment
- Export PDF/Excel

### Employee Savings
- Multiple savings accounts per attendant (House Fund, School Fees, etc.)
- **Auto-deduction**: FIXED (KES/payroll) or PERCENTAGE (% of net pay)
  - Triggered automatically when payroll is marked as PAID
- Manual operations: Deposit, Withdraw (with reason), Admin Adjustment
- Goal tracking with progress bar
- **Statement generation**: PDF (branded HTML) or Excel (CSV)
- Branch-level summary export
- Attendant dropdown + Account dropdown for navigation

### Stock Management
- **Consumables**: track opening qty → record usage → mark finished → restock
- **Equipment**: vacuum machines, motorbikes, vehicles — assign to attendants
- **Assignments**: accountability log (who has what, when assigned/returned)
- **Petty Cash**: expense/credit ledger with running balance

### Reports
- Daily summary: carwash + carpet + payment breakdown + hourly
- Attendant performance (carwash + carpet + commissions)
- Cash reconciliation (received vs deposited)
- Vehicle balances (outstanding + credit accounts)
- Commission detailed report
- Export all reports to PDF or Excel

### Receipts
- Long-press any transaction → Share E-Receipt / Print / Send SMS
- Branded HTML receipt with service lines, attendants, payment status

### Licences
- Complete listing of all open-source libraries used
- Apache 2.0 and MIT licence texts

### Dark / Light Theme
- Toggle from drawer or settings popup
- Persisted across restarts
- Status bar matches red primary (#E8001D)

---

## Backend API Summary

```
POST   /api/auth/login
POST   /api/auth/refresh
GET    /api/auth/me

GET    /api/users
POST   /api/users
PUT    /api/users/:id
POST   /api/users/:id/reset-password
DELETE /api/users/:id

GET    /api/services              (with pricing)
POST   /api/services
PUT    /api/services/:id
POST   /api/services/:id/pricing

GET    /api/clients
POST   /api/clients
POST   /api/clients/:id/loyalty

POST   /api/vehicles/lookup
POST   /api/vehicles/transactions
GET    /api/vehicles/transactions
GET    /api/vehicles/transactions/:id
POST   /api/vehicles/transactions/:id/payment
POST   /api/vehicles/transactions/:id/discount

GET    /api/carpet
POST   /api/carpet
POST   /api/carpet/batch          (multi-carpet per client)
POST   /api/carpet/:id/payment
POST   /api/carpet/:id/discount   (Director/OpsManager only)

POST   /api/payments/mpesa/stk
POST   /api/payments/mpesa/callback/carwash   (Safaricom webhook)
POST   /api/payments/mpesa/callback/carpet    (Safaricom webhook)
GET    /api/payments/mpesa/unmatched
POST   /api/payments/mpesa/manual-match
POST   /api/payments/deposits
GET    /api/payments/deposits

GET    /api/payroll/runs
POST   /api/payroll/runs
GET    /api/payroll/runs/:id
POST   /api/payroll/runs/:id/approve
POST   /api/payroll/runs/:id/pay
POST   /api/payroll/deductions
GET    /api/payroll/ledger/:attendant_id
GET    /api/payroll/summary/:attendant_id

# SAVINGS (NEW)
GET    /api/savings/accounts                   (attendants see own only)
POST   /api/savings/accounts
PUT    /api/savings/accounts/:id
DELETE /api/savings/accounts/:id               (balance must be 0)
GET    /api/savings/accounts/:id/transactions  (statement data)
POST   /api/savings/accounts/:id/deposit
POST   /api/savings/accounts/:id/withdraw
POST   /api/savings/accounts/:id/adjust        (admin only)
GET    /api/savings/summary                    (branch totals)
GET    /api/savings/statement/:attendant_id

GET    /api/reports/daily
GET    /api/reports/attendants
GET    /api/reports/cash-reconciliation
GET    /api/reports/vehicle-balances
GET    /api/reports/commissions
GET    /api/reports/stock-usage
GET    /api/reports/petty-cash

GET    /api/stock/consumables
POST   /api/stock/consumables
POST   /api/stock/consumables/:id/usage
POST   /api/stock/consumables/:id/restock
GET    /api/stock/equipment
POST   /api/stock/equipment
POST   /api/stock/equipment/:id/assign
POST   /api/stock/equipment/:id/return
GET    /api/stock/assignments
GET    /api/stock/petty-cash
POST   /api/stock/petty-cash

POST   /api/sync/push              (offline → server)
GET    /api/sync/pull              (server → device)

GET    /health
```

---

## Database Tables

| Table | Purpose |
|-------|---------|
| branches | Branch config + M-Pesa credentials |
| users | All staff (Director → Attendant) |
| vehicle_models | Saloon, SUV, Mini SUV, etc. |
| services | Carwash/carpet services |
| service_pricing | Price per service per model |
| clients | Customer records + loyalty |
| vehicles | Registration + loyalty washes |
| vehicle_transactions | POS records |
| transaction_service_lines | Per-service line in a txn |
| transaction_attendants | Per-service attendant assignment |
| carpet_jobs | Carpet job records |
| carpet_job_attendants | Per-carpet attendant assignment |
| payments | All payment records |
| cash_deposits | Bank deposit records |
| mpesa_callbacks | STK push callbacks |
| attendant_ledger | Running commission ledger |
| deductions | Salary deductions (advance/loan/damage) |
| payroll_runs | Payroll period runs |
| payroll_lines | Per-attendant payroll lines |
| loyalty_rewards | Free wash / carpet rewards |
| discounts | Discount records (director-approved) |
| stock_consumables | Soap, detergents, fuel |
| stock_usage_logs | Consumable usage history |
| stock_equipment | Machines, motorbikes, vehicles |
| stock_assignments | Equipment → attendant accountability |
| petty_cash | Petty cash ledger |
| sms_logs | Africa's Talking SMS history |
| refresh_tokens | JWT refresh token rotation |
| **savings_accounts** | Employee savings accounts |
| **savings_transactions** | Savings credits/debits + running balance |

---

## Permissions (Android)
- `CAMERA` — carpet photo capture
- `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` — photo access
- `WRITE_EXTERNAL_STORAGE` — export files (Android ≤ 9)
- `INTERNET` — API communication + M-Pesa
- `ACCESS_NETWORK_STATE` — offline detection
- `POST_NOTIFICATIONS` — sync notifications
- `RECEIVE_BOOT_COMPLETED` — restart sync on boot

All permissions requested at runtime with rationale dialog.

---

## Exports
All data screens support:
- **PDF** — branded HTML via system Share Sheet
- **Excel/CSV** — compatible with Excel and Google Sheets

Reports available:
- Transactions
- Commissions
- Services & pricing
- Payroll runs
- Savings statements (per account + branch summary)
- Stock usage
- Petty cash ledger

---

*Lex Car & Carpet Cleaners POS v5.0*
