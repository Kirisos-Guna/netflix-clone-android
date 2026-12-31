package com.netflix.app.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import com.netflix.app.data.AppState
import com.netflix.app.data.DownloadMeta
import com.netflix.app.data.Episode
import com.netflix.app.data.NetMirrorApi
import com.netflix.app.data.NetMirrorSession
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.data.Repository
import com.netflix.app.data.Season
import com.netflix.app.data.Title
import com.netflix.app.data.TitleType
import com.netflix.app.ui.Nav
import com.netflix.app.ui.components.AppIcons
import kotlinx.coroutines.launch
import com.netflix.app.ui.components.NfIcons
import com.netflix.app.ui.components.NetflixBufferingSpinner
import com.netflix.app.ui.components.NetflixPlayPauseIcon
import com.netflix.app.ui.components.PlayerQualityChip
import com.netflix.app.ui.theme.FxColors
import com.netflix.app.ui.theme.NetflixWidthScale
import com.netflix.app.util.runCatchingCancellable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONObject

private data class TrackInfo(val index: Int, val name: String, val language: String)
private data class PlayerRatingOpt(val v: Int, val icon: ImageVector, val box: Dp, val desc: String)

private enum class PlayerSheet { NONE, SPEED, QUALITY, TRACKS, DOWNLOAD }

private data class QualityInfo(val index: Int, val width: Int, val height: Int, val label: String)

/** Receives state from the site's player WebView. */
private class SiteBridge(private val handler: Handler, private val sink: (String) -> Unit) {
    @android.webkit.JavascriptInterface
    fun onState(json: String) { handler.post { sink(json) } }
}

private const val PLAYER_HOST = "https://net52.cc"

/**
 * The site rotates its player host (net52.cc today, net89.cc next): a minted
 * URL on net52 answers with a redirect to the live host. Treat any /play.php
 * page that is not the net11 site itself as the player page.
 */
private fun isPlayerPage(url: String): Boolean =
    url.contains("/play.php") && !url.contains("net11.cc")

private const val HIDE_CONTROLS_JS = """
(function(){
  try{
    var st=document.createElement('style');
    // Keep .jw-overlays: it hosts the site's caption renderer. Only the player
    // chrome is hidden; captions keep the site's font/size with no black box.
    st.textContent='video{width:100%!important;height:100%!important;object-fit:contain!important;background:#000;} .jw-controls,.jw-logo,.jw-title,.jw-display,.jw-watermark,.jw-ad,.jw-preview,.jw-logo-top-left,.jw-pip-container{display:none!important;visibility:hidden!important;}'+
      '.jw-text-track-cue,.jw-text-track-display,.jw-captions-text,.jw-captions-window{background:transparent!important;background-color:transparent!important;text-shadow:0 0 5px rgba(0,0,0,.95),0 2px 3px rgba(0,0,0,.95)!important;}';
    (document.head||document.documentElement).appendChild(st);
  }catch(e){}
})()
"""

private const val POLL_JS = """
(function(){
  if(window.__fxPoll) return;
  window.__fxPoll=true;
  function tracks(){
    var a=[],t=[];
    try{ var jw=window.jwplayer && window.jwplayer(); if(jw && jw.getAudioTracks){ var at=jw.getAudioTracks(); for(var i=0;i<at.length;i++){ a.push({i:i,name:(at[i].name||at[i].label||at[i].language||('Audio '+(i+1))),lang:(at[i].language||'')}); } } }catch(e){}
    try{ var jw=window.jwplayer && window.jwplayer(); if(jw && jw.getCaptionsList){ var tt=jw.getCaptionsList(); for(var i=0;i<tt.length;i++){ t.push({i:i,name:(tt[i].label||tt[i].language||('Subtitle '+(i+1))),lang:(tt[i].language||'')}); } } }catch(e){}
    if(!t.length){ try{ var jw=window.jwplayer && window.jwplayer(); if(jw && jw.getTextTracks){ var tt=jw.getTextTracks(); for(var i=0;i<tt.length;i++){ t.push({i:i,name:(tt[i].name||tt[i].label||tt[i].language||('Subtitle '+(i+1))),lang:(tt[i].language||'')}); } } }catch(e){} }
    if(!a.length){ var v=document.querySelector('video'); if(v && v.audioTracks){ for(var i=0;i<v.audioTracks.length;i++){ a.push({i:i,name:(v.audioTracks[i].label||v.audioTracks[i].language||('Audio '+(i+1))),lang:(v.audioTracks[i].language||'')}); } } }
    if(!t.length){ var v=document.querySelector('video'); if(v && v.textTracks){ for(var i=0;i<v.textTracks.length;i++){ t.push({i:i,name:(v.textTracks[i].label||v.textTracks[i].language||('Subtitle '+(i+1))),lang:(v.textTracks[i].language||'')}); } } }
    return {a:a,t:t};
  }
  setInterval(function(){
    try{
      var v=document.querySelector('video');
      var tk=tracks();
      var s={pos:v?Math.round(v.currentTime*1000):0, dur:v?Math.round((v.duration||0)*1000):0, paused:v?v.paused:true, audio:tk.a, text:tk.t, curAudio:-1, curText:-1, quality:[], curQuality:-1};
      try{
        var jw=window.jwplayer && window.jwplayer();
        if(jw && typeof jw.getCurrentAudioTrack==='function') s.curAudio=jw.getCurrentAudioTrack();
        if(jw && typeof jw.getCurrentCaptions==='function') s.curText=jw.getCurrentCaptions();
        if(jw && typeof jw.getQualityLevels==='function'){
          var ql=jw.getQualityLevels()||[];
          for(var qi=0; qi<ql.length; qi++){
            var q=ql[qi]||{};
            s.quality.push({i:(q.index!==undefined?q.index:qi), w:(q.width||0), h:(q.height||0), label:(q.label||'')});
          }
        }
        if(jw && typeof jw.getCurrentQuality==='function') s.curQuality=jw.getCurrentQuality();
      }catch(e){}
      FlixoraBridge.onState(JSON.stringify(s));
    }catch(e){}
  },500);
  setTimeout(function(){ var v=document.querySelector('video'); if(v){ try{v.muted=false; v.volume=1.0; v.play(); }catch(e){} } },800);
})()
"""

/**
 * Opens the site's provider grid (nine-dot button) and taps the Prime tile.
 * The popup only exists after the grid is opened, so this runs both steps.
 */
