package com.hisabnest.app.ui.common

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Profile photo (Google account picture) with an initial-letter
 * fallback while loading, offline, or when no photo exists. Small
 * hand-rolled loader: no image library dependency for one avatar.
 */
@Composable
fun ProfileAvatar(
    photoUrl: String,
    name: String,
    size: Dp = 44.dp,
    cornerRadius: Dp = 14.dp,
    fallbackBackground: Color,
    fallbackTextColor: Color = Color.White
) {
    val bitmap = produceState<Bitmap?>(null, photoUrl) {
        value = if (photoUrl.isBlank()) {
            null
        } else {
            AvatarCache.get(photoUrl) ?: withContext(Dispatchers.IO) {
                runCatching {
                    val connection =
                        URL(photoUrl).openConnection() as HttpURLConnection
                    connection.connectTimeout = 8000
                    connection.readTimeout = 8000
                    connection.inputStream.use { stream ->
                        BitmapFactory.decodeStream(stream)?.let { full ->
                            // Avatar is tiny; never cache a full-size photo.
                            val maxSide = maxOf(full.width, full.height)
                            if (maxSide > 256) {
                                val scale = 256f / maxSide
                                Bitmap.createScaledBitmap(
                                    full,
                                    (full.width * scale).toInt().coerceAtLeast(1),
                                    (full.height * scale).toInt().coerceAtLeast(1),
                                    true
                                )
                            } else {
                                full
                            }
                        }
                    }
                }.getOrNull()?.also { AvatarCache.put(photoUrl, it) }
            }
        }
    }.value

    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(fallbackBackground),
        contentAlignment = Alignment.Center
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        } else {
            Text(
                text = name.trim().firstOrNull()?.uppercase() ?: "?",
                // Sized from the avatar box (dp -> sp), so a large
                // system font scale cannot clip the initial.
                fontSize = with(LocalDensity.current) { (size * 0.42f).toSp() },
                fontWeight = FontWeight.Bold,
                color = fallbackTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private object AvatarCache {
    private val cache = mutableMapOf<String, Bitmap>()
    fun get(url: String): Bitmap? = synchronized(cache) { cache[url] }
    fun put(url: String, bitmap: Bitmap) {
        synchronized(cache) {
            if (cache.size > 4) cache.clear()
            cache[url] = bitmap
        }
    }
}
