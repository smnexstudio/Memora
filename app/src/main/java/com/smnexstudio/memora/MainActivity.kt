package com.smnexstudio.memora

import androidx.compose.runtime.LaunchedEffect
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Repo
import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import android.view.WindowManager
import com.smnexstudio.memora.widget.NextEventsWidget
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import com.smnexstudio.memora.ui.Cloud
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.clouds
import com.smnexstudio.memora.ui.Route
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import com.smnexstudio.memora.platform.LinkGuard
import androidx.activity.compose.BackHandler
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.widget.Toast
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.smnexstudio.memora.logic.GoogleHolidays
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.ui.MemoraTheme
import com.smnexstudio.memora.ui.BottomNav
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.Tab
import com.smnexstudio.memora.ui.screens.ApproveScreen
import com.smnexstudio.memora.ui.screens.CalendarScreen
import com.smnexstudio.memora.ui.screens.MissedScreen
import com.smnexstudio.memora.ui.screens.PeopleScreen
import com.smnexstudio.memora.ui.screens.ReminderChecksScreen
import com.smnexstudio.memora.ui.screens.SearchScreen
import com.smnexstudio.memora.ui.screens.UpdateScreen
import com.smnexstudio.memora.ui.screens.WidgetSettingsScreen
import com.smnexstudio.memora.ui.screens.asksForSignature
import com.smnexstudio.memora.ui.screens.EditScreen
import com.smnexstudio.memora.ui.screens.EventScreen
import com.smnexstudio.memora.ui.screens.FestivalsScreen
import com.smnexstudio.memora.ui.screens.FirstRunScreen
import com.smnexstudio.memora.ui.screens.HomeScreen
import com.smnexstudio.memora.ui.screens.ImportScreen
import com.smnexstudio.memora.ui.screens.SentScreen
import com.smnexstudio.memora.ui.screens.SettingsScreen
import com.smnexstudio.memora.ui.statusStrip
import com.smnexstudio.memora.ui.theme as memoraTheme
import kotlin.concurrent.thread
import com.smnexstudio.memora.ui.Round

/** Leaving for WhatsApp or the file picker and coming back within this window doesn't relock.
 *  Timed with the uptime clock, so changing the phone's date or time can't stretch it. */
private const val LOCK_GRACE_MS = 60_000L

/** Whether coming to the front asks for the lock: when opened locked, or after [away] milliseconds elsewhere (null: just opened). */
internal fun asksToUnlock(away: Long?, locked: Boolean) = if (away == null) locked else away > LOCK_GRACE_MS

class MainActivity : FragmentActivity() {
    private var themeMode by mutableStateOf("system")
    private var locked by mutableStateOf(false)
    private var leftAt: Long? = null
    private var authenticating = false
    private var nav: NavHostController? = null
    /** A link that arrived before navigation was set up (the process had been killed); opened once it is. */
    private var pendingLink: Intent? = null

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LinkGuard.clean(intent)
        enableEdgeToEdge()
        themeMode = Prefs.themeMode.get()
        locked = isLockEnabled()
        applyPrivacy()

        // On a fresh install the card name is asked first, so the two questions don't cover each other.
        val firstRun = asksForSignature(Prefs.signatureAsked.get(), Prefs.signature.get(), Repo.listEvents().isNotEmpty())
        if (!firstRun) askForNotifications()
        // Download festival dates if any are missing (only once festivals are switched on: the
        // download tells Google which holiday calendars were picked), then rebuild alarms so
        // one-off ones (milestones, digest, festivals) roll forward.
        thread {
            if (Prefs.festivals.get().isNotEmpty()) GoogleHolidays.ensure()
            Reminders.markSummary()
            Reminders.syncAll(applicationContext, catchUp = true)
        }

