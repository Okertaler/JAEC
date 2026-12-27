package com.mailchat.ui.screen

import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.mailchat.R
import com.mailchat.ui.component.LucideIcons
import com.mailchat.util.SettingsUtils

/**
 * Shows the GitHub JAEC feature list in a WebView.
 *
 * German and English HTML documents are selected from the app language. The generated localized
 * HTML is included in the app assets by Gradle and used when the online document cannot be loaded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureListScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val language = if (SettingsUtils.isGermanUi(context)) "de" else "en"
    val remoteUrl = "https://okertaler.github.io/JAEC/$language/features.html"
    val fallbackUrl = "file:///android_asset/legal/$language/features.html"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.feature_list_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            LucideIcons.ArrowLeft,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true

                    webViewClient = object : WebViewClient() {
                        private var fallbackLoaded = false

                        private fun loadFallback(view: WebView) {
                            if (!fallbackLoaded) {
                                fallbackLoaded = true
                                view.loadUrl(fallbackUrl)
                            }
                        }

                        override fun onReceivedError(
                            view: WebView,
                            request: WebResourceRequest,
                            error: WebResourceError
                        ) {
                            if (request.isForMainFrame) loadFallback(view)
                        }

                        override fun onReceivedHttpError(
                            view: WebView,
                            request: WebResourceRequest,
                            error: WebResourceResponse
                        ) {
                            if (request.isForMainFrame) loadFallback(view)
                        }
                    }
                    loadUrl(remoteUrl)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}
