package com.flowtap.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.flowtap.app.R
import com.flowtap.app.data.FlowRepository
import com.flowtap.app.util.SystemIntegration

class FlowTapWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val shortcuts = FlowRepository(context).loadShortcuts().take(4)
        val btnIds = intArrayOf(R.id.widget_btn_1, R.id.widget_btn_2, R.id.widget_btn_3, R.id.widget_btn_4)

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_flowtap)
            for (i in btnIds.indices) {
                val sc = shortcuts.getOrNull(i)
                if (sc != null) {
                    views.setViewVisibility(btnIds[i], View.VISIBLE)
                    views.setTextViewText(btnIds[i], sc.title)
                    val intent = SystemIntegration.buildRunnerIntent(context, sc.id)
                    val pi = PendingIntent.getActivity(
                        context,
                        900 + i,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(btnIds[i], pi)
                } else {
                    views.setViewVisibility(btnIds[i], View.GONE)
                }
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}

class FlowTapSingleWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val shortcuts = FlowRepository(context).loadShortcuts()
        val savedId = SystemIntegration.getSingleWidgetShortcut(context)
        val sc = shortcuts.firstOrNull { it.id == savedId } ?: shortcuts.firstOrNull()

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_flowtap_single)
            if (sc != null) {
                views.setTextViewText(R.id.widget_single_title, sc.title)
                views.setImageViewResource(R.id.widget_single_icon, SystemIntegration.tileIconRes(sc.iconKey))
                val intent = SystemIntegration.buildRunnerIntent(context, sc.id)
                val pi = PendingIntent.getActivity(
                    context,
                    940,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_single_root, pi)
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}

class FlowTap6GridWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val shortcuts = FlowRepository(context).loadShortcuts().take(6)
        val btnIds = intArrayOf(
            R.id.widget_6_btn_1, R.id.widget_6_btn_2,
            R.id.widget_6_btn_3, R.id.widget_6_btn_4,
            R.id.widget_6_btn_5, R.id.widget_6_btn_6
        )

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_flowtap_6grid)
            for (i in btnIds.indices) {
                val sc = shortcuts.getOrNull(i)
                if (sc != null) {
                    views.setViewVisibility(btnIds[i], View.VISIBLE)
                    views.setTextViewText(btnIds[i], sc.title)
                    val intent = SystemIntegration.buildRunnerIntent(context, sc.id)
                    val pi = PendingIntent.getActivity(
                        context,
                        960 + i,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(btnIds[i], pi)
                } else {
                    views.setViewVisibility(btnIds[i], View.GONE)
                }
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