private fun openOttPickerJs(ott: String): String = """
(function(){
  function clickGrid(){
    try{ var more=document.querySelector('button.moreOTT, .moreOTT'); if(more){ more.click(); return true; } }catch(e){}
    var all = Array.prototype.slice.call(document.querySelectorAll('svg,button,a,div,span,i'));
    for (var i=0;i<all.length;i++){
      var el=all[i];
      var t=((el.className&&el.className.baseVal!==undefined?el.className.baseVal:el.className)||'')+' '+
            (el.id||'')+' '+(el.getAttribute&&(el.getAttribute('aria-label')||el.title)||'');
      t=t.toLowerCase();
      if (t.indexOf('grid')!==-1||t.indexOf('dots')!==-1||t.indexOf('apps')!==-1){
        try{el.click();return true;}catch(e){}
      }
      if (el.tagName.toLowerCase()==='svg' && el.querySelectorAll('circle').length>=9){
        try{(el.parentElement||el).click();return true;}catch(e){}
      }
    }
    return false;
  }
  function clickPrime(){
    var want='$ott'.toLowerCase()==='pv'?'prime':('$ott'.toLowerCase());
    var all=Array.prototype.slice.call(document.querySelectorAll('a,button,div,img,span'));
    for (var i=0;i<all.length;i++){
      var el=all[i];
      var txt=(((el.innerText||'')+' '+(el.alt||'')+' '+(el.title||'')).toLowerCase());
      var r=el.getBoundingClientRect?el.getBoundingClientRect():{width:0,height:0};
      if (txt.indexOf(want)!==-1 && r.width>60 && r.height>40){
        try{el.click();return true;}catch(e){}
      }
    }
    return false;
  }
  var opened=clickGrid();
  console.log('OTT grid='+opened);
  if(!opened){
    try{
      var cand=[];
      var all=Array.prototype.slice.call(document.querySelectorAll('svg,i,button,a,div'));
      for(var i=0;i<all.length;i++){
        var e=all[i]; var r=e.getBoundingClientRect?e.getBoundingClientRect():{top:0,left:0,width:0,height:0};
        if(r.top<160 && r.left>window.innerWidth*0.45 && r.width>10 && r.width<120 && r.height>10 && r.height<120){
          var cls=(e.className&&e.className.baseVal!==undefined?e.className.baseVal:''+e.className);
          cand.push(e.tagName+'.'+cls+'#'+(e.id||''));
        }
      }
      console.log('OTT cand='+cand.slice(0,12).join(' | '));
    }catch(e){}
  }
  setTimeout(function(){
    var p=clickPrime();
    console.log('OTT prime='+p);
    setTimeout(function(){
      try{
        var ls=[]; for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);ls.push(k+'='+localStorage.getItem(k));}
        console.log('OTT ls='+ls.join(';'));
        console.log('OTT cookie='+document.cookie);
        console.log('OTT url='+location.href);
      }catch(e){console.log('OTT err '+e);}
    }, 1500);
  }, 900);
  return opened ? 'grid' : 'nogrid';
})();
"""

