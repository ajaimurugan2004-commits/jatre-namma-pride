package com.jatre.nammapride

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.jatre.nammapride.data.model.Alert
import com.jatre.nammapride.data.model.Event
import com.jatre.nammapride.data.model.LostFoundItem
import com.jatre.nammapride.data.model.Story
import com.jatre.nammapride.ui.AppRoute
import com.jatre.nammapride.ui.JatreEffect
import com.jatre.nammapride.ui.JatreUiState
import com.jatre.nammapride.ui.JatreViewModel
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private val viewModel: JatreViewModel by viewModels()
    private var webView: WebView? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            viewModel.onLocationPermissionGranted()
        }
    }

    private val googleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            runCatching { GoogleSignIn.getSignedInAccountFromIntent(result.data).result }
                .onSuccess { account ->
                    val token = account?.idToken
                    if (token.isNullOrBlank()) {
                        showToast("Google token missing. Check Firebase web client id.")
                    } else {
                        viewModel.finishGoogleSignIn(token)
                    }
                }
                .onFailure { showToast(it.message ?: "Google sign-in cancelled") }
        }
    }

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        viewModel.setLostFoundImage(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is JatreEffect.Toast -> showToast(effect.message)
                    JatreEffect.StartGoogleSignIn -> launchGoogleSignIn()
                    JatreEffect.PickLostFoundImage -> imagePicker.launch("image/*")
                    JatreEffect.RequestLocationPermission -> locationPermissionLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            }
        }
        setContent {
            val state by viewModel.state.collectAsState()
            JatreWebApp(
                state = state,
                bridge = JatreBridge(this, viewModel),
                onWebView = { webView = it }
            )
        }
    }

    private fun launchGoogleSignIn() {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleLauncher.launch(GoogleSignIn.getClient(this, options).signInIntent)
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun JatreWebApp(
    state: JatreUiState,
    bridge: JatreBridge,
    onWebView: (WebView) -> Unit
) {
    var loadedRoute by remember { mutableStateOf<AppRoute?>(null) }
    val latestState by rememberUpdatedState(state)
    val scope = rememberCoroutineScope()
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    // Optimization: Debounced state injection to prevent UI lag by moving JSON serialization off-thread
    LaunchedEffect(state) {
        // Only inject if route is already loaded. Route changes are handled by onPageFinished
        if (state.route == loadedRoute && webViewInstance != null) {
            delay(150) // Debounce rapid state changes
            val script = withContext(Dispatchers.Default) {
                buildInjectionScript(state)
            }
            webViewInstance?.evaluateJavascript(script, null)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.allowContentAccess = true
                    settings.loadsImagesAutomatically = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    webChromeClient = WebChromeClient()
                    addJavascriptInterface(bridge, "AndroidJatre")
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            return false
                        }

                        override fun onPageFinished(view: WebView, url: String) {
                            super.onPageFinished(view, url)
                            // Initial injection after page load, moved to background thread
                            scope.launch {
                                val script = withContext(Dispatchers.Default) {
                                    buildInjectionScript(latestState)
                                }
                                view.evaluateJavascript(script, null)
                            }
                        }
                    }
                    onWebView(this)
                    webViewInstance = this
                }
            },
            update = { view ->
                if (loadedRoute != state.route) {
                    loadedRoute = state.route
                    view.loadUrl("file:///android_asset/${state.route.assetPath}")
                }
            }
        )
    }
}

class JatreBridge(val context: Context, private val viewModel: JatreViewModel) {
    @JavascriptInterface fun navigate(route: String) = viewModel.navigate(route)
    @JavascriptInterface fun login(email: String, password: String) = viewModel.login(email, password)
    @JavascriptInterface fun signup(name: String, email: String, password: String) = viewModel.signup(name, email, password)
    @JavascriptInterface fun googleSignIn() = viewModel.startGoogleSignIn()
    @JavascriptInterface fun logout() = viewModel.logout()
    @JavascriptInterface fun uploadPhoto() = viewModel.requestLostFoundImage()
    @JavascriptInterface fun submitLostFound(itemName: String, description: String, status: String) =
        viewModel.submitLostFound(itemName, description, status)
    @JavascriptInterface fun markResolved(itemId: String) = viewModel.markResolved(itemId)
    @JavascriptInterface fun setReminder(eventId: String) = viewModel.setReminder(eventId)
    @JavascriptInterface fun saveStory(storyId: String) = viewModel.saveStory(storyId)
    @JavascriptInterface fun savePreferences(language: String) = viewModel.savePreferences(language)
    @JavascriptInterface fun details(id: String) = viewModel.showDetails(id)
    @JavascriptInterface fun navigateTo(place: String) = viewModel.navigateToPlace(place)
    @JavascriptInterface fun nearestHelp() = viewModel.nearestHelp()
    @JavascriptInterface fun reportIssue() = viewModel.reportIssue()
    @JavascriptInterface fun sendSOS() = viewModel.sendSOS()
    @JavascriptInterface fun listenStory(storyId: String) = viewModel.listenStory(storyId)
}

