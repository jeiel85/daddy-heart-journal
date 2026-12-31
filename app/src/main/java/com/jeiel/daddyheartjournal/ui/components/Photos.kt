package com.jeiel.daddyheartjournal.ui.components

import androidx.compose.ui.unit.dp
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.jeiel.daddyheartjournal.data.MediaFiles
import com.jeiel.daddyheartjournal.data.PhotoImages
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 불러온 결과. 파일이 없으면 [image]가 null이다. */
class Loaded(val image: ImageBitmap?)

interface PhotoLoader {
    fun ready(name: String, edge: Int): ImageBitmap?
    suspend fun load(name: String, edge: Int): ImageBitmap?
}

class FilePhotoLoader(private val store: MediaFiles) : PhotoLoader {
    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 6 / 1024).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024
    }

    override fun ready(name: String, edge: Int): ImageBitmap? = cache.get("$name@$edge")

    override suspend fun load(name: String, edge: Int): ImageBitmap? = ready(name, edge) ?: withContext(Dispatchers.IO) {
        PhotoImages.load(store.file(name), edge)?.asImageBitmap()?.also { cache.put("$name@$edge", it) }
    }

    fun clear() = cache.evictAll()
}

val LocalPhotos = staticCompositionLocalOf<PhotoLoader> { error("PhotoLoader가 없음") }

/** 불러오는 동안은 null. */
@Composable
fun rememberPhoto(name: String?, edge: Int): Loaded? {
    val loader = LocalPhotos.current
    val state by produceState(name?.let { loader.ready(it, edge) }?.let(::Loaded), name, edge) {
        value = if (name == null) null else loader.ready(name, edge)?.let(::Loaded) ?: run { value = null; Loaded(loader.load(name, edge)) }
    }
    return state
}

/** 넓은 화면에서 사진이 아래 단추를 밀어내지 않게 하는 높이. */
val PHOTO_HEIGHT = 600.dp

const val THUMB = 360
const val LARGE = 1600

/** 읽는 화면의 사진. 사진의 가로세로 비율대로 보이고, 세로로 긴 사진은 화면을 넘지 않게 줄인다. */
@Composable
fun FullPhoto(name: String, description: String, modifier: Modifier = Modifier) {
    val loaded = rememberPhoto(name, LARGE)
    val image = loaded?.image
    if (image != null) Image(image, description, modifier.heightIn(max = PHOTO_HEIGHT).aspectRatio(image.width.toFloat() / image.height), contentScale = ContentScale.Crop)
    else Box(modifier.fillMaxWidth().height(160.dp).background(LocalInk.current.fill), contentAlignment = Alignment.Center) {
        if (loaded != null) Text("사진이 없어요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
}

@Composable
fun Thumb(name: String, description: String?, modifier: Modifier = Modifier, edge: Int = THUMB, scale: ContentScale = ContentScale.Crop) {
    val loaded = rememberPhoto(name, edge)
    Box(modifier.background(LocalInk.current.fill), contentAlignment = Alignment.Center) {
        val image = loaded?.image
        if (image != null) Image(image, description, Modifier.fillMaxSize(), contentScale = scale)
        else if (loaded != null) Text("사진이 없어요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
}
