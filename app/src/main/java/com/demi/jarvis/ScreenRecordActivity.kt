package com.demi.jarvis

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle

/** Pantalla transparente: pide a Android el permiso para grabar la pantalla (es obligatorio y lo tenés que aceptar vos). */
class ScreenRecordActivity : Activity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val mpm = getSystemService(MediaProjectionManager::class.java)
        startActivityForResult(mpm.createScreenCaptureIntent(), 1)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (res == RESULT_OK && data != null) {
            startForegroundService(Intent(this, RecorderService::class.java).putExtra("code", res).putExtra("data", data))
        }
        finish()
    }
}
