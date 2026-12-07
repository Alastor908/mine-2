package com.example.hello

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {

    private data class AppItem(val label: String, val info: ApplicationInfo) {
        override fun toString() = "$label\n${info.packageName}"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .map { AppItem(pm.getApplicationLabel(it).toString(), it) }
            .sortedBy { it.label.lowercase() }

        val header = TextView(this).apply {
            text = "Tap an app to back up its APK files to Downloads/AppBackups"
            textSize = 16f
            setTextColor(Color.BLACK)
            gravity = Gravity.CENTER
            setPadding(32, 48, 32, 32)
        }
        val list = ListView(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_list_item_1, apps)
            setOnItemClickListener { _, _, pos, _ -> confirmBackup(apps[pos]) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(header)
            addView(list)
        })
    }

    private fun confirmBackup(app: AppItem) {
        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setMessage("Save a backup of this app's APK files to Downloads/AppBackups?")
            .setPositiveButton("Back up") { _, _ -> runBackup(app) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun runBackup(app: AppItem) {
        Toast.makeText(this, "Backing up ${app.label}…", Toast.LENGTH_SHORT).show()
        Thread {
            val msg = try {
                val name = backup(app)
                "Saved Download/AppBackups/$name"
            } catch (e: Exception) {
                "Backup failed: ${e.message}"
            }
            runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
        }.start()
    }

    /** Zips the app's base APK and any split APKs into Downloads/AppBackups. */
    private fun backup(app: AppItem): String {
        val info = app.info
        val files = listOf(info.sourceDir) + (info.splitSourceDirs?.toList() ?: emptyList())
        val safeLabel = app.label.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val name = "${safeLabel}_${info.packageName}.zip"

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/AppBackups")
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("could not create file")
        contentResolver.openOutputStream(uri)!!.use { out ->
            ZipOutputStream(out.buffered()).use { zip ->
                for (path in files) {
                    val f = File(path)
                    zip.putNextEntry(ZipEntry(f.name.takeIf { path != info.sourceDir } ?: "base.apk"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        return name
    }
}
