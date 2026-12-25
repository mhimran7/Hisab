package com.hisabnest.app.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import com.hisabnest.app.MainActivity
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.di.WidgetEntryPoint
import com.hisabnest.app.domain.WidgetMath
import com.hisabnest.app.notifications.Notifier
import com.hisabnest.app.ui.common.display
import dagger.hilt.android.EntryPointAccessors
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Home-screen widgets (kit 5.20). Glance is not in the pinned catalog,
 * so these are classic RemoteViews providers with no new dependency.
 *
 * Balance widget: total balance (or one chosen wallet) + spent today,
 * tap opens Home. Quick add widget: logo + balance chip header over
 * Expense/Income/Transfer pill buttons (icon + label) that deep-link
 * into the record editor pre-set. Both use a premium glass look
 * (layered gradient + sheen; RemoteViews has no backdrop blur),
 * light/dark from the widget theme setting, and a compact layout
 * when the placed size is small. Both respect the app lock (the
 * activity shows the lock first) and the hide-balance setting.
 */
class BalanceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUpdater.updateBalanceWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        WidgetUpdater.updateBalanceWidgets(
            context, appWidgetManager, intArrayOf(appWidgetId)
        )
    }
}

class QuickAddWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUpdater.updateQuickAddWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        WidgetUpdater.updateQuickAddWidgets(
            context, appWidgetManager, intArrayOf(appWidgetId)
        )
    }
}

object WidgetUpdater {

