# Diamond House

Rent and building management for a commercial building in Rwanda. It covers tenants, rooms, agreements, rent payments and receipts, reminders, expenses, maintenance and monthly reports. Amounts are in RWF.

## Layout

| Folder | What it holds |
|---|---|
| `design/` | Reference screens. `Diamond-House-Screens.pdf` has all 63 screens in 21 groups. `Diamond-House.html` is the clickable prototype. Open it in a browser. |
| `prototype/` | Source for the HTML prototype (plain JS). See `prototype/README.md` for how to build and test it. |
| `app/` | *(coming)* The production Android app: Kotlin, Jetpack Compose, Supabase. |

## Production app decisions

- **Platform:** native Android, Kotlin and Jetpack Compose, with a Supabase backend.
- **Users:** a single manager login. Only the manager can record, change or reverse payments.
- **Reminders:** the app opens WhatsApp or SMS on the phone with each tenant's message already filled in. It does not send messages through an SMS service.
- **Money rules:** a receipt is never deleted. A reversal adds a correction entry instead. Reports show both *Received* (by payment date) and *Rent covered* (by the period the payment settles). Closed months are read-only.

All names and amounts in the prototype are fictional.
