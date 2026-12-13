package com.watchdog.app.ui.components

import android.content.Context
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.watchdog.app.ui.theme.Wd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The app's own icon, falling back to a letter tile while it loads or if there is none.
 * Icons are decoded off the main thread at the size shown and kept in a small memory cache.
 */
@Composable
fun AppIcon(packageName: String, label: String, size: Dp = 44.dp, fallbackBackground: Color = Wd.tint, fallbackForeground: Color = Wd.ink) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState(IconCache.get(packageName, px), packageName, px) {
        if (value == null) value = withContext(Dispatchers.IO) { IconCache.load(context, packageName, px) }
    }
    val bmp = icon
    if (bmp != null) {
        Image(bmp, contentDescription = null, modifier = Modifier.size(size))
    } else {
        Tile(label, size = size, background = fallbackBackground, foreground = fallbackForeground)
    }
}

private object IconCache {
    // About 40 icons at 52 dp on a 3x screen: ~4 MB.
    private val cache = LruCache<String, ImageBitmap>(48)

    fun get(pkg: String, px: Int): ImageBitmap? = cache.get("$pkg@$px")

    fun load(context: Context, pkg: String, px: Int): ImageBitmap? = runCatching {
        context.packageManager.getApplicationIcon(pkg).toBitmap(px, px).asImageBitmap()
    }.getOrNull()?.also { cache.put("$pkg@$px", it) }
}
