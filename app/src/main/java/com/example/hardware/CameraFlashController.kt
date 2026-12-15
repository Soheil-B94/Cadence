package com.example.hardware

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.example.model.AccentLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

interface BeatFlashOutput {
    val isFlashAvailable: Boolean
    fun pulse(accentLevel: AccentLevel, bpm: Int)
    fun turnOff()
    fun release()
}

class CameraTorchFlashController(
    context: Context
) : BeatFlashOutput {

    private val cameraManager: CameraManager? =
        context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val torchCameraId: String? by lazy { resolveTorchCameraId() }

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "CadenceTorchThread").apply { isDaemon = true }
    }
    private val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
    private var activePulseJob: Job? = null

    override val isFlashAvailable: Boolean
        get() = torchCameraId != null

    override fun pulse(accentLevel: AccentLevel, bpm: Int) {
        if (accentLevel == AccentLevel.MUTED) return
        val id = torchCameraId ?: return
        val manager = cameraManager ?: return

        val beatPeriodMs = 60_000L / bpm.coerceAtLeast(30)
        val basePulseMs = if (accentLevel == AccentLevel.ACCENT) 42L else 24L
        val pulseDurationMs = minOf(basePulseMs, (beatPeriodMs * 0.35).toLong()).coerceAtLeast(16L)

        activePulseJob?.cancel()
        activePulseJob = scope.launch {
            try {
                manager.setTorchMode(id, true)
                delay(pulseDurationMs)
            } catch (_: Throwable) {
                // Ignore if camera device is busy or unavailable
            } finally {
                try {
                    manager.setTorchMode(id, false)
                } catch (_: Throwable) {
                }
            }
        }
    }

    override fun turnOff() {
        activePulseJob?.cancel()
        activePulseJob = null
        val id = torchCameraId ?: return
        val manager = cameraManager ?: return
        scope.launch {
            try {
                manager.setTorchMode(id, false)
            } catch (_: Throwable) {
            }
        }
    }

    override fun release() {
        activePulseJob?.cancel()
        activePulseJob = null
        val id = torchCameraId
        val manager = cameraManager
        if (id != null && manager != null) {
            try {
                manager.setTorchMode(id, false)
            } catch (_: Throwable) {
            }
        }
        scope.cancel()
        executor.shutdown()
    }

    private fun resolveTorchCameraId(): String? {
        val manager = cameraManager ?: return null
        return try {
            val ids = manager.cameraIdList
            // Prefer rear-facing camera with flash unit
            val backFlashId = ids.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            }
            backFlashId ?: ids.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Throwable) {
            null
        }
    }
}
