# Online backup

The app keeps everything on the phone and works without internet. After each change it sends a full copy of the building to one Supabase table, `backups`.

- Only the manager who made a copy can read it. Nobody can change or delete one through the app.
- Copies kept: the last of each day for 60 days, then the last of each month. The copy made just before going back to an older one is kept too.
- If two phones use the same login, the app asks which building is right before it saves over the other phone's copy.

## Setting it up

1. Create a project on [supabase.com](https://supabase.com). Choose a region in Europe, the closest to Rwanda with the free plan.
2. **SQL Editor → New query:** paste `migrations/20261215000000_backups.sql` and press **Run**.
3. **Authentication → Users → Add user → Create new user:** the email is `manager@diamondhouse.example` (nothing is ever sent to it). The password is the **licence code**: make it about 16 random capital letters and numbers. Leave **Auto Confirm User** on.
   The manager types only this code in the app. To change it later, set a new password for the same user.
4. **Authentication → Sign In / Providers:** turn off **Allow new users to sign up**.
5. Put the project's address and publishable key in `local.properties`, then build the app:

   ```properties
   supabase.url=https://YOUR-PROJECT.supabase.co
   supabase.key=sb_publishable_...
   ```

The publishable key is made to be inside apps. Never put the **secret** (`service_role`) key or the database password in the app or this repo.

Without those two lines the app still builds and works, with no online backup.
