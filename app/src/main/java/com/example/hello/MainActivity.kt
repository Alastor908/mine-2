package com.example.hello

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.util.zip.ZipFile
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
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
            text = "Tap an app to back up or browse its files (saved to Downloads/AppBackups)"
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
            addView(fdroidButton())
            addView(list)
        })
    }

    private var pendingApp: AppItem? = null
    private var pendingKind = "data"

    /** Opens F-Droid if it's installed, otherwise the F-Droid website to download it. */
    private fun fdroidButton() = Button(this).apply {
        text = "Open F-Droid"
        setOnClickListener {
            val launch = packageManager.getLaunchIntentForPackage("org.fdroid.fdroid")
            try {
                if (launch != null) startActivity(launch)
                else {
                    toast("F-Droid isn't installed - opening f-droid.org")
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/")))
                }
            } catch (e: Exception) {
                toast("Couldn't open: ${e.message}")
            }
        }
    }

    private fun confirmBackup(app: AppItem) {
        val options = arrayOf(
            "Back up APK (zip)",
            "Browse APK files",
            "Copy Android/data folder",
            "Copy Android/obb folder"
        )
        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> runBackup(app)
                    1 -> browseApk(app)
                    2 -> pickFolder(app, "data")
                    3 -> pickFolder(app, "obb")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** Lists the files inside the APK; tap one to extract it to Downloads. */
    private fun browseApk(app: AppItem) {
        Thread {
            try {
                val zip = ZipFile(app.info.sourceDir)
                val entries = zip.entries().toList().filter { !it.isDirectory }.map { it.name }.sorted()
                zip.close()
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("${app.label} (${entries.size} files)")
                        .setItems(entries.toTypedArray()) { _, i -> extractEntry(app, entries[i]) }
                        .setNegativeButton("Close", null)
                        .show()
                }
            } catch (e: Exception) {
                toast("Could not read APK: ${e.message}")
            }
        }.start()
    }

    private fun extractEntry(app: AppItem, entry: String) {
        Thread {
            try {
                ZipFile(app.info.sourceDir).use { zip ->
                    val e = zip.getEntry(entry)
                    val dir = entry.substringBeforeLast('/', "")
                    val rel = "Download/AppBackups/${app.info.packageName}" + if (dir.isEmpty()) "" else "/$dir"
                    zip.getInputStream(e).use { input -> saveToDownloads(rel, entry.substringAfterLast('/'), input) }
                }
                toast("Saved to Download/AppBackups/${app.info.packageName}")
            } catch (e: Exception) {
                toast("Extract failed: ${e.message}")
            }
        }.start()
    }

    private fun saveToDownloads(relPath: String, name: String, input: java.io.InputStream) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.RELATIVE_PATH, relPath)
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("could not create file")
        contentResolver.openOutputStream(uri)!!.use { input.copyTo(it) }
    }

    /** Asks for access to Android/<kind>/<package>. Android 13+ refuses this for other apps. */
    private fun pickFolder(app: AppItem, kind: String) {
        pendingApp = app
        pendingKind = kind
        val initial = Uri.parse(
            "content://com.android.externalstorage.documents/document/primary%3AAndroid%2F$kind%2F${app.info.packageName}"
        )
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(DocumentsContract.EXTRA_INITIAL_URI, initial)
        try {
            startActivityForResult(intent, 1)
        } catch (e: Exception) {
            toast("Can't open the folder picker: ${e.message}")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val tree = data?.data
        val app = pendingApp
        if (requestCode != 1 || resultCode != RESULT_OK || tree == null || app == null) return
        toast("Copying…")
        Thread {
            try {
                val root = DocumentsContract.getTreeDocumentId(tree)
                val n = copyTree(tree, root, "Download/AppBackups/${app.info.packageName}/${pendingKind}")
                toast("Copied $n files to Download/AppBackups/${app.info.packageName}/${pendingKind}")
            } catch (e: Exception) {
                toast("Copy failed: ${e.message}")
            }
        }.start()
    }

    private fun copyTree(tree: Uri, docId: String, rel: String): Int {
        var count = 0
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val items = mutableListOf<Triple<String, String, String>>()
        contentResolver.query(children, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) items.add(Triple(c.getString(0), c.getString(1), c.getString(2)))
        }
        for ((id, name, mime) in items) {
            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                count += copyTree(tree, id, "$rel/$name")
            } else {
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                contentResolver.openInputStream(uri)?.use { saveToDownloads(rel, name, it) }
                count++
            }
        }
        return count
    }

    private fun toast(msg: String) = runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }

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
