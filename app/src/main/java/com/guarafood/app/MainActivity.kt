package com.guarafood.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.guarafood.app.notifications.NewOrderAlert
import com.guarafood.app.ui.navigation.GuaraFoodApp
import com.guarafood.app.ui.theme.GuaraFoodTheme

class MainActivity : ComponentActivity() {
    /** Verdadeiro depois de um toque no alerta de pedido novo, até o painel abrir. */
    private var isMerchantPanelRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // O tema é sempre claro, então os ícones do sistema precisam ser sempre escuros.
        val lightBars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = lightBars, navigationBarStyle = lightBars)
        if (savedInstanceState == null) checkMerchantPanelRequest(intent)
        setContent {
            GuaraFoodTheme {
                GuaraFoodApp(isMerchantPanelRequested, onMerchantPanelOpened = { isMerchantPanelRequested = false })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        checkMerchantPanelRequest(intent)
    }

    private fun checkMerchantPanelRequest(intent: Intent) {
        if (intent.action == NewOrderAlert.ACTION_OPEN_MERCHANT_PANEL) isMerchantPanelRequested = true
    }
}
