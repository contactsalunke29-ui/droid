package com.example.iosdroid

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

data class AppItem(val label: String, val intent: Intent, val icon: ImageBitmap)

class LauncherActivity : ComponentActivity() {
    private var overlayOk by mutableStateOf(false)
    private var statusOn by mutableStateOf(true)
    private val prefs by lazy { getSharedPreferences("prefs", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        statusOn = prefs.getBoolean("ios_status", true)
        setContent {
            LauncherUi(overlayOk, statusOn, onToggleStatus = { toggleStatus() }) { overlayOk = Settings.canDrawOverlays(this) }
        }
    }

    /** Hide the system status bar here (our iOS one replaces it) and show it again if the toggle is off. */
    private fun applyBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        if (overlayOk && statusOn) {
            c.hide(WindowInsetsCompat.Type.statusBars())
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else c.show(WindowInsetsCompat.Type.statusBars())
    }

    private fun toggleStatus() {
        statusOn = !statusOn
        prefs.edit().putBoolean("ios_status", statusOn).apply()
        applyBars()
        startService(Intent(this, IslandService::class.java).setAction("sync"))
    }

    override fun onResume() {
        super.onResume()
        overlayOk = Settings.canDrawOverlays(this)
        applyBars()
        if (overlayOk) ContextCompat.startForegroundService(this,
            Intent(this, IslandService::class.java).setAction("home").putExtra("visible", true))
    }

    override fun onPause() {
        super.onPause()
        try { startService(Intent(this, IslandService::class.java).setAction("home").putExtra("visible", false)) } catch (_: Exception) {}
    }

    @Deprecated("Launcher: ignore back")
    override fun onBackPressed() {}
}

private fun loadApps(ctx: Context): List<AppItem> {
    val pm = ctx.packageManager
    val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(main, 0).map {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(it.activityInfo.packageName, it.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        AppItem(it.loadLabel(pm).toString(), i, it.loadIcon(pm).toBitmap(144, 144).asImageBitmap())
    }.sortedBy { it.label.lowercase() }
}

private fun loadDock(ctx: Context): List<AppItem> {
    val pm = ctx.packageManager
    val intents = listOf(
        Intent(Intent.ACTION_DIAL), Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://")), Intent(MediaStore.ACTION_IMAGE_CAPTURE)
    )
    return intents.mapNotNull {
        val ri = pm.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY) ?: return@mapNotNull null
        if (ri.activityInfo.packageName == "android") return@mapNotNull null
        AppItem(ri.loadLabel(pm).toString(), it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            ri.loadIcon(pm).toBitmap(144, 144).asImageBitmap())
    }
}

@Composable
fun LauncherUi(overlayOk: Boolean, statusOn: Boolean, onToggleStatus: () -> Unit, onPermChanged: () -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var dock by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    LaunchedEffect(Unit) { withContext(Dispatchers.Default) { apps = loadApps(ctx); dock = loadDock(ctx) } }

    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onPermChanged() }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2B1055), Color(0xFF5B3CC4), Color(0xFFE96A8D))))) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).navigationBarsPadding()) {
            Spacer(Modifier.height(20.dp))
            ClockWidget()
            if (!overlayOk) SetupCard {
                perms.launch(buildList {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                    if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
                }.toTypedArray())
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            } else TestRow(ctx, statusOn, onToggleStatus)

            val pages = apps.chunked(24)
            val pager = rememberPagerState(initialPage = 1) { maxOf(pages.size, 1) + 1 }
            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                if (page == 0) { TodayPage(); return@HorizontalPager }
                Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                    pages.getOrNull(page - 1)?.chunked(4)?.forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { AppIcon(it, Modifier.weight(1f)) }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(pager.pageCount) {
                    Box(Modifier.padding(3.dp).size(7.dp).clip(CircleShape)
                        .background(if (it == pager.currentPage) Color.White else Color.White.copy(alpha = 0.4f)))
                }
            }
            Row(Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp))
                .background(Color.White.copy(alpha = 0.25f)).padding(vertical = 12.dp, horizontal = 8.dp)) {
                dock.forEach { AppIcon(it, Modifier.weight(1f), showLabel = false) }
            }
        }
    }
}

@Composable
fun AppIcon(app: AppItem, modifier: Modifier, showLabel: Boolean = true) {
    val ctx = LocalContext.current
    Column(modifier.clickable { try { ctx.startActivity(app.intent) } catch (_: Exception) {} }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Image(app.icon, app.label, Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)))
        if (showLabel) Text(app.label, color = Color.White, fontSize = 11.sp, maxLines = 1,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun ClockWidget() {
    val time by produceState("") { while (true) { value = SimpleDateFormat("H:mm", Locale.getDefault()).format(Date()); delay(1000) } }
    val date = remember(time) { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(date, color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text(time, color = Color.White, fontSize = 84.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SetupCard(onGrant: () -> Unit) {
    Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(16.dp)) {
        Text("Enable Dynamic Island", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("Allow 'Display over other apps', notifications and Bluetooth so the island can show charging and earbud animations.",
            color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        Text("Grant permissions", color = Color(0xFF0A84FF), fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onGrant() })
    }
}

@Composable
fun TestRow(ctx: Context, statusOn: Boolean, onToggleStatus: () -> Unit) {
    fun go(a: String) = ctx.startService(Intent(ctx, IslandService::class.java).setAction(a))
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Charging" to "demo_charge", "Earbuds" to "demo_earbuds", "Unplug" to "demo_unplug").forEach { (t, a) ->
            Text(t, color = Color.White, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.2f)).clickable { go(a) }.padding(horizontal = 12.dp, vertical = 6.dp))
        }
        Text(if (statusOn) "iOS bar: On" else "iOS bar: Off", color = Color.White, fontSize = 12.sp,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF0A84FF).copy(alpha = 0.7f))
                .clickable { onToggleStatus() }.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}
