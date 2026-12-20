package com.jianzhang.app

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.widget.RemoteViews
import androidx.core.net.toUri

class StudioWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.studio_widget)
        listOf(R.id.widget_record to "quick_expense", R.id.widget_smart to "smart",
            R.id.widget_ledger to "ledger", R.id.widget_plan to "studio",
            R.id.widget_wallet to "wallet",R.id.widget_stats to "stats",
            R.id.widget_budget to "budget",R.id.widget_report to "report").forEach { (id,target) ->
            val intent = Intent(context, MainActivity::class.java).apply {
                data = (context.getString(R.string.open_scheme) + "://open?target=$target").toUri()
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            views.setOnClickPendingIntent(id, PendingIntent.getActivity(context,id,intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        manager.updateAppWidget(ids, views)
    }
}
