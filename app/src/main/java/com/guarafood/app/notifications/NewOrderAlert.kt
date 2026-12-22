package com.guarafood.app.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.guarafood.app.MainActivity
import com.guarafood.app.R

/** Alerta de pedido novo, montado pela função notifyNewOrder. */
data class NewOrderAlert(val orderId: String, val ownerId: String, val title: String, val body: String) {

    /** O mesmo pedido avisado duas vezes ocupa uma notificação só. */
    fun show(context: Context) {
        createChannel(context)
        // Até o Android 12 esta permissão não existe e já nasce concedida.
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!canNotify) return

        val openPanel = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN_MERCHANT_PANEL)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Do Android 16 em diante, o sistema já mostra o ícone colorido do app ao lado do texto.
        val logo = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) {
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher)?.toBitmap()
        } else {
            null
        }
        val notification = NotificationCompat.Builder(context, context.getString(R.string.new_orders_channel_id))
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(logo)
            .setColor(ContextCompat.getColor(context, R.color.logo_red))
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(openPanel)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(orderId, NOTIFICATION_ID, notification)
    }

    companion object {
        const val ACTION_OPEN_MERCHANT_PANEL = "com.guarafood.app.OPEN_MERCHANT_PANEL"
        private const val NOTIFICATION_ID = 1

        /** Pode ser chamado várias vezes: o Android ignora um canal que já existe. */
        fun createChannel(context: Context) {
            val channelId = context.getString(R.string.new_orders_channel_id)
            NotificationManagerCompat.from(context).createNotificationChannel(
                NotificationChannelCompat.Builder(channelId, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName("Novos pedidos")
                    .setDescription("Avisa o lojista assim que um pedido chega.")
                    .setVibrationEnabled(true)
                    .build(),
            )
        }

        /** Nulo para mensagens de outro tipo ou incompletas. */
        fun from(data: Map<String, String>): NewOrderAlert? {
            if (data["type"] != "NEW_ORDER") return null
            return NewOrderAlert(
                orderId = data["orderId"] ?: return null,
                ownerId = data["ownerId"] ?: return null,
                title = data["title"] ?: return null,
                body = data["body"].orEmpty(),
            )
        }
    }
}
