package com.demi.jarvis

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import java.io.File

/** Actividad transparente: saca una foto con la cámara trasera sin mostrar nada y se cierra. */
class CameraCaptureActivity : ComponentActivity() {
    private var done = false

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            deliver(null)
            return
        }
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = try {
                future.get()
            } catch (e: Exception) {
                deliver(null)
                return@addListener
            }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, capture)
            } catch (e: Exception) {
                deliver(null)
                return@addListener
            }
            // Pequeña espera para que la cámara ajuste exposición y enfoque
            Handler(Looper.getMainLooper()).postDelayed({
                val file = File(cacheDir, "look.jpg")
                capture.takePicture(
                    ImageCapture.OutputFileOptions.Builder(file).build(),
                    ContextCompat.getMainExecutor(this),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                            deliver(file.absolutePath)
                        }

                        override fun onError(e: ImageCaptureException) {
                            deliver(null)
                        }
                    }
                )
            }, 1200)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun deliver(path: String?) {
        if (done) return
        done = true
        JarvisService.instance?.onPhotoTaken(path)
        finish()
        overridePendingTransition(0, 0)
    }
}
