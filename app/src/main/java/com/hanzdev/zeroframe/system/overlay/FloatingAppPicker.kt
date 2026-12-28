package com.hanzdev.zeroframe.system

import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.hanzdev.zeroframe.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private var appPickerView: View? = null

private class PickerApp(val packageName: String, val label: String, val icon: Drawable)

internal fun FloatingBoosterService.dismissAppPicker() {
    appPickerView?.let { runCatching { windowManager.removeView(it) } }
    appPickerView = null
}

internal fun FloatingBoosterService.showAppPicker() {
    serviceScope.launch {
        val apps = withContext(Dispatchers.IO) {
            val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(query, 0)
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName != packageName }
                .map {
                    PickerApp(
                        it.activityInfo.packageName,
                        it.loadLabel(packageManager).toString(),
                        it.loadIcon(packageManager)
                    )
                }
                .sortedBy { it.label.lowercase() }
        }
        dismissAppPicker()

        val themed = ContextThemeWrapper(this@showAppPicker, android.R.style.Theme_Material_NoActionBar)

        val title = TextView(themed).apply {
            text = getString(R.string.overlay_pick_app_title)
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(dp(16), dp(14), dp(16), dp(10))
        }

        val list = ListView(themed).apply {
            adapter = object : BaseAdapter() {
                override fun getCount() = apps.size
                override fun getItem(position: Int) = apps[position]
                override fun getItemId(position: Int) = position.toLong()
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val row = convertView as? TextView ?: TextView(themed).apply {
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        gravity = Gravity.CENTER_VERTICAL
                        compoundDrawablePadding = dp(12)
                        setPadding(dp(16), dp(8), dp(16), dp(8))
                    }
                    val app = apps[position]
                    app.icon.setBounds(0, 0, dp(32), dp(32))
                    row.text = app.label
                    row.setCompoundDrawables(app.icon, null, null, null)
                    return row
                }
            }
            setOnItemClickListener { _, _, position, _ ->
                dismissAppPicker()
                boostEngine.launchAppInFloatingOrQuickSwitch(apps[position].packageName, true)
            }
        }

        val metrics = resources.displayMetrics
        val card = LinearLayout(themed).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F20E1218"))
                cornerRadius = dp(18).toFloat()
            }
            addView(title)
            addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }

        val scrim = FrameLayout(themed).apply {
            setBackgroundColor(Color.argb(90, 0, 0, 0))
            setOnClickListener { dismissAppPicker() }
            addView(
                card,
                FrameLayout.LayoutParams(
                    minOf(dp(300), (metrics.widthPixels * 0.85f).toInt()),
                    (metrics.heightPixels * 0.75f).toInt(),
                    Gravity.CENTER
                )
            )
        }

        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        runCatching {
            windowManager.addView(scrim, params)
            appPickerView = scrim
        }
    }
}
