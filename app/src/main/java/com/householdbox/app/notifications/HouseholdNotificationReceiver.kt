package com.householdbox.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.householdbox.app.MainActivity
import com.householdbox.app.data.HouseholdRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "HouseholdReminders"

class HouseholdNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (
            intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            HouseholdNotificationScheduler.scheduleNextCheck(context)
            return
        }

        HouseholdNotificationScheduler.scheduleNextCheck(context)
        HouseholdNotificationScheduler.createNotificationChannel(context)

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationsAllowed(context, notificationManager)) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = HouseholdRepository(context)
                repository.migrateLegacyData()
                val preferences = repository.loadNotificationPreferences()
                val reminders = planHouseholdReminders(
                    groceries = repository.loadGroceries(),
                    consumptions = repository.loadGroceryConsumptions(),
                    groceryExpenses = repository.loadGroceryExpenses(),
                    gasRefills = repository.loadGasRefills(),
                    gasLevelPercent = repository.loadGasLevelPercent(),
                    gasLevelUpdatedAtMillis = repository.loadGasLevelUpdatedAtMillis(),
                    preferences = preferences,
                    nowMillis = System.currentTimeMillis(),
                )
                val activeReminderIds = reminders.map { it.category.notificationId }.toSet()
                ReminderCategory.values()
                    .filterNot { it.notificationId in activeReminderIds }
                    .forEach { notificationManager.cancel(it.notificationId) }
                reminders.forEach { reminder ->
                    val contentIntent = PendingIntent.getActivity(
                        context,
                        reminder.category.notificationId,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Notification.Builder(context, HouseholdNotificationScheduler.CHANNEL_ID)
                    } else {
                        Notification.Builder(context).setPriority(Notification.PRIORITY_DEFAULT)
                    }
                    notificationManager.notify(
                        reminder.category.notificationId,
                        builder
                            .setSmallIcon(android.R.drawable.ic_dialog_info)
                            .setContentTitle(reminder.title)
                            .setContentText(reminder.message)
                            .setStyle(Notification.BigTextStyle().bigText(reminder.message))
                            .setCategory(Notification.CATEGORY_REMINDER)
                            .setContentIntent(contentIntent)
                            .setAutoCancel(true)
                            .setOnlyAlertOnce(true)
                            .build(),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e(TAG, "Could not evaluate household reminders.", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun notificationsAllowed(
        context: Context,
        notificationManager: NotificationManager,
    ): Boolean =
        notificationManager.areNotificationsEnabled() &&
            (
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                )
}

object HouseholdNotificationScheduler {
    const val CHANNEL_ID = "household_reminders"
    private const val CHANNEL_NAME = "Household reminders"
    private const val REQUEST_CODE = 10
    private const val CHECK_HOUR = 9

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Low stock, grocery purchase, expiry, and gas refill reminders"
        }
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    fun scheduleNextCheck(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = dailyCheckPendingIntent(context)
        val preferences = HouseholdRepository(context).loadNotificationPreferences()
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!preferences.lowStockEnabled) {
            notificationManager.cancel(ReminderCategory.LowStock.notificationId)
        }
        if (!preferences.upcomingPurchaseEnabled) {
            notificationManager.cancel(ReminderCategory.UpcomingPurchase.notificationId)
        }
        if (!preferences.expiryEnabled) {
            notificationManager.cancel(ReminderCategory.Expiry.notificationId)
        }
        if (!preferences.gasRefillEnabled) {
            notificationManager.cancel(ReminderCategory.GasRefill.notificationId)
        }
        if (!preferences.hasEnabledReminders) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val nowMillis = System.currentTimeMillis()
        val nextCheck = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(java.util.Calendar.HOUR_OF_DAY, CHECK_HOUR)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) add(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            nextCheck.timeInMillis,
            pendingIntent,
        )
    }

    private fun dailyCheckPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, HouseholdNotificationReceiver::class.java).setAction(ACTION_DAILY_CHECK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private const val ACTION_DAILY_CHECK = "com.householdbox.app.ACTION_DAILY_NOTIFICATION_CHECK"
}
