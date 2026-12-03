package com.lumicam.camera.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

class CameraPermissionManager(private val context: Context) {

    fun hasAllPermissions(): Boolean {
        return hasCameraPermission() && hasAudioPermission() && hasStoragePermission()
    }

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasStoragePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getRequiredPermissions(): Array<String> {
        val permissions = mutableListOf<String>()
        
        if (!hasCameraPermission()) permissions.add(Manifest.permission.CAMERA)
        if (!hasAudioPermission()) permissions.add(Manifest.permission.RECORD_AUDIO)
        if (!hasStoragePermission()) permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        
        return permissions.toTypedArray()
    }
}
