package com.example.hello

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** A game-library-style grid of the apps installed on the phone. Tap a tile to launch it. */
class LibraryActivity : Activity() {

    private data class AppEntry(
        val label: String,
        val packageName: String,
        val icon: Drawable,
        val installed: Long,
        val updated: Long
    )

    private enum class Sort(val label: String) {
        NAME("Name A-Z"),
        RECENT_INSTALL("Recently installed"),
        RECENT_UPDATE("Recently updated")
    }

    private val violet = Color.parseColor("#7C4DFF")
    private val cyan = Color.parseColor("#00E5FF")
    private val card = Color.parseColor("#1B2038")
    private val textMain = Color.parseColor("#EAF0FF")
    private val textDim = Color.parseColor("#8A94B8")

    private var all: List<AppEntry> = emptyList()
    private var sort = Sort.NAME
    private var query = ""
    private lateinit var adapter: Adapter
    private lateinit var grid: GridView
    private lateinit var countLabel: TextView
    private lateinit var sortButton: Button

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()

        val back = TextView(this).apply {
            text = "‹"
            textSize = 34f
            setTextColor(cyan)
            setPadding(0, 0, dp(12), dp(4))
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = "LIBRARY"
            textSize = 26f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            letterSpacing = 0.12f
            setTextColor(cyan)
            setShadowLayer(20f, 0f, 0f, cyan)
        }
        countLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(textDim)
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(countLabel)
        }

        sortButton = Button(this).apply {
            text = sort.label
            isAllCaps = false
            textSize = 13f
            setTextColor(textMain)
            background = rounded(Color.parseColor("#262D4D"), 12, violet)
            minWidth = 0; minimumWidth = 0
            setOnClickListener { showSortMenu() }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(back)
            addView(titleCol, LinearLayout.LayoutParams(0, -2, 1f))
            addView(sortButton, LinearLayout.LayoutParams(-2, dp(40)))
        }

        val search = EditText(this).apply {
            hint = "Search your apps…"
            setHintTextColor(textDim)
            setTextColor(textMain)
            textSize = 15f
            background = rounded(card, 14, Color.parseColor("#2A3158"))
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setSingleLine()
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { query = s.toString(); applyFilter() }
            })
        }

        adapter = Adapter()
        val tileAdapter = adapter
        grid = GridView(this).apply {
            setAdapter(tileAdapter)
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(92)
            horizontalSpacing = dp(10)
            verticalSpacing = dp(14)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            clipToPadding = false
            onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ -> launch(tileAdapter.shown[position]) }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(dp(16), dp(16), dp(16), dp(8))
            addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            addView(search, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        })

        loadApps()
    }

    private fun loadApps() {
        Toast.makeText(this, "Loading your apps…", Toast.LENGTH_SHORT).show()
        Thread {
            val pm = packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(launcher, 0)
            val seen = HashSet<String>()
            val entries = mutableListOf<AppEntry>()
            for (r in resolved) {
                val pkg = r.activityInfo.packageName
                if (!seen.add(pkg)) continue
                if (pkg == packageName) continue // don't list ourselves
                try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val isUpdatedSystem = (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    if (isSystem && !isUpdatedSystem) continue // skip built-in system apps, keep the rest
                    val pkgInfo = pm.getPackageInfo(pkg, 0)
                    entries.add(AppEntry(
                        label = r.loadLabel(pm).toString(),
                        packageName = pkg,
                        icon = r.loadIcon(pm),
                        installed = pkgInfo.firstInstallTime,
                        updated = pkgInfo.lastUpdateTime
                    ))
                } catch (e: PackageManager.NameNotFoundException) { }
            }
            all = entries
            runOnUiThread { applyFilter() }
        }.start()
    }

    private fun applyFilter() {
        val filtered = all.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
        val sorted = when (sort) {
            Sort.NAME -> filtered.sortedBy { it.label.lowercase() }
            Sort.RECENT_INSTALL -> filtered.sortedByDescending { it.installed }
            Sort.RECENT_UPDATE -> filtered.sortedByDescending { it.updated }
        }
        adapter.shown = sorted
        adapter.notifyDataSetChanged()
        countLabel.text = "${sorted.size} of ${all.size} apps"
    }

    private fun showSortMenu() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Sort by")
            .setItems(Sort.values().map { it.label }.toTypedArray()) { _, i ->
                sort = Sort.values()[i]
                sortButton.text = sort.label
                applyFilter()
            }
            .show()
    }

    private fun launch(entry: AppEntry) {
        val intent = packageManager.getLaunchIntentForPackage(entry.packageName)
        if (intent != null) startActivity(intent)
        else Toast.makeText(this, "Can't open ${entry.label}", Toast.LENGTH_SHORT).show()
    }

    private inner class Adapter : BaseAdapter() {
        var shown: List<AppEntry> = emptyList()
        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val entry = shown[position]
            val icon = ImageView(this@LibraryActivity).apply { setImageDrawable(entry.icon) }
            val label = TextView(this@LibraryActivity).apply {
                text = entry.label
                textSize = 12f
                setTextColor(textMain)
                gravity = Gravity.CENTER
                maxLines = 2
                setPadding(0, dp(6), 0, 0)
            }
            return LinearLayout(this@LibraryActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = rounded(card, 16, Color.parseColor("#2A3158"))
                setPadding(dp(10), dp(12), dp(10), dp(10))
                addView(icon, LinearLayout.LayoutParams(dp(56), dp(56)))
                addView(label, LinearLayout.LayoutParams(-1, -2))
            }
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enableImmersiveMode()
    }
}
