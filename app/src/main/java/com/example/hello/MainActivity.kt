package com.example.hello

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import org.json.JSONArray

/**
 * The home screen: a PlayStation-style horizontal carousel of your apps over your wallpaper.
 * The tile nearest the middle grows and its name shows big underneath, like the PS4/PS5 menu.
 * The red circle (top right) changes the wallpaper; the violet circle (top left) manages hidden apps.
 */
class MainActivity : Activity() {

    private data class AppEntry(
        val label: String,
        val packageName: String,
        val icon: Drawable
    )

    private val cyan = Color.parseColor("#00E5FF")
    private val violet = Color.parseColor("#7C4DFF")
    private val textMain = Color.parseColor("#EAF0FF")

    private val order = mutableListOf<AppEntry>()
    private val allFound = mutableListOf<AppEntry>()

    private lateinit var bgImage: ImageView
    private lateinit var row: LinearLayout
    private lateinit var scroller: HorizontalScrollView
    private lateinit var focusedLabel: TextView

    private val tileSize get() = dp(110)
    private val tileGap get() = dp(22)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val orderPrefs by lazy { getSharedPreferences("home_order", MODE_PRIVATE) }
    private val hiddenPrefs by lazy { getSharedPreferences("hidden_apps", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bgImage = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }

        focusedLabel = TextView(this).apply {
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(textMain)
            setShadowLayer(16f, 0f, 0f, cyan)
        }

        row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scroller = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row, FrameLayout.LayoutParams(-2, -2))
            setOnScrollChangeListener { _, scrollX, _, _, _ -> updateFocus(scrollX) }
        }

        val wallpaperBtn = circleButton("↻", Color.parseColor("#FF2E55")) {
            showBackground(Wallpapers.nextIndex(this@MainActivity))
        }
        val hiddenBtn = circleButton("⊘", violet) { showHiddenAppsDialog() }
        val corner = dp(52)

        setContentView(FrameLayout(this).apply {
            addView(bgImage, FrameLayout.LayoutParams(-1, -1))
            addView(scroller, FrameLayout.LayoutParams(-1, tileSize + dp(40)).apply {
                gravity = Gravity.CENTER_VERTICAL
            })
            addView(focusedLabel, FrameLayout.LayoutParams(-1, -2).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
                topMargin = tileSize + dp(50)
            })
            addView(hiddenBtn, FrameLayout.LayoutParams(corner, corner).apply {
                gravity = Gravity.TOP or Gravity.START
                topMargin = dp(20); leftMargin = dp(20)
            })
            addView(wallpaperBtn, FrameLayout.LayoutParams(corner, corner).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = dp(20); rightMargin = dp(20)
            })
        })

        showBackground(Wallpapers.currentIndex(this))
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        showBackground(Wallpapers.currentIndex(this))
    }

    private fun circleButton(symbol: String, color: Int, onClick: () -> Unit) = TextView(this).apply {
        text = symbol
        textSize = 22f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        elevation = dp(10).toFloat()
        setOnClickListener { onClick() }
    }

    private fun showBackground(index: Int) {
        val dm = resources.displayMetrics
        bgImage.setImageBitmap(Wallpapers.render(this, index, dm.widthPixels, dm.heightPixels))
    }

    // ---------- loading & persistence ----------

    private fun loadApps() {
        Thread {
            val pm = packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(launcher, 0)
            val seen = HashSet<String>()
            val found = mutableListOf<AppEntry>()
            for (r in resolved) {
                val pkg = r.activityInfo.packageName
                if (!seen.add(pkg) || pkg == packageName) continue
                try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val isUpdatedSystem = (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    if (isSystem && !isUpdatedSystem) continue
                    found.add(AppEntry(r.loadLabel(pm).toString(), pkg, r.loadIcon(pm)))
                } catch (e: PackageManager.NameNotFoundException) { }
            }
            val savedOrder = loadStringList(orderPrefs, "order")
            val byPkg = found.associateBy { it.packageName }
            val ordered = mutableListOf<AppEntry>()
            savedOrder.forEach { pkg -> byPkg[pkg]?.let { ordered.add(it) } }
            val placed = ordered.map { it.packageName }.toHashSet()
            found.filter { it.packageName !in placed }.sortedBy { it.label.lowercase() }.forEach { ordered.add(it) }

            runOnUiThread {
                allFound.clear()
                allFound.addAll(ordered)
                rebuildVisible()
            }
        }.start()
    }

    private fun hiddenPackages(): MutableSet<String> = loadStringList(hiddenPrefs, "hidden").toMutableSet()

    private fun rebuildVisible() {
        val hidden = hiddenPackages()
        order.clear()
        order.addAll(allFound.filter { it.packageName !in hidden })
        buildRow()
    }

    private fun loadStringList(prefs: android.content.SharedPreferences, key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { arr.getString(it) }
    }

    private fun saveOrder() {
        val arr = JSONArray()
        order.forEach { arr.put(it.packageName) }
        orderPrefs.edit().putString("order", arr.toString()).apply()
    }

    private fun saveHidden(hidden: Set<String>) {
        val arr = JSONArray()
        hidden.forEach { arr.put(it) }
        hiddenPrefs.edit().putString("hidden", arr.toString()).apply()
    }

    private fun hideApp(entry: AppEntry) {
        val hidden = hiddenPackages()
        hidden.add(entry.packageName)
        saveHidden(hidden)
        Toast.makeText(this, "Hidden. Tap the ⊘ button top-left to bring it back.", Toast.LENGTH_LONG).show()
        rebuildVisible()
    }

    private fun showHiddenAppsDialog() {
        val hidden = hiddenPackages()
        val entries = allFound.filter { it.packageName in hidden }
        if (entries.isEmpty()) {
            Toast.makeText(this, "No hidden apps", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Hidden apps - tap to unhide")
            .setItems(entries.map { it.label }.toTypedArray()) { _, i ->
                val h = hiddenPackages()
                h.remove(entries[i].packageName)
                saveHidden(h)
                rebuildVisible()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun launch(entry: AppEntry) {
        val intent = packageManager.getLaunchIntentForPackage(entry.packageName)
        if (intent != null) startActivity(intent)
        else Toast.makeText(this, "Can't open ${entry.label}", Toast.LENGTH_SHORT).show()
    }

    // ---------- the carousel ----------

    private fun buildRow() {
        row.removeAllViews()
        val dm = resources.displayMetrics
        val edgeSpace = dm.widthPixels / 2 - tileSize / 2
        row.setPadding(edgeSpace, 0, edgeSpace, 0)

        order.forEachIndexed { index, entry ->
            row.addView(makeTile(entry, index), LinearLayout.LayoutParams(tileSize, tileSize + dp(8)).apply {
                marginEnd = tileGap
            })
        }
        row.post { updateFocus(scroller.scrollX) }
    }

    private fun makeTile(entry: AppEntry, index: Int): View {
        val card = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#331B2038"))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(2), Color.parseColor("#552A3158"))
            }
            clipToPadding = false
            addView(ImageView(this@MainActivity).apply { setImageDrawable(entry.icon) },
                FrameLayout.LayoutParams(dp(68), dp(68)).apply { gravity = Gravity.CENTER })
        }
        val hideBadge = TextView(this).apply {
            text = "×"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#CC000000")) }
            setOnClickListener { hideApp(entry) }
        }

        val tile = FrameLayout(this).apply {
            addView(card, FrameLayout.LayoutParams(tileSize, tileSize))
            addView(hideBadge, FrameLayout.LayoutParams(dp(22), dp(22)).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = -dp(4); rightMargin = -dp(4)
            })
            setOnClickListener { launch(entry) }
            setOnLongClickListener { v ->
                val data = ClipData.newPlainText("position", index.toString())
                v.startDragAndDrop(data, View.DragShadowBuilder(v), index, 0)
                true
            }
            setOnDragListener { _, event ->
                when (event.action) {
                    DragEvent.ACTION_DRAG_STARTED -> true
                    DragEvent.ACTION_DROP -> {
                        val from = event.localState as? Int ?: return@setOnDragListener false
                        if (from != index) {
                            val moved = order.removeAt(from)
                            order.add(index, moved)
                            saveOrder()
                            buildRow()
                        }
                        true
                    }
                    else -> true
                }
            }
        }
        return tile
    }

    /** Scales the tile nearest the screen's centre and shows its name underneath, like the PS menu. */
    private fun updateFocus(scrollX: Int) {
        val dm = resources.displayMetrics
        val center = scrollX + dm.widthPixels / 2
        var bestIndex = -1
        var bestDist = Int.MAX_VALUE
        for (i in 0 until row.childCount) {
            val child = row.getChildAt(i)
            val childCenter = child.left + child.width / 2
            val dist = abs(childCenter - center)
            val scale = (1.25f - dist.toFloat() / dp(260)).coerceIn(0.82f, 1.25f)
            child.scaleX = scale
            child.scaleY = scale
            child.translationY = -(scale - 1f) * tileSize / 2.2f
            if (dist < bestDist) { bestDist = dist; bestIndex = i }
        }
        focusedLabel.text = order.getOrNull(bestIndex)?.label ?: ""
    }
}
