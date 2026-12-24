package com.wcorex.kiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Cihaz açılınca kiosku başlatır (uygulama "Ana ekran" seçilmemiş olsa da). */
class AcilisAlici : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val i = Intent(context, KioskActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { context.startActivity(i) } catch (_: Exception) { }
    }
}
