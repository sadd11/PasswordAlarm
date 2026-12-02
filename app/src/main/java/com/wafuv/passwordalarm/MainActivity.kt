package com.wafuv.passwordalarm

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {
    private lateinit var dpm: DevicePolicyManager
    private lateinit var admin: ComponentName
    private lateinit var switchEnabled: MaterialSwitch
    private lateinit var tvAdmin: TextView
    private lateinit var tvSound: TextView
    private lateinit var tvBattery: TextView
    private lateinit var tvAutostart: TextView
    private lateinit var tvNotif: TextView
    private lateinit var tvAdminPermission: TextView
    private lateinit var btnAdminPermission: MaterialButton

    private val pickAudio = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            AlarmPlayer.setCustomUri(this, uri.toString())
            refresh()
        }
    }

    private val adminLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        AlarmPlayer.setEnabled(this, dpm.isAdminActive(admin))
        refresh()
    }

    private val notifLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    private val adminPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }

    private fun flags() = getSharedPreferences("alarm", Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        admin = ComponentName(this, AdminReceiver::class.java)
        switchEnabled = findViewById(R.id.switchEnabled)
        tvAdmin = findViewById(R.id.tvAdmin)
        tvSound = findViewById(R.id.tvSound)
        tvBattery = findViewById(R.id.tvBattery)
        tvAutostart = findViewById(R.id.tvAutostart)
        tvNotif = findViewById(R.id.tvNotif)
        tvAdminPermission = findViewById(R.id.tvAdminPermission)
        btnAdminPermission = findViewById(R.id.btnAdminPermission)
        btnAdminPermission.setOnClickListener {
            adminPermissionLauncher.launch(deviceAdminIntent())
        }
        findViewById<MaterialButton>(R.id.btnSettings).setOnClickListener {
            showLanguageSettings()
        }

        findViewById<MaterialButton>(R.id.btnPick).setOnClickListener { pickAudio.launch(arrayOf("audio/*")) }
        findViewById<MaterialButton>(R.id.btnDefault).setOnClickListener {
            AlarmPlayer.setCustomUri(this, null)
            refresh()
        }
        findViewById<MaterialButton>(R.id.btnTest).setOnClickListener { AlarmPlayer.start(this, force = true) }
        findViewById<MaterialButton>(R.id.btnStop).setOnClickListener { AlarmPlayer.stop(this) }

        findViewById<MaterialButton>(R.id.btnBattery).setOnClickListener { requestBatteryExemption() }
        findViewById<MaterialButton>(R.id.btnAutostart).setOnClickListener { openAutostartSettings() }
        findViewById<MaterialButton>(R.id.btnNotif).setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        refresh()
    }

    private fun showLanguageSettings() {
        val languageTags = listOf("en", "ru")
        val current = resources.configuration.locales[0].language
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.language)
            .setSingleChoiceItems(R.array.app_languages, languageTags.indexOf(current)) { dialog, index ->
                dialog.dismiss()
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageTags[index]))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun batteryOk(): Boolean =
        (getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)

    private fun notifOk(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun requestBatteryExemption() {
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
            )
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun openAutostartSettings() {
        val targets = listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
        )
        var opened = false
        for ((pkg, cls) in targets) {
            try {
                startActivity(Intent().setComponent(ComponentName(pkg, cls)))
                opened = true
                break
            } catch (_: Exception) {}
        }
        if (!opened) {
            // Fallback: open the app settings page to look for an autostart option.
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }
        flags().edit().putBoolean("autostart_opened", true).apply()
    }

    private fun refresh() {
        val active = dpm.isAdminActive(admin)
        if (!active) AlarmPlayer.setEnabled(this, false)
        val enabled = active && AlarmPlayer.isEnabled(this)

        switchEnabled.setOnCheckedChangeListener(null)
        switchEnabled.isChecked = enabled
        switchEnabled.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                if (dpm.isAdminActive(admin)) {
                    AlarmPlayer.setEnabled(this, true)
                    KeepAliveService.start(this)
                } else {
                    adminLauncher.launch(deviceAdminIntent())
                }
            } else {
                AlarmPlayer.setEnabled(this, false)
                KeepAliveService.stop(this)
            }
        }
        if (enabled) KeepAliveService.start(this) else KeepAliveService.stop(this)

        tvAdmin.setText(if (active) R.string.device_admin_granted else R.string.device_admin_needed)
        tvAdminPermission.setText(if (active) R.string.device_admin_granted else R.string.not_set_up)
        btnAdminPermission.isEnabled = !active
        tvBattery.setText(if (batteryOk()) R.string.battery_ready else R.string.not_set_up)
        tvNotif.setText(if (notifOk()) R.string.ready else R.string.notifications_needed)
        val autostartOpened = flags().getBoolean("autostart_opened", false)
        tvAutostart.setText(if (autostartOpened) R.string.autostart_opened else R.string.not_set_up)

        val custom = AlarmPlayer.customUri(this)
        tvSound.text = if (custom == null) getString(R.string.built_in_siren)
        else getString(R.string.custom_audio, displayName(Uri.parse(custom)))
    }

    private fun deviceAdminIntent() = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.device_admin_explanation))

    private fun displayName(uri: Uri): String = try {
        contentResolver.query(uri, null, null, null, null)?.use {
            val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (it.moveToFirst() && idx >= 0) it.getString(idx) else null
        } ?: uri.lastPathSegment.orEmpty()
    } catch (_: Exception) { uri.lastPathSegment.orEmpty() }
}
