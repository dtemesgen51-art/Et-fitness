package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.AppLanguage
import com.example.core.EthioHaptics
import com.example.core.EthioStrings
import com.example.core.LocalizedStrings
import com.example.core.VideoCourseCatalog
import com.example.model.VideoWorkoutCourse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
private val ALLOWED_EMBED_HOSTS = setOf(
    "www.youtube-nocookie.com",
    "youtube-nocookie.com",
    "www.youtube.com",
    "youtube.com",
    "m.youtube.com",
    "i.ytimg.com",
    "img.youtube.com",
    "s.ytimg.com"
)

private object YouTubeThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(24) {}

    fun get(videoId: String): Bitmap? = cache.get(videoId)

    suspend fun load(videoId: String): Bitmap? {
        if (!YOUTUBE_ID_REGEX.matches(videoId)) return null
        cache.get(videoId)?.let { return it }
        return withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL("https://img.youtube.com/vi/$videoId/hqdefault.jpg")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                if (conn.responseCode !in 200..299) return@withContext null
                val bytes = conn.inputStream.use { it.readBytes() }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) cache.put(videoId, bmp)
                bmp
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
        }
    }
}

@Composable
fun YouTubeThumbnailImage(
    videoId: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(videoId) { mutableStateOf(YouTubeThumbnailCache.get(videoId)) }
    LaunchedEffect(videoId) {
        if (bitmap == null && videoId.isNotBlank()) {
            bitmap = YouTubeThumbnailCache.load(videoId)
        }
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(Color(0xFF0E1B16), Color(0xFF1A3229))
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PlayCircleFilled,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

/**
 * Displays all 11 curated workout videos arranged by category directly inside the main app
 * (Dashboard/Home), with instant in-app video playback on tap.
 */
@Composable
fun HomeWorkoutVideoLibrarySection(
    onOpenAllWorkouts: () -> Unit,
    strings: LocalizedStrings = EthioStrings.forLanguage(AppLanguage.EN)
) {
    val view = LocalView.current
    var selectedSection by remember { mutableStateOf<String?>(null) }
    var playingCourse by remember { mutableStateOf<VideoWorkoutCourse?>(null) }

    val displayedCourses = remember(selectedSection) {
        VideoCourseCatalog.bySection(selectedSection)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoLibrary,
                    contentDescription = strings.guidedVideosTitle,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = strings.guidedVideosTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${displayedCourses.size} ${strings.guidedVideosSubtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(
                onClick = {
                    EthioHaptics.tap(view)
                    onOpenAllWorkouts()
                },
                modifier = Modifier.testTag("home_videos_see_all_button")
            ) {
                Text(strings.navWorkouts)
            }
        }

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedSection == null,
                onClick = {
                    EthioHaptics.tap(view)
                    selectedSection = null
                },
                label = { Text("${strings.allLabel} (${VideoCourseCatalog.courses.size})") },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("home_video_chip_all")
            )
            VideoCourseCatalog.orderedSections.forEach { section ->
                val count = VideoCourseCatalog.bySection(section).size
                FilterChip(
                    selected = selectedSection == section,
                    onClick = {
                        EthioHaptics.tap(view)
                        selectedSection = section
                    },
                    label = { Text("${EthioStrings.videoSectionDisplay(section, strings)} ($count)") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("home_video_chip_${section.lowercase().take(10).replace(" ", "_")}")
                )
            }
        }

        // Horizontally scrollable video cards with real thumbnails
        LazyRow(
            contentPadding = PaddingValues(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(displayedCourses, key = { it.id }) { course ->
                HomeVideoCard(
                    course = course,
                    onClick = {
                        EthioHaptics.tap(view)
                        playingCourse = course
                    }
                )
            }
        }
    }

    playingCourse?.let { course ->
        InAppWorkoutVideoPlayerModal(
            course = course,
            onDismiss = { playingCourse = null }
        )
    }
}

@Composable
private fun HomeVideoCard(
    course: VideoWorkoutCourse,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(236.dp)
            .testTag("home_video_card_${course.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            ) {
                YouTubeThumbnailImage(
                    videoId = course.videoId,
                    contentDescription = course.title,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x22000000), Color(0x99000000))
                            )
                        )
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC0D1B15),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = VideoCourseCatalog.shortLabelForSection(course.sectionCategory),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.94f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${course.title}",
                            tint = Color(0xFF1F1300),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                if (course.isShort) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xDDE53935),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "SHORTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (course.channelName.isNotBlank()) {
                        "${course.channelName} • ${course.durationLabel}"
                    } else {
                        course.durationLabel
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppWorkoutVideoPlayerModal(
    course: VideoWorkoutCourse,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val safeVideoId = course.videoId.takeIf { YOUTUBE_ID_REGEX.matches(it) }.orEmpty()
    var isLoading by remember { mutableStateOf(true) }
    var hasLoadError by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customFullscreenView by remember { mutableStateOf<android.view.View?>(null) }

    val iframeHtml = remember(safeVideoId) {
        if (safeVideoId.isEmpty()) "" else """
            <!DOCTYPE html>
            <html>
              <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
                <meta name="referrer" content="strict-origin-when-cross-origin" />
                <style>
                  html, body {
                    margin: 0;
                    padding: 0;
                    width: 100%;
                    height: 100%;
                    background-color: #000000;
                    overflow: hidden;
                  }
                  iframe {
                    border: 0;
                    width: 100%;
                    height: 100%;
                    display: block;
                  }
                </style>
              </head>
              <body>
                <iframe
                  src="https://www.youtube-nocookie.com/embed/$safeVideoId?playsinline=1&rel=0&modestbranding=1&fs=1"
                  title="EthioFitness Workout Video"
                  referrerpolicy="strict-origin-when-cross-origin"
                  allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
                  allowfullscreen>
                </iframe>
              </body>
            </html>
        """.trimIndent()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (course.channelName.isNotBlank()) append("${course.channelName} • ")
                            append(course.sectionCategory)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_video_player_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close video player")
                }
            }

            if (safeVideoId.isNotEmpty() && !hasLoadError) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (course.isShort) 9f / 12f else 16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = true
                                    mediaPlaybackRequiresUserGesture = false
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    javaScriptCanOpenWindowsAutomatically = false
                                    setSupportMultipleWindows(false)
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    userAgentString = settings.userAgentString
                                        ?.replace("; wv", "")
                                        ?.trim()
                                        .orEmpty()
                                        .ifBlank { settings.userAgentString }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onShowCustomView(view: android.view.View?, callback: CustomViewCallback?) {
                                        customFullscreenView = view
                                        super.onShowCustomView(view, callback)
                                    }

                                    override fun onHideCustomView() {
                                        customFullscreenView = null
                                        super.onHideCustomView()
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoading = false
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: android.webkit.WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            isLoading = false
                                            hasLoadError = true
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: android.webkit.WebResourceResponse?
                                    ) {
                                        val code = errorResponse?.statusCode ?: 200
                                        if (request?.isForMainFrame == true && code >= 400) {
                                            isLoading = false
                                            hasLoadError = true
                                        }
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val reqUri = request?.url ?: return true
                                        val host = reqUri.host?.lowercase().orEmpty()
                                        return if (reqUri.scheme == "https" && host in ALLOWED_EMBED_HOSTS) {
                                            false
                                        } else {
                                            openSafeYoutubeExternal(context, course.youtubeUrl)
                                            true
                                        }
                                    }
                                }
                                loadDataWithBaseURL(
                                    "https://www.youtube-nocookie.com",
                                    iframeHtml,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                                webViewRef = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.secondary,
                            strokeWidth = 3.dp
                        )
                    }
                }

                if (course.isShort) {
                    Text(
                        text = "Tip: If this YouTube Short doesn't autoplay in the embedded player, tap \"Open Short in YouTube\" below.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openSafeYoutubeExternal(context, course.youtubeUrl) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircleFilled,
                            contentDescription = "Watch directly on YouTube",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Watch directly on YouTube",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "The embedded player couldn't load on this network or video. Tap below to open directly in YouTube.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = course.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Close")
                }
                Button(
                    onClick = { openSafeYoutubeExternal(context, course.youtubeUrl) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color(0xFF1F1300)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("open_external_youtube_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (course.isShort) "Open Short in YouTube" else "Open in YouTube",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun openSafeYoutubeExternal(context: Context, rawUrl: String) {
    val uri = Uri.parse(rawUrl)
    val host = uri.host?.lowercase().orEmpty()
    if (uri.scheme != "https" || (!host.endsWith("youtube.com") && host != "youtu.be")) {
        Toast.makeText(context, "Invalid video link.", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {
        Toast.makeText(context, "Unable to open YouTube right now.", Toast.LENGTH_SHORT).show()
    }
}