        setContent {
            val dark = themeMode == "dark" || (themeMode == "system" && isSystemInDarkTheme())
            // Status and navigation bar icons follow Memora's theme, not the phone's.
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            MemoraTheme(dark) {
                var asking by remember { mutableStateOf(firstRun) }
                Box(Modifier.fillMaxSize().background(memoraTheme.c.ground)) {
                    // Kept composed so nothing in progress is lost, but nothing under the lock can be read out.
                    Box(Modifier.fillMaxSize().then(if (locked) Modifier.clearAndSetSemantics {} else Modifier)) {
                        if (asking) FirstRunScreen { asking = false; askForNotifications() } else AppNav()
                    }
                    // Content scrolls under a solid strip, not under the clock and icons.
                    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(statusStrip ?: memoraTheme.c.ground))
                    if (locked) Dialog(
                        onDismissRequest = {},
                        properties = DialogProperties(
                            usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
                            dismissOnBackPress = false, dismissOnClickOutside = false,
                        ),
                    ) {
                        // Back leaves the app instead of revealing it.
                        BackHandler { moveTaskToBack(true) }
                        MemoraTheme(dark) { LockScreen(onUnlock = { unlock() }) }
                    }
                }
            }
        }
    }

    private fun askForNotifications() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        LinkGuard.clean(intent)
        setIntent(intent)
        if (intent.data == null) return
        val n = nav
        if (n != null) n.handleDeepLink(intent) else pendingLink = intent
    }

    override fun onStop() {
        super.onStop()
        // Also while Android's unlock prompt is up: leaving from there must start the clock too.
        leftAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        val away = leftAt?.let { SystemClock.elapsedRealtime() - it }
        leftAt = null
        if (isLockEnabled() && asksToUnlock(away, locked)) {
            locked = true
            unlock()
        }
    }

    fun setTheme(mode: String) {
        Prefs.themeMode.set(mode)
        themeMode = mode
    }

    // ---- App lock ----

    // Class 3 (strong) biometrics only: weaker face unlock on some phones can be fooled by a photo.
    // Phones without one fall back to the screen lock.
    private fun authenticators() =
        BIOMETRIC_STRONG or DEVICE_CREDENTIAL

    fun isLockEnabled() = Prefs.appLock.get()

    /** With the lock on, keep Memora out of screenshots, screen recordings and the Recents preview. */
    /** Hides Memora from screenshots and Recents while app lock is on, or when the user asks to. */
    fun applyPrivacy() {
        if (isLockEnabled() || Prefs.blockScreenshots.get()) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    /** Can this phone lock the app with a fingerprint, face or screen lock PIN? */
    fun canUseLock(): Boolean {
        val bm = BiometricManager.from(this)
        if (bm.canAuthenticate(authenticators()) == BiometricManager.BIOMETRIC_SUCCESS) return true
        val km = getSystemService(android.app.KeyguardManager::class.java)
        return km.isDeviceSecure
    }

    /** Asks for fingerprint, face or phone PIN; calls [onResult] with the outcome. */
    fun authenticate(title: String, onResult: (Boolean) -> Unit) {
        if (authenticating) return
        authenticating = true
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                authenticating = false; onResult(true)
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                authenticating = false; onResult(false)
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(authenticators()).build()
        prompt.authenticate(info)
    }

    private fun unlock() {
        if (canUseLock()) return authenticate("Unlock Memora") { ok -> if (ok) locked = false }
        // The phone's screen lock was removed, which needs the owner: nothing could unlock Memora, so don't trap the data.
        locked = false
        Toast.makeText(this, "App lock needs a screen lock on this phone", Toast.LENGTH_LONG).show()
    }

    /** The app lock setting changed: screenshots and what widgets show follow it. */
    fun lockChanged() {
        applyPrivacy()
        NextEventsWidget.updateAll(this)
    }

    /** Turns the app lock on or off once the phone's own lock confirms it's the owner. Without one it can only be turned off. */
    fun changeLock(on: Boolean) {
        val change = {
            Prefs.appLock.set(on)
            lockChanged()
        }
        when {
            canUseLock() -> authenticate(if (on) "Turn on app lock" else "Turn off app lock") { ok -> if (ok) change() }
            on -> Toast.makeText(this, "Set a screen lock on this phone first", Toast.LENGTH_LONG).show()
            else -> change()
        }
    }

    // ---- Navigation ----

    @Composable
    private fun AppNav() {
        val navController = rememberNavController()
        nav = navController
        // Runs after NavHost has set the graph, so the link can be matched against it.
        LaunchedEffect(navController) {
            pendingLink?.let { pendingLink = null; navController.handleDeepLink(it) }
        }
        val back: () -> Unit = { navController.popBackStack() }
        val go: (Route) -> Unit = { navController.navigate(it) }
        val entry by navController.currentBackStackEntryAsState()
        val tab = Tab.entries.firstOrNull { entry?.destination?.hasRoute(it.route::class) == true }

        Box(Modifier.fillMaxSize()) {
            NavHost(
                navController, startDestination = Route.Home, Modifier.fillMaxSize(),
                enterTransition = { fadeIn(tween(160)) }, exitTransition = { fadeOut(tween(120)) },
            ) {
                composable<Route.Home>(deepLinks = listOf(navDeepLink<Route.Home>(basePath = "memora://home"))) { HomeScreen(navigate = go) }
                // The locked widget's "Tap to view" lands here, on today.
                composable<Route.Calendar>(deepLinks = listOf(navDeepLink<Route.Calendar>(basePath = "memora://calendar"))) { CalendarScreen(navigate = go) }
                composable<Route.People> { PeopleScreen(navigate = go) }
                composable<Route.Settings> { SettingsScreen(activity = this@MainActivity, themeMode = themeMode, navigate = go) }
                composable<Route.Search> { SearchScreen(onBack = back, navigate = go) }
                composable<Route.Edit> { e ->
                    val r = e.toRoute<Route.Edit>()
                    EditScreen(
                        editingId = r.id.takeIf { it > 0 },
                        initialDate = r.date?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() },
                        onBack = back, navigate = go,
                    )
                }
                composable<Route.Event>(deepLinks = listOf(navDeepLink<Route.Event>(basePath = "memora://event"))) { e ->
                    EventScreen(id = e.toRoute<Route.Event>().id, onBack = back, navigate = go)
                }
                // Notifications open memora://approve/5, or memora://approve/5?channel=whatsapp.
                composable<Route.Approve>(deepLinks = listOf(navDeepLink<Route.Approve>(basePath = "memora://approve"))) { e ->
                    val r = e.toRoute<Route.Approve>()
                    ApproveScreen(id = r.id, initialChannel = r.channel, year = r.year.takeIf { it > 1900 }, belated = r.belated, onBack = back, onSent = { sent ->
                        // The finished card makes way: Back from "Off it goes" leaves to where the wish began.
                        navController.navigate(sent) { popUpTo<Route.Approve> { inclusive = true } }
                    })
                }
                composable<Route.Sent> { e ->
                    SentScreen(e.toRoute<Route.Sent>(), onHome = { if (!navController.popBackStack(Route.Home, inclusive = false)) go(Route.Home) }, onBack = back)
                }
                composable<Route.Import> { ImportScreen(onBack = back) }
                composable<Route.Festivals> { FestivalsScreen(onBack = back) }
                composable<Route.Missed> { MissedScreen(onBack = back, navigate = go) }
                composable<Route.Checks> { ReminderChecksScreen(onBack = back) }
                composable<Route.Widget> { WidgetSettingsScreen(onBack = back) }
                // The "ready to install" notification lands here.
                composable<Route.Update>(deepLinks = listOf(navDeepLink<Route.Update>(basePath = "memora://update"))) { UpdateScreen(onBack = back) }
            }
            if (tab != null) BottomNav(
                current = tab,
                onTab = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onAdd = { go(Route.Edit()) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/**
 * What the app hides behind until unlocked. It keeps one look whatever the light or dark mode.
 */
@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    val navy = Color(0xFF16263F)
    val paper = Color(0xFFFFFFFF)
    val soft = Color(0xFFCDDFF1)
    val key = Color(0xFF2B3B56)
    Column(
        Modifier.fillMaxSize().background(navy).clouds(Color(0xFF1F3252), Cloud(-0.09f, 84.dp, 1.2f), Cloud(0.72f, 48.dp, 1.2f))
            // Swallow touches so nothing behind the lock can be used.
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
            .systemBarsPadding().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Kabu stands on the card's top edge.
        Box(contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.padding(top = 138.dp).widthIn(max = 300.dp).fillMaxWidth().clip(Round.card).background(paper)
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Sealed", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 32.sp, color = navy)
                Text("Only you can open this one.", fontSize = 16.sp, lineHeight = 22.sp, color = Color(0xFF4A5B76), textAlign = TextAlign.Center)
            }
            Kabu(KabuPose.PERCH, 160.dp)
        }
        Spacer(Modifier.heightIn(min = 60.dp))
        FingerprintKey(Modifier.size(96.dp).clip(CircleShape).background(key), 44, onUnlock)
        Text("Touch to unlock with your fingerprint or phone PIN", fontSize = 16.sp, lineHeight = 22.sp, color = soft, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FingerprintKey(modifier: Modifier, size: Int, onClick: () -> Unit) = Box(
    modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = "Unlock with fingerprint or phone screen lock" },
    contentAlignment = Alignment.Center,
) { LineIcon(Ic.FINGERPRINT, Color.White, size = size) }