private fun mintJs(playId: String, ott: String): String {
    val safeId = Uri.encode(playId)
    val body = "id=$safeId"
    return """
    (function(){
      fetch('/play.php',{
        method:'POST',
        credentials:'include',
        headers:{'Content-Type':'application/x-www-form-urlencoded; charset=UTF-8','X-Requested-With':'XMLHttpRequest','Ott':'$ott'},
        body:'$body'
      }).then(function(r){return r.text()}).then(function(t){
        var h=JSON.parse(t).h;
        location.href='$PLAYER_HOST/play.php?id=$safeId&'+h;
      }).catch(function(e){});
    })()
    """
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(id: String, episodeId: String?, startDownload: Boolean = false, nav: Nav) {
    NetflixWidthScale { PlayerScreenBody(id, episodeId, startDownload, nav) }
}

@Composable
private fun PlayerScreenBody(id: String, episodeId: String?, startDownload: Boolean = false, nav: Nav) {
    val context = LocalContext.current
    val activity = context as Activity

    var title by remember { mutableStateOf(Repository.byId(id)) }
    var episodes by remember { mutableStateOf<List<Episode>>(emptyList()) }
    var episodeIndex by remember { mutableIntStateOf(0) }
    var playId by remember { mutableStateOf<String?>(episodeId) }
    var ready by remember { mutableStateOf(false) }
    var resolving by remember { mutableStateOf(true) }
    var resolveError by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }
    var needLogin by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var sheet by remember { mutableStateOf(PlayerSheet.NONE) }
    var locked by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    // Press-and-hold boost: real Netflix plays at 1.5x while the finger stays
    // down (controls hidden) and shows "1.5x" + fast-forward mark top centre.
    var holdSpeed by remember { mutableStateOf(false) }
    var seekFlash by remember { mutableStateOf<String?>(null) }
    var seekFlashVisible by remember { mutableStateOf(false) }
    var seekFlashTick by remember { mutableIntStateOf(0) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var resumedFor by remember { mutableStateOf<String?>(null) }
    var lastSaveAt by remember { mutableLongStateOf(0L) }
    var lastSavedPlay by remember { mutableStateOf<String?>(null) }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var completedCleared by remember { mutableStateOf(false) }
    var sniffedStream by remember { mutableStateOf<String?>(null) }
    var downloadOpened by remember { mutableStateOf(false) }
    var downloadAudio by remember { mutableIntStateOf(-1) }
    var downloadText by remember { mutableIntStateOf(-1) }
    var downloadHeight by remember { mutableIntStateOf(720) }
    var downloadBusy by remember { mutableStateOf(false) }
    var qualities by remember { mutableStateOf<List<QualityInfo>>(emptyList()) }
    var curQuality by remember { mutableIntStateOf(-1) }

    // In-player Episodes panel (real Netflix: Episodes action replaces the
    // controls with all episodes of the season, horizontally scrolled cards,
    // season chip top-right, back arrow top-left).
    var episodesOpen by remember { mutableStateOf(false) }
    var panelSeason by remember { mutableIntStateOf(1) }
    var panelEpisodes by remember { mutableStateOf<List<Episode>>(emptyList()) }
    var panelLoading by remember { mutableStateOf(false) }
    var seasonPickerOpen by remember { mutableStateOf(false) }
    var currentSeasonNo by remember { mutableIntStateOf(1) }
    val scope = rememberCoroutineScope()

    var audioTracks by remember { mutableStateOf<List<TrackInfo>>(emptyList()) }
    var textTracks by remember { mutableStateOf<List<TrackInfo>>(emptyList()) }
    var curAudio by remember { mutableIntStateOf(-1) }
    var curText by remember { mutableIntStateOf(-1) }
    var webRef by remember { mutableStateOf<WebView?>(null) }

    fun flashSeek(label: String) {
        seekFlash = label
        seekFlashVisible = true
        seekFlashTick++
    }

    fun setPlaybackRate(rate: Float) {
        val js = "var v=document.querySelector('video'); if(v)v.playbackRate=$rate;"
        webRef?.evaluateJavascript(js, null)
    }

    fun visibleTextTracks(): List<TrackInfo> = textTracks.filterNot {
        it.name.equals("off", true) || it.name.equals("none", true) || it.name.equals("disabled", true)
    }

    fun openDownloadSheet() {
        val ai = audioTracks.indexOfFirst { it.index == curAudio }
        downloadAudio = when {
            ai >= 0 -> ai
            audioTracks.isNotEmpty() -> 0
            else -> -1
        }
        downloadText = visibleTextTracks().indexOfFirst { it.index == curText }
        sheet = PlayerSheet.DOWNLOAD
    }


    // Detail's Download action carries a flag: wait until the site player has
    // exposed its manifest, then present the audio/subtitle picker.

    // The pill is a confirmation, not a HUD: hold it 700ms, restart the hold on a
    // repeat press, then fade out. Without this the last label stayed on screen
    // for the rest of playback.
    LaunchedEffect(seekFlashTick) {
        if (seekFlashTick > 0) {
            delay(700)
            seekFlashVisible = false
        }
    }

    fun saveProgress() {
        val pid = playId ?: return
        if (duration <= 5_000L || position <= 0L) return
        val fraction = (position.toFloat() / duration).coerceIn(0f, 1f)
        if (fraction >= 0.95f) AppState.clearProgress(id)
        else if (fraction > 0f) AppState.setProgress(id, pid, fraction.coerceAtLeast(0.001f))
    }

    // Save on exit as well as on the 5 s poll: leaving within the first poll used
    // to lose the mark entirely, which is why Continue Watching stayed empty.
    DisposableEffect(id) {
        onDispose { saveProgress() }
    }

    // Controls are a transient overlay. Leaving them up made the seek and replay
    // buttons look like permanent watermarks on the video.
    LaunchedEffect(controlsVisible, isPlaying, locked, sheet) {
        if (controlsVisible && isPlaying && !locked && sheet == PlayerSheet.NONE) {
            delay(4_000)
            controlsVisible = false
        }
    }

    DisposableEffect(Unit) {
        val window = activity.window
        val ctrl = WindowCompat.getInsetsController(window, window.decorView)
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            ctrl.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(id, retryTick) {
        resolving = true
        ready = false
        resolveError = null
        try {
            val t = Repository.detail(id)
            title = t
            if (t.type == TitleType.SERIES) {
                // Resolve the season this play id actually belongs to: cached
                // season lists first, then the season remembered when the
                // episode last played, then the remaining seasons. The old code
                // fell back to the site's default season (Season 3) with index 0
                // when a fetch hiccuped, so "Next Ep." after S1:E1 jumped to
                // S3:E2. Never guess an index now: -1 when the episode isn't in
                // the resolved list (Next Ep. stays hidden), and the season is
                // the remembered one rather than the site's default.
                val ordered = t.seasons.sortedBy { it.number }
                val wanted = episodeId ?: AppState.resumePlayId(id)
                var targetSeason: Season? = null
                var targetEps: List<Episode> = emptyList()
                if (wanted != null) {
                    val cached = ordered.firstOrNull { s -> s.episodes.any { it.id == wanted } }
                    if (cached != null) {
                        targetSeason = cached
                        targetEps = cached.episodes
                    }
                    if (targetSeason == null) {
                        val remembered = AppState.seasonOf(id)
                        for (s in ordered.sortedBy { if (it.number == remembered) 0 else 1 }) {
                            val eps = if (s.episodes.isNotEmpty()) {
                                s.episodes
                            } else {
                                runCatchingCancellable { Repository.seasonEpisodes(t.id, s.id) }
                                    .getOrNull().orEmpty()
                            }
                            if (eps.any { it.id == wanted }) {
                                targetSeason = s
                                targetEps = eps
                                break
                            }
                        }
                    }
                    if (targetSeason == null) {
                        val remembered = AppState.seasonOf(id)
                        targetSeason = ordered.firstOrNull { it.number == remembered } ?: ordered.firstOrNull()
                        if (targetSeason != null) {
                            targetEps = runCatchingCancellable {
                                Repository.seasonEpisodes(t.id, targetSeason!!.id)
                            }.getOrNull().orEmpty().ifEmpty {
                                targetSeason!!.episodes
                            }
                        }
                    }
                } else {
                    // Nothing asked and no watch mark: Season 1, first episode.
                    targetSeason = ordered.firstOrNull()
                    if (targetSeason != null) {
                        targetEps = if (targetSeason.episodes.isNotEmpty()) {
                            targetSeason.episodes
                        } else {
                            runCatchingCancellable { Repository.seasonEpisodes(t.id, targetSeason.id) }
                                .getOrNull().orEmpty()
                        }
                    }
                }
                if (targetSeason != null) {
                    episodes = targetEps
                    episodeIndex = if (wanted != null) targetEps.indexOfFirst { it.id == wanted } else 0
                    currentSeasonNo = targetSeason.number
                    panelSeason = targetSeason.number
                    panelEpisodes = targetEps
                }
            }
            val initial = episodeId
                ?: AppState.resumePlayId(id)
                ?: if (t.type == TitleType.MOVIE) t.id else episodes.firstOrNull()?.id
            if (initial.isNullOrBlank()) throw IllegalStateException("No playable episode found")
            playId = initial
            if (t.type == TitleType.SERIES) {
                episodeIndex = episodes.indexOfFirst { it.id == initial }
                if (episodeIndex >= 0) AppState.rememberSeason(id, currentSeasonNo)
                // Claim the episode up front (unless it is the same one already
                // marked, whose resume fraction must survive): leaving within
                // the first poll must not leave the previous episode as the mark.
                if (AppState.resumePlayId(id) != initial) AppState.beginPlayback(id, initial)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            resolveError = "Couldn't load this title. Tap Retry."
            resolving = false
        }
    }

    val t = title
    val current = episodes.getOrNull(episodeIndex)
    val seasonNumber = currentSeasonNo
    val qualityLabel = qualities.firstOrNull { it.index == curQuality }?.let {
        when {
            it.height > 0 -> "${it.height}p"
            it.label.isNotBlank() -> it.label
            else -> "Auto"
        }
    } ?: "Auto"
    val headerLabel = when {
        t == null -> ""
        t.type == TitleType.SERIES && current != null ->
            "S${seasonNumber ?: 1}:E${current.number} \"${current.title}\""
        else -> t.name
    }

    fun applyBrightness(value: Float) {
        brightness = value.coerceIn(0f, 1f)
        runCatching {
            val attrs = activity.window.attributes
            attrs.screenBrightness = brightness.coerceIn(0.01f, 1f)
            activity.window.attributes = attrs
        }
    }

    /** Switches playback to another episode (same or another season). */
    fun switchEpisode(list: List<Episode>, index: Int, seasonNo: Int) {
        val ep = list.getOrNull(index) ?: return
        saveProgress()
        AppState.beginPlayback(id, ep.id)
        AppState.rememberSeason(id, seasonNo)
        episodes = list
        episodeIndex = index
        currentSeasonNo = seasonNo
        playId = ep.id
        ready = false
        resolving = true
        resumedFor = null
        position = 0L
        duration = 0L
        isPlaying = false
        buffering = true
        speed = 1f
        audioTracks = emptyList()
        textTracks = emptyList()
        curAudio = -1
        curText = -1
        completedCleared = false
        lastSavedPlay = null
        lastSaveAt = 0L
        sniffedStream = null
        qualities = emptyList()
        curQuality = -1
    }

    /** Enqueue an offline download with the given tracks. No picker when [auto]. */
    fun startDownloadNow(audioIdx: Int, textIdx: Int, height: Int, auto: Boolean = false) {
        val url = sniffedStream
        if (url == null) {
            Toast.makeText(context, "The stream isn't ready yet. Try again in a moment.", Toast.LENGTH_SHORT).show()
            return
        }
        val t = title
        val subs = visibleTextTracks()
        val selAudio = audioTracks.getOrNull(audioIdx)
        val selText = subs.getOrNull(textIdx)
        val meta = DownloadMeta(
            titleId = id,
            playId = playId.orEmpty(),
            title = t?.name.orEmpty(),
            episode = if (t?.type == TitleType.SERIES && current != null) {
                "S${seasonNumber ?: 1}:E${current.number} \"${current.title}\""
            } else "",
            poster = t?.poster.orEmpty(),
            audio = selAudio?.name?.ifBlank { "Default" } ?: "Default",
            subtitle = selText?.name?.ifBlank { "Off" } ?: "Off",
            audioLanguage = selAudio?.language?.takeIf { it.isNotBlank() } ?: selAudio?.name.orEmpty(),
            textLanguage = selText?.language?.takeIf { it.isNotBlank() } ?: selText?.name.orEmpty(),
            resolution = "${height}p",
            profileId = AppState.profile.value?.id ?: Repository.profiles.firstOrNull()?.id.orEmpty(),
            episodeTitle = current?.title.orEmpty(),
            episodeMeta = if (t?.type == TitleType.SERIES && current != null) "${current.durationMin}m" else "",
            backdrop = t?.backdrop.orEmpty(),
            still = current?.still.orEmpty(),
        )
        val existing = OfflineDownloads.statusForPlay(meta.playId, meta.profileId)
        if (existing != null) {
            // Queued/running is not "already downloaded": resume a paused copy and
            // leave a running one alone instead of queueing a second request.
            when {
                existing.paused -> {
                    OfflineDownloads.resume(existing.id)
                    Toast.makeText(context, "Resuming download", Toast.LENGTH_SHORT).show()
                }
                existing.completed -> Toast.makeText(context, "Already downloaded", Toast.LENGTH_SHORT).show()
                else -> Toast.makeText(context, "Download in progress", Toast.LENGTH_SHORT).show()
            }
            sheet = PlayerSheet.NONE
            return
        }
        val audioLanguage = selAudio?.language?.takeIf { it.isNotBlank() } ?: selAudio?.name.orEmpty()
        val textLanguage = selText?.language?.takeIf { it.isNotBlank() } ?: selText?.name.orEmpty()
        downloadBusy = true
        OfflineDownloads.enqueue(url, meta, audioLanguage, textLanguage, height) { result ->
            downloadBusy = false
            result.onSuccess {
                sheet = PlayerSheet.NONE
                Toast.makeText(context, "Download started", Toast.LENGTH_SHORT).show()
                if (auto) nav.back()
            }.onFailure {
                Toast.makeText(context, "Download failed: ${it.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(startDownload, sniffedStream, ready, audioTracks, textTracks) {
        if (startDownload && !downloadOpened && sniffedStream != null && ready) {
            downloadOpened = true
            val subs = visibleTextTracks()
            val textIdx = subs.indexOfFirst { it.index == curText }
            val audioIdx = audioTracks.indexOfFirst { it.index == curAudio }.takeIf { it >= 0 } ?: 0
            startDownloadNow(audioIdx, textIdx, 720, auto = true)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Site player WebView fills the screen and provides audio + video.
        if (resolveError == null && playId != null) {
            // Key on the play id: next-episode must build a fresh WebView. Reusing
            // the old one kept the previous play.php URL and bridge polling forever,
            // so "Next Ep." only changed the label.
            key(playId!!) {
                HiddenPlayer(
                    playId = playId!!,
                    onState = { json ->
                    try {
                        val o = JSONObject(json)
                        position = o.optLong("pos", 0L)
                        duration = o.optLong("dur", 0L)
                        val paused = o.optBoolean("paused", true)
                        isPlaying = !paused
                        buffering = duration <= 0
                        val aArr = o.optJSONArray("audio")
                        val newA = ArrayList<TrackInfo>()
                        if (aArr != null) for (i in 0 until aArr.length()) {
                            val ao = aArr.optJSONObject(i) ?: continue
                            newA.add(TrackInfo(ao.optInt("i"), ao.optString("name"), ao.optString("lang")))
                        }
                        val tArr = o.optJSONArray("text")
                        val newT = ArrayList<TrackInfo>()
                        if (tArr != null) for (i in 0 until tArr.length()) {
                            val to = tArr.optJSONObject(i) ?: continue
                            newT.add(TrackInfo(to.optInt("i"), to.optString("name"), to.optString("lang")))
                        }
                        if (newA != audioTracks) { audioTracks = newA }
                        if (newT != textTracks) { textTracks = newT }
                        curAudio = o.optInt("curAudio", -1)
                        curText = o.optInt("curText", -1)
                        val qArr = o.optJSONArray("quality")
                        val newQ = ArrayList<QualityInfo>()
                        if (qArr != null) for (i in 0 until qArr.length()) {
                            val qo = qArr.optJSONObject(i) ?: continue
                            newQ.add(
                                QualityInfo(
                                    index = qo.optInt("i", i),
                                    width = qo.optInt("w", 0),
                                    height = qo.optInt("h", 0),
                                    label = qo.optString("label"),
                                ),
                            )
                        }
                        if (newQ != qualities) qualities = newQ
                        curQuality = o.optInt("curQuality", -1)

                        // Persist a resume mark at most every 5 s (and on completion).
                        val pid = playId
                        if (pid != null && duration > 5_000L && position > 0L) {
                            val fraction = (position.toFloat() / duration).coerceIn(0f, 1f)
                            if (fraction >= 0.95f) {
                                if (!completedCleared) {
                                    AppState.clearProgress(id)
                                    completedCleared = true
                                    lastSavedPlay = pid
                                }
                            } else if (fraction > 0f &&
                                (pid != lastSavedPlay || System.currentTimeMillis() - lastSaveAt >= 5_000L)
                            ) {
                                AppState.setProgress(id, pid, fraction.coerceAtLeast(0.001f))
                                lastSaveAt = System.currentTimeMillis()
                                lastSavedPlay = pid
                                completedCleared = false
                            }
                        }

                        if (!ready && duration > 0) {
                            ready = true
                            resolving = false
                            // resume
                            val pid = playId
                            val saved = AppState.resumeFraction(id, pid)
                            if (pid != null && resumedFor == null && saved != null && duration > 0) {
                                val wv = webRef
                                wv?.evaluateJavascript("var v=document.querySelector('video'); if(v) v.currentTime=${saved * duration / 1000.0};", null)
                                resumedFor = pid
                            }
                        }
                    } catch (e: Exception) { }
                },
                onLoginRequired = {
                    needLogin = true
                    resolveError = "NetMirror needs you signed in before it will stream this title."
                },
                onTimeout = {
                    if (!ready && resolveError == null) {
                        resolving = false
                        resolveError = "NetMirror is taking too long. Tap Retry."
                    }
                },
                onWebView = { wv -> webRef = wv },
                onStream = { url ->
                    if (NetMirrorApi.isAbuseUrl(url)) {
                        // The site player is being fed NetMirror's "STOP Abuse"
                        // placeholder (stale session or rate-limited network):
                        // refuse it instead of showing that clip as the title.
                        if (resolveError == null) {
                            resolveError = "NetMirror is serving its \"STOP Abuse\" clip instead of this title " +
                                "(session missing or rate-limited). Sign in to NetMirror or try again in a few minutes."
                            resolving = false
                        }
                    } else if (sniffedStream == null || url.contains("master", ignoreCase = true)) {
                        sniffedStream = url
                    }
                },
                // The site page stays black until the site player has a duration;
                // otherwise the NetMirror web player flashes for a few seconds
                // before the app surfaces its own controls.
                modifier = Modifier.fillMaxSize().alpha(if (ready) 1f else 0f),
            )
            }
        }

        // gesture layer — real Netflix player behaviour measured on the phone
        // (2340x1080 landscape): tap toggles the controls, double-tap left/right
        // seeks ±10 s, and a press-and-hold anywhere on the video plays at 1.5x
        // while held (hold left, centre and right all advanced 15 s in 13.9 s
        // wall). Holding with the controls up does nothing; releasing restores
        // the operator's chosen Speed-menu rate.
        Row(Modifier.fillMaxSize()) {
            listOf(-1, 1).forEach { dir ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().pointerInput(locked) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val id = down.id
                            val slop = viewConfiguration.touchSlop
                            var upChange: PointerInputChange? = null
                            var moved = false
                            val beforeTimeout = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val ch = e.changes.firstOrNull { it.id == id } ?: break
                                    if (!ch.pressed) { upChange = ch; break }
                                    if ((ch.position - down.position).getDistance() > slop) {
                                        moved = true
                                        break
                                    }
                                }
                            }
                            if (beforeTimeout == null && upChange == null && !moved) {
                                // long press: hold-to-speed-up
                                val canBoost = !locked && !controlsVisible &&
                                    sheet == PlayerSheet.NONE && !episodesOpen && ready
                                if (canBoost) {
                                    down.consume()
                                    holdSpeed = true
                                    setPlaybackRate(1.5f)
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val ch = e.changes.firstOrNull { it.id == id }
                                        ch?.consume()
                                        if (ch == null || !ch.pressed) break
                                    }
                                    holdSpeed = false
                                    setPlaybackRate(speed)
                                } else {
                                    // Swallow the hold so its release never reads as a tap.
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val ch = e.changes.firstOrNull { it.id == id }
                                        if (ch == null || !ch.pressed) break
                                    }
                                }
                                return@awaitEachGesture
                            }
                            if (moved || upChange == null) return@awaitEachGesture
                            // tap: toggle controls unless a second tap follows (double = ±10 s)
                            var second: PointerInputChange? = null
                            withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
                                while (second == null) {
                                    val e = awaitPointerEvent()
                                    second = e.changes.firstOrNull { it.pressed }
                                }
                            }
                            val sd = second
                            if (sd != null) {
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val ch = e.changes.firstOrNull { it.id == sd.id }
                                    ch?.consume()
                                    if (ch == null || !ch.pressed) break
                                }
                                if (!locked) {
                                    val wv = webRef
                                    if (dir < 0) { wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.currentTime=Math.max(0,v.currentTime-10);", null); flashSeek("-10") }
                                    else { wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.currentTime=v.currentTime+10;", null); flashSeek("+10") }
                                }
                            } else {
                                controlsVisible = !controlsVisible
                            }
                        }
                    },
                )
            }
        }

        if (buffering || resolving || !ready) {
            NetflixBufferingSpinner(
                modifier = Modifier.align(Alignment.Center),
                box = 48.dp,
            )
        }

        (resolveError ?: playerError)?.let { message ->
            Box(
                Modifier.fillMaxSize().zIndex(10f).background(Color.Black.copy(alpha = 0.94f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (resolveError != null) "Can't play this right now" else "Playback stopped",
                        color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(message, color = Color.White.copy(alpha = 0.78f), fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 520.dp))
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (needLogin) "Sign in" else "Retry",
                            color = Color.Black, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White).clickable {
                                resolveError = null; playerError = null; buffering = true; ready = false; resolving = true; resumedFor = null
                                if (needLogin) { nav.back(); nav.signIn() } else { retryTick++ }
                            }.padding(horizontal = 22.dp, vertical = 10.dp),
                        )
                        Text("Open site player", color = Color.White, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.16f)).clickable { nav.web() }.padding(horizontal = 18.dp, vertical = 10.dp))
                    }
                }
            }
        }

        val flashLabel = seekFlash
        AnimatedVisibility(
            visible = seekFlashVisible && flashLabel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (flashLabel?.startsWith("-") == true) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 56.dp),
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.62f)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (flashLabel?.startsWith("-") == true) NfIcons.NfRewind10 else NfIcons.NfForward10,
                    null, tint = Color.White, modifier = Modifier.size(34.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("${flashLabel.orEmpty().drop(1)} s", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Real hold-to-speed mark (phone frame 2340x1080): white "1.5x" (digit
        // cap height 9.3 dp) + the 14.67 x 11.33 dp double-triangle, 4.67 dp gap;
        // the 45.3 x 11.3 dp ink block is centred and its centre sits 25.8 dp
        // below the top edge. No pill or backdrop behind it.
        AnimatedVisibility(
            visible = holdSpeed,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 13.8.dp),
        ) {
            Row(
                modifier = Modifier.offset(x = 2.2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "1.5x",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Icon(
                    NfIcons.NfHoldForward,
                    null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        AnimatedVisibility(position in 5_000..120_000 && !locked, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomEnd).padding(end = 32.dp, bottom = if (controlsVisible) 110.dp else 32.dp)) {
            Text("Skip Intro", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).border(1.dp, Color.White, RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.4f)).clickable {
                    val wv = webRef; wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.currentTime=120;", null)
                }.padding(horizontal = 18.dp, vertical = 10.dp))
        }

        AnimatedVisibility(controlsVisible && !locked, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                // top left: back + S#:E# "episode title" (or movie title)
                Row(
                    Modifier.align(Alignment.TopStart).padding(start = 19.dp, top = 13.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        NfIcons.NfPlayerBack, "Back", tint = Color.White,
                        modifier = Modifier.size(24.dp).clickable { nav.back() },
                    )
                    Spacer(Modifier.width(17.dp))
                    Text(
                        headerLabel, color = Color.White,
                        fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 225.dp),
                    )
                }
                // top centre: Not for me / I like this / Love this (48 dp circles, 64 dp centres)
                Row(
                    Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(
                        PlayerRatingOpt(-1, NfIcons.NfThumbDown, 24.dp, "Not for me"),
                        PlayerRatingOpt(1, NfIcons.NfThumbUp, 24.dp, "I like this"),
                        PlayerRatingOpt(2, NfIcons.NfDoubleThumb, 28.dp, "Love this"),
                    ).forEach { opt ->
                        val selected = AppState.liked[id] == opt.v
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .background(if (selected) Color(0xFF4D4D4D) else Color(0xFF333333))
                                .clickable { AppState.rate(id, if (selected) null else opt.v) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(opt.icon, opt.desc, tint = Color.White, modifier = Modifier.size(opt.box))
                        }
                    }
                }
                // top right: cast + playback lock
                Row(
                    Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(NfIcons.NfPlayerCast, "Cast", tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(30.dp))
                    Icon(
                        NfIcons.NfPlayerLock, "Lock playback controls", tint = Color.White,
                        modifier = Modifier.size(24.dp).clickable { locked = true; controlsVisible = true },
                    )
                }
                // left brightness rail: sun + 110 dp tall bar, white fill from bottom
                Column(
                    Modifier.align(Alignment.TopStart).padding(start = 11.dp, top = 86.dp).width(44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(NfIcons.NfSun, "Brightness", tint = Color.White, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.width(44.dp).height(112.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { pos -> applyBrightness(1f - pos.y / size.height) }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    applyBrightness(1f - change.position.y / size.height)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.width(6.dp).fillMaxHeight()) {
                            val r = CornerRadius(size.width / 2f)
                            drawRoundRect(Color(0xFF595959), cornerRadius = r)
                            val fh = size.height * brightness.coerceIn(0f, 1f)
                            if (fh > 0f) {
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = Offset(0f, size.height - fh),
                                    size = Size(size.width, fh),
                                    cornerRadius = r,
                                )
                            }
                        }
                    }
                }
                // centre transport: 84 dp tap boxes with 102 dp gaps (186 dp centres)
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(102.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(84.dp).clickable {
                            val wv = webRef
                            wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.currentTime=Math.max(0,v.currentTime-10);", null)
                            flashSeek("-10")
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(NfIcons.NfRewind10, "Back 10", tint = Color.White, modifier = Modifier.size(40.dp)) }
                    Box(
                        Modifier.size(84.dp).clickable {
                            val wv = webRef
                            if (isPlaying) {
                                wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.pause();", null)
                                isPlaying = false
                            } else {
                                wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.play();", null)
                                isPlaying = true
                            }
                            controlsVisible = true
                        },
                        contentAlignment = Alignment.Center,
                    ) { NetflixPlayPauseIcon(isPlaying = isPlaying, box = 62.dp) }
                    Box(
                        Modifier.size(84.dp).clickable {
                            val wv = webRef
                            wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.currentTime=v.currentTime+10;", null)
                            flashSeek("+10")
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(NfIcons.NfForward10, "Forward 10", tint = Color.White, modifier = Modifier.size(40.dp)) }
                }
                // bottom: red-knob seek bar + remaining time, then the real action row
                // (measured on the phone's 2340x1080 landscape player: seek row
                //  centre 79 dp above the bottom, action ink centre 34 dp above,
                //  114 dp equal gaps between Clip / Speed / Audio & Subtitles).
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .padding(horizontal = 25.dp).padding(bottom = 14.5.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SeekBar(
                            fraction = if (duration > 0) position.toFloat() / duration else 0f,
                            buffered = 0f,
                            onSeek = { v ->
                                position = (v * duration).toLong()
                                val wv = webRef; wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.currentTime=${position / 1000.0};", null)
                                controlsVisible = true
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(20.dp))
                        Text(
                            fmt((duration - position).coerceAtLeast(0)),
                            color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val hasEpisodesAction = t?.type == TitleType.SERIES
                    val hasNextEpAction = hasEpisodesAction && episodeIndex >= 0 && episodeIndex < episodes.lastIndex
                    val actionCount = 3 + (if (hasEpisodesAction) 1 else 0) + (if (hasNextEpAction) 1 else 0)
                    val actionGap = when (actionCount) {
                        3 -> 111.dp
                        4 -> 64.dp
                        else -> 40.dp
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(actionGap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BottomAction(NfIcons.NfClipIcon, "Clip") {
                            Toast.makeText(context, "Clip", Toast.LENGTH_SHORT).show()
                        }
                        BottomAction(NfIcons.NfSpeedIcon, "Speed (${trim(speed)}x)") { sheet = PlayerSheet.SPEED }
                        if (hasEpisodesAction) BottomAction(NfIcons.NfEpisodesIcon, "Episodes") {
                            panelSeason = currentSeasonNo
                            panelEpisodes = episodes
                            panelLoading = false
                            seasonPickerOpen = false
                            episodesOpen = true
                        }
                        BottomAction(NfIcons.NfSubtitlesIcon, "Audio & Subtitles") { sheet = PlayerSheet.TRACKS }
                        if (hasNextEpAction) {
                            BottomAction(NfIcons.NfNextEpIcon, "Next Ep.") {
                                switchEpisode(episodes, episodeIndex + 1, currentSeasonNo)
                            }
                        }
                    }
                }
            }
        }

        if (locked) {
            AnimatedVisibility(controlsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
                Column(Modifier.padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(52.dp).clip(CircleShape).border(1.5.dp, Color.White, CircleShape).clickable { locked = false }, contentAlignment = Alignment.Center) { Icon(NfIcons.NfPlayerLock, "Unlock", tint = Color.White, modifier = Modifier.size(26.dp)) }
                    Text("Screen Locked", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    Text("Tap to unlock", color = FxColors.TextSecondary, fontSize = 11.sp)
                }
            }
        }

        if (sheet == PlayerSheet.SPEED) {
            Overlay({ sheet = PlayerSheet.NONE }) {
                Text("Playback Speed", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(28.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f).forEach { s ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                            speed = s
                            val wv = webRef; wv?.evaluateJavascript("var v=document.querySelector('video'); if(v)v.playbackRate=$s;", null)
                            sheet = PlayerSheet.NONE
                        }) {
                            Box(Modifier.size(if (s == speed) 22.dp else 14.dp).clip(CircleShape).background(if (s == speed) Color.White else Color(0xFF808080)))
                            Text("${trim(s)}x" + if (s == 1f) " (Normal)" else "", color = Color.White, fontSize = 14.sp, fontWeight = if (s == speed) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 10.dp))
                        }
                    }
                }
            }
        }

        if (sheet == PlayerSheet.QUALITY) {
            Overlay({ sheet = PlayerSheet.NONE }) {
                Text("Video Quality", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                SheetOption("Auto", curQuality < 0) {
                    val wv = webRef
                    wv?.evaluateJavascript("try{window.jwplayer().setCurrentQuality(-1)}catch(e){}", null)
                    curQuality = -1
                    sheet = PlayerSheet.NONE
                }
                qualities.filterNot { it.label.equals("Auto", true) }
                    .sortedByDescending { it.height }
                    .forEach { q ->
                    val label = when {
                        q.height > 0 -> "${q.height}p"
                        q.label.isNotBlank() -> q.label
                        else -> "Auto"
                    }
                    SheetOption(label, curQuality == q.index) {
                        val wv = webRef
                        wv?.evaluateJavascript("try{window.jwplayer().setCurrentQuality(${q.index})}catch(e){}", null)
                        curQuality = q.index
                        sheet = PlayerSheet.NONE
                    }
                }
                if (qualities.isEmpty()) {
                    Text(
                        "The site player is choosing quality automatically.",
                        color = FxColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            }
        }

        if (sheet == PlayerSheet.TRACKS) {
            Overlay({ sheet = PlayerSheet.NONE }) {
                val subtitleOptions = textTracks.filterNot {
                    it.name.equals("off", true) || it.name.equals("none", true) || it.name.equals("disabled", true)
                }
                val siteSelectedSubtitle = textTracks.firstOrNull { it.index == curText }?.name?.lowercase()
                val subtitlesOff = curText < 0 || siteSelectedSubtitle in setOf("off", "none", "disabled")
                Text("Audio & Subtitles", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Column(Modifier.weight(1f).heightIn(max = 170.dp).verticalScroll(rememberScrollState())) {
                        Text("Audio", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        if (audioTracks.isEmpty()) Text("Default", color = FxColors.TextSecondary, fontSize = 15.sp, modifier = Modifier.padding(top = 14.dp))
                        audioTracks.forEach { opt ->
                            SheetOption(opt.name, opt.index == curAudio) {
                                val wv = webRef
                                wv?.evaluateJavascript("try{window.jwplayer().setCurrentAudioTrack(${opt.index}); setTimeout(function(){var v=document.querySelector('video'); if(v){v.muted=false; v.volume=1; v.play();}},300);}catch(e){var v=document.querySelector('video'); if(v&&v.audioTracks){for(var i=0;i<v.audioTracks.length;i++) v.audioTracks[i].enabled=(i==${opt.index}); v.play();}}", null)
                                curAudio = opt.index
                            }
                        }
                    }
                    Column(Modifier.weight(1f).heightIn(max = 170.dp).verticalScroll(rememberScrollState())) {
                        Text("Subtitles", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        SheetOption("Off", subtitlesOff) {
                            val wv = webRef; wv?.evaluateJavascript("try{window.jwplayer().setCurrentCaptions(-1)}catch(e){var v=document.querySelector('video'); if(v&&v.textTracks){for(var i=0;i<v.textTracks.length;i++) v.textTracks[i].mode='disabled';}}", null)
                            curText = -1
                        }
                        subtitleOptions.forEach { opt ->
                            SheetOption(opt.name, !subtitlesOff && opt.index == curText) {
                                val wv = webRef; wv?.evaluateJavascript("try{window.jwplayer().setCurrentCaptions(${opt.index})}catch(e){}", null)
                                curText = opt.index
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                    PlayerQualityChip("Quality ($qualityLabel)", false) { sheet = PlayerSheet.QUALITY }
                    PlayerQualityChip("Download", false) { openDownloadSheet() }
                }
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White)
                        .clickable { sheet = PlayerSheet.NONE }
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Done", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }

        if (sheet == PlayerSheet.DOWNLOAD) {
            Overlay({ if (!downloadBusy) sheet = PlayerSheet.NONE }) {
                val subtitleOptions = visibleTextTracks()
                val selectedAudio = audioTracks.getOrNull(downloadAudio)
                val selectedText = subtitleOptions.getOrNull(downloadText)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(
                    "Download quality", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                ) {
                    listOf(360, 480, 720, 1080).forEach { h ->
                        PlayerQualityChip("${h}p", downloadHeight == h) { downloadHeight = h }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Column(Modifier.weight(1f).heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
                        Text("Audio", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        if (audioTracks.isEmpty()) {
                            Text("Default", color = FxColors.TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
                        }
                        audioTracks.forEachIndexed { i, opt ->
                            SheetOption(opt.name, downloadAudio == i) { downloadAudio = i }
                        }
                    }
                    Column(Modifier.weight(1f).heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
                        Text("Subtitles", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        SheetOption("Off", downloadText < 0) { downloadText = -1 }
                        subtitleOptions.forEachIndexed { i, opt ->
                            SheetOption(
                                opt.name,
                                downloadText == i,
                            ) { downloadText = i }
                        }
                    }
                }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    if (downloadBusy) "Preparing…" else "Start download",
                    color = if (downloadBusy) Color.Black.copy(alpha = 0.5f) else Color.Black,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White)
                        .clickable(enabled = !downloadBusy) { startDownloadNow(downloadAudio, downloadText, downloadHeight) }
                        .padding(horizontal = 34.dp, vertical = 10.dp),
                )
            }
        }

        // In-player Episodes panel (episodes button) + season picker overlay.
        BackHandler(enabled = episodesOpen) {
            if (seasonPickerOpen) seasonPickerOpen = false
            else {
                episodesOpen = false
                controlsVisible = true
            }
        }
        if (episodesOpen) {
            val seasons = t?.seasons.orEmpty()
            EpisodesPanel(
                chipLabel = if (panelSeason <= 1) t?.name.orEmpty() else "${t?.name.orEmpty()} $panelSeason",
                episodes = panelEpisodes,
                loading = panelLoading,
                currentPlayId = playId,
                currentPosition = position,
                currentDuration = duration,
                progressFor = { ep -> AppState.resumeFraction(id, ep.id) ?: 0f },
                onBack = {
                    episodesOpen = false
                    seasonPickerOpen = false
                    controlsVisible = true
                },
                onChip = { seasonPickerOpen = true },
                onPlay = { idx ->
                    val ep = panelEpisodes.getOrNull(idx)
                    if (ep != null) {
                        val fromSeason = panelSeason
                        val list = panelEpisodes
                        seasonPickerOpen = false
                        episodesOpen = false
                        controlsVisible = true
                        if (ep.id != playId) switchEpisode(list, idx, fromSeason)
                    }
                },
            )
            if (seasonPickerOpen) {
                SeasonPickerOverlay(
                    titleName = t?.name.orEmpty(),
                    seasons = seasons,
                    selectedSeason = panelSeason,
                    onPick = { s ->
                        seasonPickerOpen = false
                        if (s.number != panelSeason) {
                            panelSeason = s.number
                            panelEpisodes = emptyList()
                            panelLoading = true
                            scope.launch {
                                val eps = runCatching { Repository.seasonEpisodes(id, s.id) }
                                    .getOrElse { emptyList() }
                                if (panelSeason == s.number) {
                                    panelEpisodes = eps
                                    panelLoading = false
                                }
                            }
                        }
                    },
                    onCancel = { seasonPickerOpen = false },
                )
            }
        }
    }
}

/** Real player Episodes page: back arrow, season chip, horizontal episode cards. */
@Composable
private fun EpisodesPanel(
    chipLabel: String,
    episodes: List<Episode>,
    loading: Boolean,
    currentPlayId: String?,
    currentPosition: Long,
    currentDuration: Long,
    progressFor: (Episode) -> Float,
    onBack: () -> Unit,
    onChip: () -> Unit,
    onPlay: (Int) -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Box(
            Modifier.align(Alignment.TopStart).padding(start = 2.dp).size(width = 52.dp, height = 56.dp)
                .clip(RoundedCornerShape(4.dp)).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(NfIcons.NfPlayerBack, "Navigate up", tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Row(
            Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 8.dp).height(47.dp)
                .clip(RoundedCornerShape(5.dp)).background(Color(0xFF333333))
                .clickable(onClick = onChip).padding(start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(chipLabel, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.width(16.dp))
            Icon(AppIcons.ChevronDown, "Seasons", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        LazyRow(
            modifier = Modifier.fillMaxSize().padding(top = 63.dp),
            contentPadding = PaddingValues(start = 8.dp),
        ) {
            itemsIndexed(episodes, key = { _, e -> e.id }) { index, ep ->
                EpisodePanelCard(
                    episode = ep,
                    isCurrent = ep.id == currentPlayId,
                    progress = if (ep.id == currentPlayId) {
                        if (currentDuration > 0) {
                            (currentPosition.toFloat() / currentDuration).coerceIn(0f, 1f)
                        } else 0f
                    } else progressFor(ep),
                    onClick = { onPlay(index) },
                )
            }
        }
        if (loading && episodes.isEmpty()) {
            CircularProgressIndicator(
                color = FxColors.Red,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(36.dp),
            )
        }
    }
}

@Composable
private fun EpisodePanelCard(
    episode: Episode,
    isCurrent: Boolean,
    progress: Float,
    onClick: () -> Unit,
) {
    Column(
        Modifier.width(215.dp).padding(horizontal = 10.dp).padding(top = 10.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier.width(195.dp).height(110.dp).clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF141414)),
        ) {
            AsyncImage(
                model = episode.still,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (!isCurrent) {
                Box(
                    Modifier.align(Alignment.Center).size(36.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .border(1.7.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Play, "Play Episode", tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
            if (progress > 0.001f) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(2.dp)
                        .background(FxColors.Red),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.width(195.dp), verticalAlignment = Alignment.Top) {
            Text(
                "${episode.number}. ${episode.title}",
                color = Color(0xFFE6E6E6),
                fontSize = 15.sp,
                lineHeight = 21.sp,
                letterSpacing = (-0.2).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(NfIcons.NfDownloadLine, "Download", tint = Color(0xFFE6E6E6), modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(7.dp))
        Box(Modifier.width(195.dp).height(1.dp).background(Color(0xFF292929)))
        Spacer(Modifier.height(8.dp))
        Text(
            "${episode.durationMin}m",
            color = Color(0xFFB3B3B3),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            episode.synopsis,
            color = Color(0xFFB3B3B3),
            fontSize = 13.sp,
            lineHeight = 15.5.sp,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(195.dp),
        )
    }
}

/** Season dropdown over the Episodes panel: centred season names + white X. */
@Composable
private fun SeasonPickerOverlay(
    titleName: String,
    seasons: List<Season>,
    selectedSeason: Int,
    onPick: (Season) -> Unit,
    onCancel: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.80f))
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 90.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            seasons.forEachIndexed { idx, s ->
                val selected = s.number == selectedSeason
                val label = if (s.number <= 1) titleName else "$titleName ${s.number}"
                val shade = when {
                    selected -> Color(0xFFE6E6E6)
                    idx == 1 -> Color(0xFFB3B3B3)
                    idx == 2 -> Color(0xFF9A9A9A)
                    idx == 3 -> Color(0xFF6A6A6A)
                    else -> Color(0xFF4A4A4A)
                }
                Box(
                    Modifier.width(248.dp).height(52.dp).clickable { onPick(s) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = shade,
                        fontSize = if (selected) 24.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).size(64.dp)
                .clip(CircleShape).background(Color.White).clickable(onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Close, "Cancel", tint = Color.Black, modifier = Modifier.size(26.dp))
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun HiddenPlayer(
    playId: String,
    onState: (String) -> Unit,
    onLoginRequired: () -> Unit,
    onTimeout: () -> Unit,
    onWebView: (WebView) -> Unit,
    onStream: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** True when the WebView only resolves a stream: never plays audio or video. */
    background: Boolean = false,
    /** Keep the site player's own controls visible (web-player mode). */
    siteControls: Boolean = false,
    /** NetMirror OTT code used when minting the player token. */
    ott: String = "nf",
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var h by remember { mutableStateOf<String?>(null) }
    var mintedAt by remember { mutableLongStateOf(0L) }
    var mintIssued by remember { mutableStateOf(false) }
    var ottClicked by remember { mutableStateOf(false) }
    var ottAt by remember { mutableLongStateOf(0L) }
    var mutedAt by remember { mutableLongStateOf(0L) }
    var done by remember { mutableStateOf(false) }
    var pageUrl by remember { mutableStateOf("") }
    val main = remember { Handler(Looper.getMainLooper()) }

    LaunchedEffect(playId) {
        while (!done) {
            val wv = webView
            val url = pageUrl
            val now = System.currentTimeMillis()
            // The site keeps the chosen provider in an "ott" cookie. Setting it
            // directly switches the session without driving the picker UI.
            if (wv != null && ott != "nf" && !ottClicked && url.startsWith("https://net11.cc")) {
                ottClicked = true
                ottAt = now
                wv.evaluateJavascript("try{document.cookie='ott=$ott; path=/';}catch(e){}", null)
            }
            val ottReady = ott == "nf" || (ottClicked && now - ottAt > 600)
            if (wv != null && ottReady && !mintIssued && url.startsWith("https://net11.cc") && !url.contains("/login")) {
                mintIssued = true
                mintedAt = now
                wv.evaluateJavascript(mintJs(playId, ott), null)
            }
            if (url.contains("/login") && !done) {
                done = true
                NetMirrorSession.signedIn = false
                onLoginRequired()
            }
            if (url.contains("accounts.google.com") && !done) {
                done = true
                onLoginRequired()
            }
            if (wv != null && isPlayerPage(url) && now - mutedAt > 3000) {
                mutedAt = now
                if (!siteControls) wv.evaluateJavascript(HIDE_CONTROLS_JS, null)
                wv.evaluateJavascript(POLL_JS, null)
            }
            if (background && wv != null) {
                wv.evaluateJavascript(BLOCK_PLAYBACK_JS, null)
            }
            if (mintIssued && h == null && now - mintedAt > 12_000 && !done) {
                mintIssued = false
            }
            if (isPlayerPage(url) && h == null) {
                val token = url.substringAfter("&in=", "").substringBefore("&")
                if (token.isNotBlank()) h = token
            }
            delay(500)
        }
    }

    LaunchedEffect(playId) {
        delay(60_000)
        if (!done) onTimeout()
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                if (background) {
                    // A hardware WebView can paint a video surface over the app even
                    // at 1dp; draw it in software at zero alpha so nothing shows.
                    setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                    alpha = 0f
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = background
                settings.userAgentString = NetMirrorSession.WEB_UA
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.setSupportMultipleWindows(false)
                val self = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(self, true)
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) { url?.let { pageUrl = it } }
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest,
                    ): WebResourceResponse? {
                        val u = request.url?.toString().orEmpty()
                        if (u.contains(".m3u8", ignoreCase = true)) {
                            main.post { onStream(u) }
                            if (background) {
                                // The playlist URL carries a single-use token. If the
                                // WebView also fetches it, the token is burned and the
                                // downloader's own manifest request comes back 404.
                                // In background (download-resolver) mode answer the
                                // WebView locally so only the downloader consumes it.
                                return WebResourceResponse(
                                    "application/vnd.apple.mpegurl",
                                    "utf-8",
                                    200,
                                    "OK",
                                    mapOf("Access-Control-Allow-Origin" to "*"),
                                    "#EXTM3U\n".toByteArray().inputStream(),
                                )
                            }
                        }
                        return null
                    }
                    override fun onPageFinished(view: WebView, url: String?) {
                        url?.let { pageUrl = it }
                        CookieManager.getInstance().flush()
                        if (done) return
                        if (url != null && isPlayerPage(url)) {
                            val token = url.substringAfter("&in=", "").substringBefore("&")
                            if (token.isNotBlank()) h = token
                            if (!siteControls) view.evaluateJavascript(HIDE_CONTROLS_JS, null)
                            view.evaluateJavascript(POLL_JS, null)
                        }
                    }
                }
                webChromeClient = object : WebChromeClient() {}
                addJavascriptInterface(SiteBridge(main) { out -> onState(out) }, "FlixoraBridge")
                loadUrl(NetMirrorSession.SITE_HOME)
                webView = this
                onWebView(this)
            }
        },
        onRelease = { it.stopLoading(); it.destroy() },
    )

    DisposableEffect(Unit) {
        onDispose { main.removeCallbacksAndMessages(null); webView?.stopLoading() }
    }
}

/**
 * Used by the background resolver: keeps the site player from rendering video or
 * producing audio while it fetches its manifest.
 */
private const val BLOCK_PLAYBACK_JS = """
(function(){
  try {
    if (!window.__flixBlocked) {
      window.__flixBlocked = true;
      var stop = function () {
        document.querySelectorAll('video,audio').forEach(function (m) {
          try { m.muted = true; m.volume = 0; if (!m.paused) m.pause(); } catch (e) {}
        });
      };
      try {
        HTMLMediaElement.prototype.play = function () {
          try { this.muted = true; this.volume = 0; } catch (e) {}
          return Promise.resolve();
        };
      } catch (e) {}
      setInterval(stop, 250);
    }
  } catch (e) {}
})();
"""

private fun fmt(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

private fun trim(f: Float) = if (f % 1f == 0f) f.toInt().toString() else f.toString()

@Composable
private fun Overlay(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(0.8f)
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF141414))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
        Icon(
            AppIcons.Close, "Close", tint = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(24.dp).size(30.dp).clickable(onClick = onDismiss),
        )
    }
}

@Composable
private fun SheetOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(26.dp)) { if (selected) Icon(AppIcons.Check, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
        Text(
            label,
            color = if (selected) Color.White else FxColors.TextSecondary,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
private fun BottomAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun SeekBar(fraction: Float, buffered: Float, onSeek: (Float) -> Unit, modifier: Modifier = Modifier) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = (dragging ?: fraction).coerceIn(0f, 1f)
    Canvas(
        modifier.height(32.dp).pointerInput(Unit) { detectTapGestures { onSeek((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) { detectHorizontalDragGestures(onDragStart = { dragging = (it.x / size.width).coerceIn(0f, 1f) }, onDragEnd = { dragging?.let(onSeek); dragging = null }, onDragCancel = { dragging = null }) { change, _ -> dragging = (change.position.x / size.width).coerceIn(0f, 1f) } },
    ) {
        // Real phone frame: 4 dp #666 track, red fill, 22 dp red knob.
        val y = size.height / 2
        val h = 4.dp.toPx()
        drawRoundRect(Color(0xFF666666), Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h))
        drawRoundRect(FxColors.Red, Offset(0f, y - h / 2), Size(size.width * shown, h), CornerRadius(h))
        drawCircle(FxColors.Red, (if (dragging != null) 12.dp else 11.dp).toPx(), Offset(size.width * shown, y))
    }
}

