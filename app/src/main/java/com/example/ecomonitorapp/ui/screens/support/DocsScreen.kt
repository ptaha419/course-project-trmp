package com.example.ecomonitorapp.ui.screens.support

import android.content.Intent
import android.net.Uri
import android.widget.TextView
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.LinkResolver
import io.noties.markwon.Markwon
import io.noties.markwon.MarkwonConfiguration
import io.noties.markwon.image.ImagesPlugin
import io.noties.markwon.image.data.DataUriSchemeHandler
import io.noties.markwon.image.destination.ImageDestinationProcessorRelativeToAbsolute
import io.noties.markwon.image.network.NetworkSchemeHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI

private sealed interface DocsUiState {
    data object Loading : DocsUiState
    data class Error(val message: String) : DocsUiState
    data class Success(val markdown: String) : DocsUiState
}

@Composable
fun DocsScreen(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    initialUrl: String = "https://ptaha419.github.io/eco-monitor-app-docs/README.md",
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current

    val baseHost = remember {
        runCatching { URI(initialUrl).host }.getOrDefault("")
    }

    val repoRoot = remember {
        runCatching {
            val uri = URI(initialUrl)
            val rootPath = (uri.path ?: "").substringBeforeLast('/')
            "${uri.scheme}://${uri.host}$rootPath/"
        }.getOrDefault(initialUrl)
    }

    var url by remember { mutableStateOf(initialUrl) }
    var state by remember { mutableStateOf<DocsUiState>(DocsUiState.Loading) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val scrollState = rememberScrollState()

    LaunchedEffect(url, reloadKey) {
        scrollState.scrollTo(0)
        state = try {
            val body = withContext(Dispatchers.IO) {
                OkHttpClient().newCall(Request.Builder().url(url).build())
                    .execute().use { resp ->
                        check(resp.isSuccessful) { "HTTP ${resp.code}" }
                        resp.body?.string().orEmpty()
                    }
            }
            DocsUiState.Success(body)
        } catch (e: Exception) {
            DocsUiState.Error(e.message ?: "Ошибка загрузки")
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { Text("Назад") },
                    modifier = Modifier.height(48.dp),
                    windowInsets = WindowInsets(0.dp),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад"
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val s = state) {
                is DocsUiState.Loading ->
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }

                is DocsUiState.Error ->
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) { Text("Ошибка: ${s.message}") }

                is DocsUiState.Success ->
                    MarkdownBody(
                        markdown = s.markdown,
                        baseUrl = url,
                        repoRoot = repoRoot,
                        scrollState = scrollState,
                        onLinkClick = { newUrl: String ->  // Явное указание типа
                            val linkHost = runCatching { URI(newUrl).host }.getOrDefault("")
                            when {
                                linkHost.isNotEmpty() && linkHost != baseHost -> {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(newUrl))
                                        )
                                    }
                                }
                                newUrl == url -> reloadKey++
                                else -> url = newUrl
                            }
                        },
                        contentPadding = contentPadding
                    )
            }
        }
    }
}

@Composable
fun MarkdownBody(
    markdown: String,
    baseUrl: String,
    repoRoot: String,
    scrollState: ScrollState,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val context = LocalContext.current

    val markwon = remember(baseUrl, repoRoot) {
        val base = baseUrl.substringBeforeLast('/') + "/"
        Markwon.builder(context)
            .usePlugin(ImagesPlugin.create { plugin ->
                plugin.addSchemeHandler(NetworkSchemeHandler.create())
                plugin.addSchemeHandler(DataUriSchemeHandler.create())
            })
            .usePlugin(object : AbstractMarkwonPlugin() {
                override fun configureConfiguration(builder: MarkwonConfiguration.Builder) {
                    builder.imageDestinationProcessor(
                        ImageDestinationProcessorRelativeToAbsolute(base)
                    )
                    builder.linkResolver(LinkResolver { _, link ->
                        onLinkClick(resolveLink(base, link, repoRoot))
                    })
                }
            })
            .build()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                TextView(ctx).apply { textSize = 16f }
            },
            update = { tv -> markwon.setMarkdown(tv, markdown) }
        )
    }
}

// Относительная ссылка -> абсолютная
// Учитывает "../", вложенные папки и ссылки вида "/README.md" от корня проекта
private fun resolveLink(base: String, link: String, repoRoot: String): String = when {
    link.startsWith("http://") || link.startsWith("https://") -> link
    // "/README.md" — от корня проекта, а не от корня домена
    link.startsWith("/") -> repoRoot + link.removePrefix("/")
    else -> runCatching { URI(base).resolve(link).toString() }.getOrDefault(link)
}