    /** Refresh every placed widget; safe to call when none are placed. */
    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val balanceIds = manager.getAppWidgetIds(
            ComponentName(context, BalanceWidgetProvider::class.java)
        )
        if (balanceIds.isNotEmpty()) {
            updateBalanceWidgets(context, manager, balanceIds)
        }
        val quickIds = manager.getAppWidgetIds(
            ComponentName(context, QuickAddWidgetProvider::class.java)
        )
        if (quickIds.isNotEmpty()) {
            updateQuickAddWidgets(context, manager, quickIds)
        }
    }

    fun updateBalanceWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val data = runCatching { loadWidgetData(appContext) }
                .getOrElse { fallbackData(appContext) }
            appWidgetIds.forEach { id ->
                val compact = isCompact(
                    manager.getAppWidgetOptions(id),
                    minWidth = 200,
                    minHeight = 110
                )
                manager.updateAppWidget(
                    id, buildBalanceViews(appContext, data, compact)
                )
            }
        }
    }

    fun updateQuickAddWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val data = runCatching { loadWidgetData(appContext) }
                .getOrElse { fallbackData(appContext) }
            appWidgetIds.forEach { id ->
                val compact = isCompact(
                    manager.getAppWidgetOptions(id),
                    minWidth = 230,
                    minHeight = 125
                )
                manager.updateAppWidget(
                    id, buildQuickAddViews(appContext, data, compact)
                )
            }
        }
    }

    /** True when the placed size is too small for the regular layout. */
    private fun isCompact(
        options: Bundle,
        minWidth: Int,
        minHeight: Int
    ): Boolean {
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        return (width in 1 until minWidth) || (height in 1 until minHeight)
    }

    private data class WidgetData(
        val dark: Boolean,
        val title: String,
        val balanceText: String,
        val todayText: String
    )

    private fun fallbackData(context: Context): WidgetData = WidgetData(
        dark = isDark(context, "SYSTEM"),
        title = context.getString(R.string.total_balance),
        balanceText = "—",
        todayText = context.getString(R.string.today_spent)
    )

    private suspend fun loadWidgetData(context: Context): WidgetData {
        val entryPoint = EntryPointAccessors.fromApplication(
            context, WidgetEntryPoint::class.java
        )
        val settings = entryPoint.settingsStore().settings.first()
        val database = entryPoint.database()
        val wallets = database.walletDao().observeWalletsWithBalance().first()

        val chosen = wallets.firstOrNull { it.wallet.id == settings.widgetWalletId }
        val currency: String
        val totalMinor: Long
        val title: String
        if (chosen != null) {
            currency = chosen.wallet.currency
            totalMinor = chosen.balanceMinor
            title = chosen.wallet.name
        } else {
            val slices = wallets.map {
                WidgetMath.WalletSlice(
                    currency = it.wallet.currency,
                    balanceMinor = it.balanceMinor,
                    includeInTotal = it.wallet.includeInTotal,
                    hidden = it.wallet.hidden || it.wallet.archived
                )
            }
            currency = WidgetMath.widgetCurrency(slices, settings.mainCurrency)
            totalMinor = WidgetMath.totalBalanceMinor(slices, currency)
            title = context.getString(R.string.total_balance)
        }

        val dayCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = dayCalendar.timeInMillis
        // Calendar arithmetic keeps DST days (23/25h) correct.
        dayCalendar.add(Calendar.DAY_OF_YEAR, 1)
        val dayEndInclusive = dayCalendar.timeInMillis - 1L
        val todaySpent = database.recordDao()
            .observeExpenseMinor(currency, dayStart, dayEndInclusive)
            .first()

        val masked = settings.hideBalance || !settings.widgetShowBalance ||
            settings.appLockEnabled
        return WidgetData(
            dark = isDark(context, settings.widgetTheme),
            title = title,
            balanceText = Money(totalMinor, currency).display(masked),
            todayText = context.getString(R.string.today_spent) + " " +
                Money(todaySpent, currency).display(masked)
        )
    }

    private fun buildBalanceViews(
        context: Context,
        data: WidgetData,
        compact: Boolean
    ): RemoteViews {
        val layout = if (compact) {
            R.layout.widget_balance_compact
        } else {
            R.layout.widget_balance
        }
        return RemoteViews(context.packageName, layout).apply {
            setInt(
                R.id.widget_root,
                "setBackgroundResource",
                backgroundRes(data.dark)
            )
            setTextViewText(R.id.widget_title, data.title)
            setTextViewText(R.id.widget_balance, data.balanceText)
            setTextViewText(R.id.widget_today, data.todayText)
            setTextColor(R.id.widget_title, mutedColor(data.dark))
            setTextColor(R.id.widget_balance, inkColor(data.dark))
            setTextColor(R.id.widget_today, mutedColor(data.dark))
            if (!compact) {
                setInt(
                    R.id.widget_today,
                    "setBackgroundResource",
                    chipRes(data.dark)
                )
            }
            setOnClickPendingIntent(
                R.id.widget_root,
                deepLinkIntent(context, "home", requestCode = 7101)
            )
        }
    }

    private fun buildQuickAddViews(
        context: Context,
        data: WidgetData,
        compact: Boolean
    ): RemoteViews {
        val layout = if (compact) {
            R.layout.widget_quick_add_compact
        } else {
            R.layout.widget_quick_add
        }
        return RemoteViews(context.packageName, layout).apply {
            setInt(
                R.id.widget_root,
                "setBackgroundResource",
                backgroundRes(data.dark)
            )
            if (!compact) {
                setTextColor(R.id.widget_app_name, inkColor(data.dark))
                setTextColor(R.id.widget_title, mutedColor(data.dark))
                setTextViewText(R.id.widget_balance_chip, data.balanceText)
                setTextColor(R.id.widget_balance_chip, inkColor(data.dark))
                setInt(
                    R.id.widget_balance_chip,
                    "setBackgroundResource",
                    chipRes(data.dark)
                )
            }
            setOnClickPendingIntent(
                R.id.widget_btn_expense,
                deepLinkIntent(context, "add_expense", requestCode = 7102)
            )
            setOnClickPendingIntent(
                R.id.widget_btn_income,
                deepLinkIntent(context, "add_income", requestCode = 7103)
            )
            setOnClickPendingIntent(
                R.id.widget_btn_transfer,
                deepLinkIntent(context, "add_transfer", requestCode = 7104)
            )
        }
    }

    private fun backgroundRes(dark: Boolean): Int =
        if (dark) {
            R.drawable.widget_background_dark
        } else {
            R.drawable.widget_background_light
        }

    private fun chipRes(dark: Boolean): Int =
        if (dark) R.drawable.widget_chip_dark else R.drawable.widget_chip_light

    private fun deepLinkIntent(
        context: Context,
        deepLink: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(Notifier.EXTRA_DEEP_LINK, deepLink)
            // Distinct data so PendingIntents never collapse together.
            data = Uri.parse("hisabnest://widget/$deepLink")
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun isDark(context: Context, widgetTheme: String): Boolean =
        when (widgetTheme) {
            "DARK" -> true
            "LIGHT" -> false
            else -> {
                val night = context.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK
                night == Configuration.UI_MODE_NIGHT_YES
            }
        }

    private fun inkColor(dark: Boolean): Int =
        if (dark) Color.rgb(0xE8, 0xEE, 0xEC) else Color.rgb(0x10, 0x20, 0x1D)

    private fun mutedColor(dark: Boolean): Int =
        if (dark) Color.rgb(0x9A, 0xAA, 0xA5) else Color.rgb(0x5B, 0x6B, 0x67)

}
