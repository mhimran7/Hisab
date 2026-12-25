package com.hisabnest.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hisabnest.app.data.prefs.ThemeMode
import com.hisabnest.app.notifications.Notifier
import com.hisabnest.app.ui.AppShell
import com.hisabnest.app.ui.MainViewModel
import com.hisabnest.app.ui.theme.HisabNestTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private var deepLink by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink = intent.getStringExtra(Notifier.EXTRA_DEEP_LINK)
        intent.removeExtra(Notifier.EXTRA_DEEP_LINK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        deepLink = if (savedInstanceState == null) {
            intent?.getStringExtra(Notifier.EXTRA_DEEP_LINK)
        } else {
            null
        }
        intent?.removeExtra(Notifier.EXTRA_DEEP_LINK)
        super.onCreate(savedInstanceState)
        // Edge-to-edge from the first frame; the exact bar style
        // is re-applied per app theme below. SystemBarStyle.auto
        // left a pure-black strip above the teal page on the
        // user's phone (screenshot 2026-12-22 18:14): auto picks
        // its scrim/appearance from the system night mode, which
        // can disagree with the in-app theme. Explicit dark/light
        // transparent styles (the MHUSIQ pattern, proven on the
        // same phone) keep both bars fully transparent so the
        // aura runs under them as one continuous surface.
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            // M7 block screenshots (kit 5.21).
            LaunchedEffect(settings.blockScreenshots) {
                if (settings.blockScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            // Transparent bars matching the in-app theme, not the
            // system night mode: dark theme gets light icons on a
            // transparent bar, light theme dark icons, and the
            // aura/background paints full-window behind both bars
            // (AppShell AuraBackground) with no black strip.
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(darkTheme) {
                val style = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = style,
                    navigationBarStyle = style
                )
                // Explicitly transparent bars on top of the
                // style above (user 2026-12-22: a solid black
                // background still showed behind the system
                // navigation buttons). Some OEM builds keep an
                // opaque navigation-bar background for 3-button
                // navigation unless the window colours and the
                // contrast enforcement are set directly, so set
                // them here -- the one place that owns bar
                // style. The page background + aura and the
                // soft bottom scrim in AppShell then show
                // through behind both bars; icon appearance
                // still comes from the style (light icons on
                // dark theme, dark icons on light theme), so
                // the buttons stay readable.
                window.statusBarColor =
                    android.graphics.Color.TRANSPARENT
                window.navigationBarColor =
                    android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.Q
                ) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                // Belt and braces for OEM (MIUI/HyperOS) decor:
                // the decor view itself must not fit system
                // windows, or the page stops below the status
                // bar and above the gesture bar and both strips
                // render black (user video 2026-12-22). The
                // opaque page background + aura then paint
                // full-window under both transparent bars.
                window.decorView.fitsSystemWindows = false
                onDispose { }
            }
            HisabNestTheme(
                themeMode = settings.themeMode,
                accentColor = settings.accentColor
            ) {
                // Keyboard visibility for the shell (hide the
                // bottom pill above the keyboard, user
                // 2026-12-22). Read here, above the
                // consumeWindowInsets(WindowInsets.ime) below,
                // which would report 0 inside AppShell.
                // derivedStateOf: only the open/closed flip
                // recomposes, not every keyboard-animation frame.
                val density = LocalDensity.current
                // WindowInsets.ime is a @Composable property, so
                // capture the insets object here in composable
                // context; reading getBottom inside derivedStateOf
                // then tracks the snapshot-backed inset value
                // without a composable call in the lambda
                // (CI error 2026-12-22, MainActivity.kt:149).
                val imeInsets = WindowInsets.ime
                val imeVisible by remember(density, imeInsets) {
                    derivedStateOf {
                        imeInsets.getBottom(density) > 0
                    }
                }
                // Edge-to-edge: adjustResize alone does not shrink the
                // Compose content, so pad the whole app by the IME inset.
                // Every screen (advisor input, forms, onboarding) then
                // stays above the keyboard; consume so inner
                // navigation-bar padding does not double-count.
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .consumeWindowInsets(WindowInsets.ime),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppShell(
                        viewModel = viewModel,
                        settings = settings,
                        deepLink = deepLink,
                        onDeepLinkHandled = { deepLink = null },
                        imeVisible = imeVisible
                    )
                }
            }
        }
    }
}