private fun buildInjectionScript(state: JatreUiState): String {
    val data = JSONObject()
        .put("loading", state.loading)
        .put("message", state.message.orEmpty())
        .put("route", state.route.name)
        .put("profile", JSONObject()
            .put("uid", state.profile?.uid.orEmpty())
            .put("name", state.profile?.name.orEmpty())
            .put("email", state.profile?.email.orEmpty())
            .put("preferredLanguage", state.profile?.preferredLanguage.orEmpty()))
        .put("events", JSONArray(state.events.map { it.toJson() }))
        .put("liveEvents", JSONArray(state.liveEvents.map { it.toJson() }))
        .put("stories", JSONArray(state.stories.map { it.toJson() }))
        .put("lostFound", JSONArray(state.lostFound.map { it.toJson() }))
        .put("alerts", JSONArray(state.alerts.map { it.toJson() }))

    return """
        (function() {
          window.JatreData = ${data};
          if (window.__jatreWired !== true) {
            window.__jatreWired = true;
            const txt = el => (el.innerText || el.textContent || '').trim().toLowerCase();
            document.addEventListener('click', function(e) {
              const target = e.target.closest('button,a,div');
              if (!target || !window.AndroidJatre) return;
              const t = txt(target);
              const icon = target.querySelector('.material-symbols-outlined')?.innerText?.trim().toLowerCase() || '';
              if (t.includes('continue with google')) { e.preventDefault(); AndroidJatre.googleSignIn(); return; }
              if (t === 'login') { e.preventDefault(); const i=document.querySelectorAll('input'); AndroidJatre.login(i[0]?.value || '', i[1]?.value || ''); return; }
              if (t.includes('create account')) { e.preventDefault(); const i=document.querySelectorAll('input'); AndroidJatre.signup(prompt('Name') || 'Jatre User', i[0]?.value || '', i[1]?.value || ''); return; }
              if (t.includes('next') || t.includes('continue') || t.includes('get started')) { e.preventDefault(); AndroidJatre.navigate('next'); return; }
              if (t.includes('skip preview')) { e.preventDefault(); AndroidJatre.navigate('auth'); return; }
              if (t.includes('view schedule') || t.includes('live schedule')) { e.preventDefault(); AndroidJatre.navigate('schedule'); return; }
              if (t.includes('explore map') || t.includes('festival map') || icon === 'map') { e.preventDefault(); AndroidJatre.navigate('map'); return; }
              if (t.includes('lost') && t.includes('found')) { e.preventDefault(); AndroidJatre.navigate('lost found'); return; }
              if (window.JatreData.route === 'Explore' && t === 'help') { e.preventDefault(); AndroidJatre.nearestHelp(); return; }
              if (t.includes('safety') || t === 'help') { e.preventDefault(); AndroidJatre.navigate('safety'); return; }
              if (t.includes('stories') || icon === 'auto_stories') { e.preventDefault(); AndroidJatre.navigate('stories'); return; }
              if (t.includes('ai guide') || icon === 'psychology') { e.preventDefault(); AndroidJatre.details('AI Guide'); return; }
              if (t.includes('profile') || icon === 'person') { e.preventDefault(); AndroidJatre.navigate('profile'); return; }
              if (t === 'home' || icon === 'home') { e.preventDefault(); AndroidJatre.navigate('home'); return; }
              if (t.includes('alerts') || icon === 'notifications_active') { e.preventDefault(); AndroidJatre.navigate('alerts'); return; }
              if (t.includes('upload photo')) { e.preventDefault(); AndroidJatre.uploadPhoto(); return; }
              if (t.includes('submit')) { e.preventDefault(); const i=document.querySelectorAll('input'); AndroidJatre.submitLostFound(i[0]?.value || '', 'Reported from app', 'lost'); return; }
              if (t.includes('mark resolved')) { e.preventDefault(); AndroidJatre.markResolved(target.dataset.id || window.JatreData.lostFound?.[0]?.id || ''); return; }
              if (t.includes('set reminder')) { e.preventDefault(); AndroidJatre.setReminder(target.dataset.id || window.JatreData.events?.[0]?.id || ''); return; }
              if (t.includes('view details') || t === 'details') { e.preventDefault(); AndroidJatre.details(target.dataset.id || 'selected'); return; }
              if (t.includes('navigate')) { e.preventDefault(); AndroidJatre.navigateTo(target.dataset.place || 'Festival Hub'); return; }
              if (t.includes('nearest') || t.includes('help')) { e.preventDefault(); AndroidJatre.nearestHelp(); return; }
              if (t.includes('report')) { e.preventDefault(); AndroidJatre.reportIssue(); return; }
              if (t.includes('sos') || t.includes('signal')) { e.preventDefault(); AndroidJatre.sendSOS(); return; }
              if (t.includes('listen')) { e.preventDefault(); AndroidJatre.listenStory(target.dataset.id || window.JatreData.stories?.[0]?.id || ''); return; }
              if (t.includes('save offline')) { e.preventDefault(); AndroidJatre.saveStory(target.dataset.id || window.JatreData.stories?.[0]?.id || ''); return; }
              if (t.includes('logout')) { e.preventDefault(); AndroidJatre.logout(); return; }
              if (t.includes('save')) { e.preventDefault(); AndroidJatre.savePreferences('English'); return; }
            }, true);
          }
          const setText = (selector, text) => { const el = document.querySelector(selector); if (el && text) el.textContent = text; };
          const esc = s => String(s || '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
          const card = 'glass-card rounded-xl overflow-hidden p-stack-md flex flex-col gap-4';
          if (document.body) {
            if (window.JatreData.loading) document.body.classList.add('jatre-loading'); 
            else document.body.classList.remove('jatre-loading');
          }
          if (window.JatreData.profile?.name) {
            setText('[data-profile-name]', window.JatreData.profile.name);
            [...document.querySelectorAll('h2,h3,p')].find(el => /guest|welcome/i.test(el.textContent || ''))?.append('');
          }
          const events = window.JatreData.events || [];
          if (events.length && /Grand Rathotsava|Live Schedule/.test(document.body.innerText)) {
            const homeList = document.querySelector('.space-y-4');
            if (homeList && !/Today's events/.test(document.body.innerText)) {
              homeList.innerHTML = events.slice(0, 3).map(ev => `<div class="flex items-center gap-4 p-3 rounded-xl ${'$'}{ev.liveStatus === 'live' ? 'bg-white/5 border-l-2 border-primary' : 'hover:bg-white/5 transition-colors'}"><span class="font-label-caps text-label-caps ${'$'}{ev.liveStatus === 'live' ? 'text-primary' : 'text-on-surface-variant'}">${'$'}{esc(ev.time)}</span><span class="font-body-md text-body-md text-on-surface">${'$'}{esc(ev.title)}</span></div>`).join('');
            }
          }
          const schedule = document.querySelector('main .flex.flex-col.gap-gutter');
          if (schedule && events.length && /Schedule/.test(document.body.innerText)) {
            schedule.innerHTML = events.map((ev, idx) => `<div class="${'$'}{card} ${'$'}{ev.liveStatus === 'live' ? 'gold-glow' : ''}">
              <div class="flex justify-between items-start"><div class="flex flex-col gap-1">
              <span class="font-label-caps text-label-caps ${'$'}{ev.liveStatus === 'live' ? 'text-secondary-fixed' : 'text-on-surface-variant'}">${'$'}{ev.liveStatus === 'live' ? 'LIVE NOW' : 'UPCOMING'}</span>
              <h3 class="font-headline-md text-headline-md-mobile text-primary">${'$'}{esc(ev.title)}</h3>
              <div class="flex items-center gap-2 text-on-surface-variant"><span class="material-symbols-outlined text-[18px]">schedule</span><span class="font-body-md">${'$'}{esc(ev.time)}</span></div>
              <p class="font-body-md text-on-surface-variant">${'$'}{esc(ev.location)}</p></div><div class="bg-primary/20 p-2 rounded-lg"><span class="material-symbols-outlined text-primary">event</span></div></div>
              <p class="font-body-md text-on-surface-variant">${'$'}{esc(ev.description)}</p>
              <div class="grid grid-cols-2 gap-2 mt-2"><button data-id="${'$'}{ev.id}" class="burnt-orange-btn text-on-primary-container font-button-text py-3 rounded-lg">View Details</button><button data-place="${'$'}{esc(ev.location)}" class="border border-secondary-fixed/30 text-secondary-fixed font-button-text py-3 rounded-lg">Navigate</button><button data-id="${'$'}{ev.id}" class="col-span-2 border border-white/10 text-on-surface-variant font-button-text py-3 rounded-lg">Set Reminder</button></div>
            </div>`).join('');
          }
          const stories = window.JatreData.stories || [];
          if (stories.length && /Stories|Legends|Guardian/.test(document.body.innerText)) {
            const heroTitle = document.querySelector('section h2');
            const heroDesc = document.querySelector('section p');
            if (heroTitle) heroTitle.textContent = stories[0].title;
            if (heroDesc) heroDesc.textContent = stories[0].description;
            const storyGrid = document.querySelector('.grid.grid-cols-1.md\\:grid-cols-12');
            if (storyGrid) {
              storyGrid.innerHTML = stories.map((story, idx) => `<div class="${'$'}{idx === 0 ? 'md:col-span-8' : 'md:col-span-4'} group"><div class="glass-card h-[400px] rounded-3xl overflow-hidden relative p-8 flex flex-col justify-end">${'$'}{story.imageUrl ? `<img class="absolute inset-0 w-full h-full object-cover opacity-50" src="${'$'}{esc(story.imageUrl)}">` : ''}<div class="relative z-10"><span class="font-label-caps text-label-caps text-secondary-fixed">${'$'}{esc(story.category || 'LEGEND')}</span><h3 class="font-headline-md text-headline-md text-white mb-4">${'$'}{esc(story.title)}</h3><p class="font-body-md text-body-md text-on-surface-variant mb-6">${'$'}{esc(story.description)}</p><div class="flex items-center gap-4"><button data-id="${'$'}{story.id}" class="primary-gradient gold-glow px-6 py-3 rounded-full font-button-text text-button-text text-white">Listen Story</button><button data-id="${'$'}{story.id}" class="text-on-surface-variant hover:text-primary transition-colors flex items-center gap-2 font-button-text text-button-text">Save Offline</button></div></div></div></div>`).join('');
            }
          }
          if (window.JatreData.route === 'Profile') {
            const name = window.JatreData.profile?.name || 'Jatre Guest';
            const email = window.JatreData.profile?.email || '';
            const h1 = document.querySelector('header h1.mt-stack-md');
            const p = document.querySelector('header p');
            if (h1) h1.textContent = name;
            if (p && email) p.textContent = email;
            const lang = [...document.querySelectorAll('span')].find(el => (el.textContent || '').includes('English (India)'));
            if (lang && window.JatreData.profile?.preferredLanguage) lang.textContent = window.JatreData.profile.preferredLanguage;
          }
          const lost = window.JatreData.lostFound || [];
          const lostGrid = [...document.querySelectorAll('.grid.grid-cols-1')].pop();
          if (lostGrid && lost.length && /Lost/.test(document.body.innerText)) {
            lostGrid.innerHTML = lost.map(item => `<div class="glass-card rounded-xl overflow-hidden flex flex-col"><div class="h-48 w-full relative">${'$'}{item.imageUrl ? `<img class="w-full h-full object-cover" src="${'$'}{esc(item.imageUrl)}">` : `<div class="w-full h-full bg-surface-container-highest"></div>`}<div class="absolute top-3 right-3 bg-primary/20 backdrop-blur-md px-3 py-1 rounded-full border border-primary/30"><span class="font-label-caps text-[10px] text-primary">${'$'}{esc(item.status).toUpperCase()}</span></div></div><div class="p-stack-md"><h4 class="font-body-lg text-body-lg font-semibold text-on-surface">${'$'}{esc(item.itemName)}</h4><p class="font-label-caps text-[10px] text-on-surface-variant">${'$'}{esc(item.description)}</p><div class="flex gap-stack-sm mt-stack-md"><button class="flex-1 bg-surface-container-highest/50 border border-white/10 rounded-lg py-2 font-button-text text-[14px]">Details</button><button data-id="${'$'}{item.id}" class="flex-1 border border-primary/40 text-primary rounded-lg py-2 font-button-text text-[14px]">Mark Resolved</button></div></div></div>`).join('');
          }
        })();
    """.trimIndent()
}

private fun Event.toJson() = JSONObject()
    .put("id", id)
    .put("title", title)
    .put("time", time)
    .put("location", location)
    .put("category", category)
    .put("description", description)
    .put("liveStatus", liveStatus)

private fun Story.toJson() = JSONObject()
    .put("id", id)
    .put("title", title)
    .put("description", description)
    .put("audioUrl", audioUrl)
    .put("imageUrl", imageUrl)
    .put("category", category)

private fun LostFoundItem.toJson() = JSONObject()
    .put("id", id)
    .put("itemName", itemName)
    .put("imageUrl", imageUrl)
    .put("description", description)
    .put("status", status)
    .put("reportedBy", reportedBy)
    .put("timestamp", timestamp.toDate().time)

private fun Alert.toJson() = JSONObject()
    .put("id", id)
    .put("title", title)
    .put("message", message)
    .put("priority", priority)
    .put("timestamp", timestamp.toDate().time)
