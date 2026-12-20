package com.example.hello

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray

/** The home screen: your apps in a grid over your wallpaper, like a launcher. */
class MainActivity : Activity() {

    private data class AppEntry(
        val label: String,
        val packageName: String,
        val icon: Drawable
    )

    private val textMain = Color.parseColor("#EAF0FF")

    private val order = mutableListOf<AppEntry>()
    private lateinit var adapter: Adapter
    private lateinit var bgImage: ImageView
    private lateinit var grid: GridView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val orderPrefs by lazy { getSharedPreferences("home_order", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bgImage = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }

        adapter = Adapter()
        val tileAdapter = adapter
        grid = GridView(this).apply {
            setAdapter(tileAdapter)
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(92)
            horizontalSpacing = dp(16)
            verticalSpacing = dp(20)
            stretchMode = GridView.STRETCH_SPACING
            clipToPadding = false
            setPadding(dp(16), dp(16), dp(16), dp(16))
            onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ -> launch(order[position]) }
            setOnItemLongClickListener { _, view, position, _ ->
                val data = ClipData.newPlainText("position", position.toString())
                view.startDragAndDrop(data, View.DragShadowBuilder(view), position, 0)
                true
            }
            setOnDragListener { _, event ->
                when (event.action) {
                    DragEvent.ACTION_DRAG_STARTED -> true
                    DragEvent.ACTION_DROP -> {
                        val from = event.localState as? Int ?: return@setOnDragListener false
                        val to = pointToPosition(event.x.toInt(), event.y.toInt())
                        if (to != AdapterView.INVALID_POSITION && to != from) {
                            val moved = order.removeAt(from)
                            order.add(to, moved)
                            saveOrder()
                            tileAdapter.notifyDataSetChanged()
                        }
                        true
                    }
                    else -> true
                }
            }
        }

        val changeWallpaperBtn = TextView(this).apply {
            text = "↻"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF2E55"))
            }
            elevation = dp(10).toFloat()
            setOnClickListener { showBackground(Wallpapers.nextIndex(this@MainActivity)) }
        }
        val cornerSize = dp(52)

        setContentView(FrameLayout(this).apply {
            addView(bgImage, FrameLayout.LayoutParams(-1, -1))
            addView(grid, FrameLayout.LayoutParams(-1, -1))
            addView(changeWallpaperBtn, FrameLayout.LayoutParams(cornerSize, cornerSize).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = dp(20)
                rightMargin = dp(20)
            })
        })

        showBackground(Wallpapers.currentIndex(this))
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        showBackground(Wallpapers.currentIndex(this))
    }

    private fun showBackground(index: Int) {
        val dm = resources.displayMetrics
        bgImage.setImageBitmap(Wallpapers.render(this, index, dm.widthPixels, dm.heightPixels))
    }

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
            val savedOrder = loadSavedOrder()
            val byPkg = found.associateBy { it.packageName }
            val ordered = mutableListOf<AppEntry>()
            savedOrder.forEach { pkg -> byPkg[pkg]?.let { ordered.add(it) } }
            val placed = ordered.map { it.packageName }.toHashSet()
            found.filter { it.packageName !in placed }.sortedBy { it.label.lowercase() }.forEach { ordered.add(it) }

            runOnUiThread {
                order.clear()
                order.addAll(ordered)
                adapter.notifyDataSetChanged()
            }
        }.start()
    }

    private fun loadSavedOrder(): List<String> {
        val raw = orderPrefs.getString("order", null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { arr.getString(it) }
    }

    private fun saveOrder() {
        val arr = JSONArray()
        order.forEach { arr.put(it.packageName) }
        orderPrefs.edit().putString("order", arr.toString()).apply()
    }

    private fun launch(entry: AppEntry) {
        val intent = packageManager.getLaunchIntentForPackage(entry.packageName)
        if (intent != null) startActivity(intent)
        else Toast.makeText(this, "Can't open ${entry.label}", Toast.LENGTH_SHORT).show()
    }

    private inner class Adapter : BaseAdapter() {
        override fun getCount() = order.size
        override fun getItem(position: Int) = order[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val entry = order[position]
            val icon = ImageView(this@MainActivity).apply { setImageDrawable(entry.icon) }
            val label = TextView(this@MainActivity).apply {
                text = entry.label
                textSize = 12f
                setTextColor(textMain)
                gravity = Gravity.CENTER
                maxLines = 2
                setPadding(0, dp(6), 0, 0)
                setShadowLayer(6f, 0f, 1f, Color.parseColor("#CC000000"))
            }
            return LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(4), dp(4), dp(4), dp(4))
                addView(icon, LinearLayout.LayoutParams(dp(56), dp(56)))
                addView(label, LinearLayout.LayoutParams(-1, -2))
            }
        }
    }
}
