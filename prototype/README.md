# Diamond House | Soft Monochrome screen preview

Open **Diamond-House.html** in a browser on a laptop. Use the group menu or arrow keys to see 21 sets of three phone screens. Click any screen to open it, then use the controls inside the phone. **Try the app** opens the dashboard. On a phone use the profile icon on Home, then **All screens**.

The **Diamond-House-Preview.apk** is an optional Android preview with a separate package name and a local debug signature. It runs the same self-contained interface in an Android WebView. It needs no network permission. This build is for interface review only. A full app release would use its own signing key. There is no requirement to install anything to review the HTML or PDF.

## Try the workflows

- In **Money**, tap the month below the title. Sort the months by date or total. Pick a month and switch between individual payments and totals per tenant. Sort by date, amount, room or name. Search by room, tenant, method or receipt. The top total always describes the month, and a separate matching total follows the search.
- **Received** counts payments on the date they were recorded as received. **Rent covered** shows the periods the payments settle. Nova Print paid 250,000 RWF in November for December in the example. Look up Nova Print in November and compare both views. The old sample receipts are read-only. January entries are editable through reversal.
- From Home, select **Record payment** and choose Kivu Studio. Enter 100,000 RWF in January 2027, choose MoMo and save. The outstanding amount changes from 150,000 to 50,000 RWF. Open the new receipt to reverse the payment.
- Choose **Reminders** and select Kivu Studio and Nova Print. Edit one template and preview the individual balances. Tap the channel or a recipient to change the method. Each composer is a simulation. The copy control uses the local clipboard.
- In **More**, open **Maintenance**. Resolve an issue with a cost, then check **Expenses** for its linked entry.
- In **More**, open **Settings** to try an offline status, inspect backups or reset the sample data.

## Preview boundaries

All business names, amounts, balances and histories are fictional. The sample month is January 2027. Changes live only in the current page session and reset on reload. The three document-review examples are illustrative. No Word file or real tenant record is bundled. Use fictional information only.

This prototype demonstrates interface states. It has no live authentication, permanent ledger, automated billing service, document upload, Supabase connection, real backup, restore or message delivery. The sample charts and sync status are illustrative. Do not use it to manage live rent. The production Kotlin and Compose application is separate work.

## Rebuilding

Use Node.js 22 and npm. The dependencies and lock file are included. From the project directory run `npm ci` and then `node build.cjs`. The build writes a standalone HTML file to a sibling folder named `outputs` and embeds Inter and Lucide with their license notices.

For automated checks on Windows, make sure Chrome is installed in its default location. Run `node check.cjs`, `node navigation.cjs` and `node reports.test.cjs` to check layouts, interactions and monthly totals. Run `node export.cjs` to generate the PDF, the overview and the individual PNGs. Create the sibling folder `work` first if needed. The PNGs go in `work/screens`.

Run `node review.cjs` to check the hand-drawn title art and render current and proposed layouts for Money and Tenants. The optional layouts follow a design review informed by [Unslop by Damir Sokolovsky](https://github.com/heydamir/unslop) and are separate from the working preview.

For the Android preview, use JDK 21, Android platform 34 and build tools 35.0.0. Set JAVA_HOME and ANDROID_HOME. After building the HTML, run `./android/build.ps1` in PowerShell 7. The script creates a local test key under android/build. Keep it out of source control. Never use this key for production.
