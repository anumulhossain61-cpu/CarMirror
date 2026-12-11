package com.example.carmirror

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CarAutoConnectReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == BluetoothDevice.ACTION_ACL_CONNECTED) {
            val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            val deviceName = try { device?.name ?: "" } catch (e: SecurityException) { "" }

            if (deviceName.contains("TOYOTA", ignoreCase = true) ||
                deviceName.contains("CAR MULTIMEDIA", ignoreCase = true)) {
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("AUTO_TRIGGER", true)
                }
                context.startActivity(launchIntent)
            }
        }
    }
}
