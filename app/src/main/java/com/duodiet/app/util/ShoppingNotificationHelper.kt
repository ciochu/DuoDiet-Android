package com.duodiet.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.duodiet.app.MainActivity
import com.duodiet.app.data.model.FamilyShoppingNotification

object ShoppingNotificationHelper {

    private const val CHANNEL_ID = "duodiet_family_shopping"
    private const val CHANNEL_NAME = "Zakupy Rodzinne"
    private const val CHANNEL_DESC = "Powiadomienia o produktach kupionych lub dopisanych przez domowników"
    const val EXTRA_OPEN_SHOPPING = "open_shopping_list"

    fun initNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = CHANNEL_DESC
                enableVibration(true)
                enableLights(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * Pokazuje powiadomienie systemowe o zmianach partnera na wspólnej liście.
     * Kilka zmian z jednej synchronizacji jest łączonych w jedno powiadomienie.
     */
    fun showFamilyNotification(context: Context, events: List<FamilyShoppingNotification>) {
        if (events.isEmpty() || !hasPermission(context)) return
        initNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_SHOPPING, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val (title, text) = describe(events)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVibrate(longArrayOf(0, 250, 150, 250))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            val notifId = (System.currentTimeMillis() % 100000).toInt()
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (e: SecurityException) {
            // Brak uprawnień powiadomień w Android 13+
        }
    }

    fun describe(events: List<FamilyShoppingNotification>): Pair<String, String> {
        val actor = events.map { it.checkedBy }.distinct().joinToString(", ")
        val bought = events.filter { !it.isAdded }
        val added = events.filter { it.isAdded }
        val title = "🛒 Wspólna Lista Zakupów"
        val parts = mutableListOf<String>()
        if (bought.isNotEmpty()) {
            parts += if (bought.size == 1) {
                val n = bought.first()
                "kupił(a): ${n.itemName} (${formatAmount(n.amount)} ${n.unit})"
            } else {
                "kupił(a) ${bought.size} produkty: ${bought.take(4).joinToString { it.itemName }}${if (bought.size > 4) "…" else ""}"
            }
        }
        if (added.isNotEmpty()) {
            parts += if (added.size == 1) {
                "dopisał(a) do listy: ${added.first().itemName}"
            } else {
                "dopisał(a) ${added.size} produkty: ${added.take(4).joinToString { it.itemName }}${if (added.size > 4) "…" else ""}"
            }
        }
        return title to "$actor ${parts.joinToString(" i ")}"
    }

    private fun formatAmount(amount: Double): String =
        if (amount % 1.0 == 0.0) amount.toInt().toString() else amount.toString()
}
