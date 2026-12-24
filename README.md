# Household Box

Household Box is a native Android application built with Kotlin and Jetpack Compose. It keeps a grocery checklist and a local cooking-gas refill history, with an overview screen for household essentials.

## Open in Android Studio

Open the `Source-Code` folder in Android Studio, allow Gradle sync to finish, then run the `app` configuration on an emulator or Android device.

From PowerShell, you can also build and test with the included Gradle wrapper:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat test
```

### Build an APK

Install JDK 17 and Android SDK Platform 35, then run `.\gradlew.bat assembleDebug` from `Source-Code`. The debug APK is written to `app\build\outputs\apk\debug\app-debug.apk`. Firebase authentication and family sharing are enabled only when the Firebase project's `google-services.json` is configured. For distribution, create a signed APK from Android Studio's **Build > Generate Signed Bundle / APK** workflow; keep the signing keystore and passwords outside source control.

- Application ID: `com.householdbox.app`
- Minimum Android version: Android 7.0 (API 24)
- UI: Jetpack Compose with Material 3, a green/white/light-gray palette, and system/light/dark theme choices
- Layout: scrollable mobile screens with a centered, width-limited dashboard that adapts to larger displays
- Storage: private on-device Room database plus Firebase Auth/Firestore for shared family groceries

The app opens to Firebase email/password sign-in and registration when Firebase is configured. Firebase Authentication handles credentials; passwords are never saved in the local profile or household database. **Continue as guest** remains available and keeps data on the device.

The Home dashboard summarizes grocery products, low-stock counts, and estimated gas remaining. Its on-device prediction engine analyzes recent grocery consumption, grocery expense dates as household shopping history, and gas usage/refill history to estimate future requirements and purchase dates; it does not send data to an AI service. Purchase cadence needs expenses on at least two separate days, and usage-based grocery forecasts need at least three logged days. Missing history or stock data is shown as unavailable rather than replaced with invented estimates. The dashboard charts grocery and gas expenses and offers daily, last-seven-days, and month-to-date totals with category breakdowns and graphical reports, plus a six-month spending trend. Grocery expenses can be recorded in Groceries, and gas purchase costs are recorded with cylinder purchases. In Groceries, users can add, edit, delete, and view products with a category, quantity, unit, purchase date, and expiry date. Categories include rice, wheat, oil, sugar, milk, vegetables, fruits, spices, snacks, and cleaning products, with a horizontal category filter. The smart shopping list suggests products at or below their low-stock threshold; users can add suggestions or any inventory item, edit or remove list entries, and mark items purchased. Users can also record purchase expenses and log each product's daily consumption (including zero) in its listed unit; saving again replaces that product's entry for the same day. The dashboard estimates weekly use, remaining days until stock runs out, and a recommended purchase date aligned to the low-stock threshold and typical household shopping rhythm. These are estimates, and consumption logging does not decrement grocery stock automatically. In Gas, users can record each cylinder purchase date, capacity, estimated daily use, and cost, review cylinder/usage history, and enter a manual level reading. Gas estimates average recorded daily-use rates, or infer rates from previous full-cylinder refill intervals when explicit usage is unavailable; estimated remaining kilograms, days, and expected refill date are shown as predictions. The Settings screen combines profile editing, household information, measurement defaults, appearance, notifications, and account actions. Guests can set a device-local household name; the owner can rename a shared family household. Metric/imperial selection sets the default unit (kg/lb) for newly added grocery products only; existing product units, saved quantities, and gas records are not converted. Theme selection takes effect immediately and is saved on the device. Notification preferences let users enable or disable low-stock, upcoming-purchase, expiry, and gas-refill reminders and customize each reminder's lead time from 1 to 30 days. Android checks enabled reminders daily around 9 AM using an inexact alarm, which may be delayed for battery saving; Android 13 and later require notification permission. Household history, profile, gas, consumption, and expense data remain in the local Room database. Existing JSON data in SharedPreferences is imported into Room once on first launch after this update; notification, household name, unit, and theme preferences remain in SharedPreferences. The local profile stores name, email, and phone. Family member display names and email addresses are stored in the family account; phone numbers and passwords are not shared by the app.

Open **Household history & reports** from Home to review saved grocery purchase dates and expense entries, daily consumption logs, gas refill history, and all recorded household expenses. Weekly (last seven days) and monthly (month to date) charts split spending between groceries and gas. A product's purchase date is the latest date saved on its current inventory record; older shopping transactions are available only when recorded as grocery expenses.

Open **Family sharing** from Home to create a family account or join one using a 12-character invite code. Family members sign in with their own Firebase accounts and see live updates to the same grocery inventory and shopping list, including quantity changes. Creating a family copies the current grocery inventory to Firestore; joining can optionally merge the device's existing grocery items. Only grocery inventory is synced. Consumption, gas, expenses, and profile details remain local to each device. Invite codes expire after 14 days; the family owner can replace a code to invalidate the previous one.

### Configure Firebase

1. Create a Firebase project and register an Android app with application ID `com.householdbox.app`.
2. Enable **Email/Password** in Firebase Authentication and create a Cloud Firestore database.
3. Download the project's `google-services.json` into `app/google-services.json`. This file is ignored by Git and must not be committed.
4. Publish the security rules from `firestore.rules` to the project's Firestore Rules. The rules restrict family data to authenticated members and validate invite-based joining.

Without `google-services.json`, the project can still be opened and built, but account and family sharing actions are unavailable; guest mode continues to use the local Room database.
