package com.example.nexora.engine

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FlashlightController(context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private var torchCameraId: String? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId || torchCameraId == null) {
                _isTorchOn.value = enabled
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchCameraId) {
                _isTorchOn.value = false
            }
        }
    }

    init {
        torchCameraId = findBackFlashCameraId()
        runCatching {
            cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        }
    }

    fun isFlashAvailable(): Boolean = findBackFlashCameraId() != null

    fun setFlashlight(enabled: Boolean): Result<Boolean> {
        val manager = cameraManager
            ?: return Result.failure(IllegalStateException("Camera service is unavailable on this device."))
        val camId = torchCameraId ?: findBackFlashCameraId()?.also { torchCameraId = it }
            ?: return Result.failure(UnsupportedOperationException("No camera flashlight hardware found on this device."))

        return try {
            manager.setTorchMode(camId, enabled)
            _isTorchOn.value = enabled
            Result.success(enabled)
        } catch (e: CameraAccessException) {
            Result.failure(IllegalStateException("Camera flashlight error: ${e.localizedMessage ?: "in use by another app"}"))
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Flashlight access denied by system policy."))
        } catch (e: IllegalArgumentException) {
            Result.failure(IllegalStateException("Flashlight control is unsupported on camera $camId."))
        }
    }

    fun toggle(): Result<Boolean> = setFlashlight(!_isTorchOn.value)

    private fun findBackFlashCameraId(): String? {
        val manager = cameraManager ?: return null
        return runCatching {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
            } ?: manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
}
