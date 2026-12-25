package com.aura.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AppItem(val label: String, val pkg: String, val icon: ImageBitmap)

class MainActivity : ComponentActivity() {
    private var apps by mutableStateOf(listOf<AppItem>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dock = dockPackages()
        setContent { AuraHome(apps, dock) { launch(it) } }
    }

    override fun onResume() {
        super.onResume()
        apps = loadApps()
    }

    private fun loadApps(): List<AppItem> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0)
            .map {
                AppItem(
                    it.loadLabel(packageManager).toString(),
                    it.activityInfo.packageName,
                    it.loadIcon(packageManager).toBitmap(128, 128).asImageBitmap()
                )
            }
            .filter { it.pkg != packageName }
            .sortedBy { it.label.lowercase() }
    }

    // Telefon, mesaj, tarayıcı ve kamera için varsayılan uygulamaları bulur
    private fun dockPackages(): List<String> = listOf(
        Intent(Intent.ACTION_DIAL),
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://")),
        Intent(MediaStore.ACTION_IMAGE_CAPTURE)
    ).mapNotNull {
        packageManager.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }.distinct()

    private fun launch(pkg: String) {
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
    }
}

@Composable
fun AuraHome(apps: List<AppItem>, dockPkgs: List<String>, onOpen: (String) -> Unit) {
    var library by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(20_000) } }
    BackHandler(library) { library = false }

    val bg = Brush.linearGradient(listOf(Color(0xFF0D1030), Color(0xFF25134A), Color(0xFF0A1A2A)))
    val dock = apps.filter { it.pkg in dockPkgs }
    val pages = apps.filter { it.pkg !in dockPkgs }.chunked(20)
    val pager = rememberPagerState { maxOf(1, pages.size) }

    Box(
        Modifier.fillMaxSize().background(bg)
            .pointerInput(Unit) { detectVerticalDragGestures { _, d -> if (d < -25) library = true } }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Light)
                Text(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("tr"))), color = Color(0xFFCFD3EA), fontSize = 15.sp)
            }
            HorizontalPager(pager, Modifier.weight(1f).padding(top = 24.dp)) { p ->
                LazyVerticalGrid(
                    GridCells.Fixed(4), Modifier.padding(horizontal = 12.dp),
                    userScrollEnabled = false, verticalArrangement = Arrangement.spacedBy(14.dp)
                ) { items(pages.getOrNull(p) ?: emptyList()) { AppIcon(it, onOpen) } }
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.Center) {
                repeat(pager.pageCount) {
                    Box(Modifier.padding(3.dp).size(6.dp).clip(CircleShape)
                        .background(if (it == pager.currentPage) Color.White else Color(0x55FFFFFF)))
                }
            }
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp)).background(Color(0x22FFFFFF)).padding(12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) { dock.forEach { Box(Modifier.width(72.dp)) { AppIcon(it, onOpen, showLabel = false) } } }
        }

        AnimatedVisibility(
            library,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) { AppLibrary(apps, onOpen) { library = false } }
    }
}

@Composable
fun AppIcon(app: AppItem, onOpen: (String) -> Unit, showLabel: Boolean = true) {
    Column(
        Modifier.fillMaxWidth().clickable { onOpen(app.pkg) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(app.icon, app.label, Modifier.size(56.dp))
        if (showLabel) Text(
            app.label, color = Color(0xFFDFE2F2), fontSize = 11.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
fun AppLibrary(apps: List<AppItem>, onOpen: (String) -> Unit, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = apps.filter { it.label.contains(query, ignoreCase = true) }
    Column(
        Modifier.fillMaxSize().background(Color(0xEE07080D)).statusBarsPadding().navigationBarsPadding().padding(16.dp)
    ) {
        Text("Uygulama kitaplığı", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { onClose() }.padding(bottom = 10.dp))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Ara") })
        LazyVerticalGrid(
            GridCells.Fixed(4), Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
        ) { items(shown) { AppIcon(it, onOpen = { pkg -> onOpen(pkg); onClose() }) } }
    }
}
