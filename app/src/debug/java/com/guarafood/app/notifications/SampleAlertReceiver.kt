package com.guarafood.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Mostra um alerta de exemplo, sem Firebase nem login:
 * adb shell am broadcast -n com.guarafood.app/.notifications.SampleAlertReceiver
 */
class SampleAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        NewOrderAlert("exemplo", ownerId = "", title = "Novo Pedido!", body = "Pedido de exemplo • R$ 45,00 • Entrega")
            .show(context)
}
