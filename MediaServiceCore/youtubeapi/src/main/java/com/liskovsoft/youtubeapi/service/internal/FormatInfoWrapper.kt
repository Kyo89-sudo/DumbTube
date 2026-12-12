package com.liskovsoft.youtubeapi.service.internal

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.app.AppService
import com.liskovsoft.youtubeapi.app.PoTokenGate
import com.liskovsoft.youtubeapi.app.ReloadPlaybackGate
import com.liskovsoft.youtubeapi.common.helpers.AppClient
import com.liskovsoft.youtubeapi.innertube.InnertubeService
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.service.data.YouTubeMediaItemFormatInfo
import com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService

internal object FormatInfoWrapper {
    private enum class ProviderType { INNERTUBE, LEGACY }
    // DumbTube: small LRU cache instead of a single entry (next video preload no longer evicts the current one)
    private const val CACHE_SIZE = 5
    // FIX (DumbTube): isCacheActual() doesn't look at the streams' lifetime. With more than one entry an old one
    // (a video watched a while ago) could be reused: expired urls (404) or a stale SABR config (SABR errors).
    private const val CACHE_MAX_AGE_MS = 15 * 60 * 1_000L
    private const val CACHE_EXPIRE_MARGIN_MS = 10 * 60 * 1_000L
    private val mFormatInfoCache = object : LinkedHashMap<String, MediaItemFormatInfo>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MediaItemFormatInfo>?): Boolean = size > CACHE_SIZE
    }
    private val mInnertubeProvider: (AppClient, String, String?) -> MediaItemFormatInfo? =
        { client, videoId, clickTrackingParams -> getFormatInfoInnertube(client, videoId, clickTrackingParams) }
    private val mLegacyProvider: (AppClient, String, String?) -> MediaItemFormatInfo? =
        { client, videoId, clickTrackingParams -> getFormatInfoLegacy(client, videoId, clickTrackingParams) }
    private val lock = Any()
    private val CLIENT_LIST = arrayOf(
        Pair(AppClient.TV, ProviderType.LEGACY), // Supports auth. Fixes "please sign in" bug! (the best for Premium users)
        Pair(AppClient.TV_SAMSUNG, ProviderType.LEGACY), // Supports auth. Still contains DASH formats
        Pair(AppClient.VISIONOS, ProviderType.LEGACY), // no url formats
        Pair(AppClient.TV_DOWNGRADED, ProviderType.LEGACY), // works with old UAs like old Cobalt and old Xbox (non-tcl players)
        Pair(AppClient.WEB, ProviderType.INNERTUBE), // Fix video clip blocked in current location
        Pair(AppClient.WEB_EMBED, ProviderType.LEGACY), // Restricted (18+) videos (not working)
        //AppClient.ANDROID_REEL, // doesn't require pot and cipher (hangs on all engines)
        Pair(AppClient.WEB_SAFARI, ProviderType.LEGACY),
        Pair(AppClient.IOS, ProviderType.LEGACY),
        Pair(AppClient.GEO, ProviderType.LEGACY), // Fix video clip blocked in current location
        Pair(AppClient.MWEB, ProviderType.LEGACY), // single audio language
        //AppClient.TV_LEGACY,
        //AppClient.TV_EMBED, // single audio language
        Pair(AppClient.ANDROID_VR, ProviderType.LEGACY), // doesn't require pot and cipher (often hangs?)
        //AppClient.TV_SIMPLY, // hangs?
        //AppClient.ANDROID_SDK_LESS, // doesn't require pot (hangs on Cronet!)
    )
    private var mActualClient: Pair<AppClient, ProviderType>? = null
    private var mNextClient: Pair<AppClient, ProviderType>? = null
    private var mIsUnplayable: Boolean = false

    @JvmStatic
    fun getFormatInfo(videoId: String?, clickTrackingParams: String?): MediaItemFormatInfo? {
        if (videoId == null)
            return null

        try {
            synchronized(lock) {
                //videoId = "K04WmBtVsOs"; // the testing video: Memories of Memories

                val cachedFormatInfo = getCachedFormatInfo(videoId)

                if (cachedFormatInfo != null) {
                    android.util.Log.i("DumbStart", "dati dalla cache")
                    return cachedFormatInfo
                }

                val signStart = android.os.SystemClock.elapsedRealtime()
                checkSigned()
                android.util.Log.i("DumbStart", "controllo account: ${android.os.SystemClock.elapsedRealtime() - signStart} ms")

                val formatInfo = firstPlayable(videoId, clickTrackingParams)

                mIsUnplayable = formatInfo?.isUnplayable ?: true

                setCachedFormatInfo(formatInfo, clickTrackingParams)

                return formatInfo
            }
        } finally {
            ReloadPlaybackGate.reset(videoId)
        }
    }

    @JvmStatic
    fun switchNextClient(force: Boolean) {
        // Try to reset pot cache for the last video
        if (!force && !mIsUnplayable && (mActualClient?.let { PoTokenGate.resetCache(it.first) } ?: false)) {
            return
        }

        // And last, try to switch the client
        switchNextClientInt()
    }

    @JvmStatic
    fun resetClient() {
        resetClientInt()
        PoTokenGate.resetCache()
    }

    @JvmStatic
    fun invalidateCache() {
        synchronized(mFormatInfoCache) {
            mFormatInfoCache.clear()
        }
    }

    @JvmStatic
    fun switchNextSubtitle() {
        getVideoInfoService().switchNextSubtitle()
    }

    @JvmStatic
    fun allowRestrictedVideos(allow: Boolean) {
        getVideoInfoService().allowRestrictedVideos(allow)
    }

    @JvmStatic
    fun syncWithAuthInfoIfNeeded(formatInfo: MediaItemFormatInfo?) {
        if (formatInfo == null) {
            return
        }

        if (shouldBeSynced(formatInfo) && !formatInfo.isSynced()) {
            val videoInfo = getVideoInfoService().getAuthVideoInfo(formatInfo.getVideoId(), formatInfo.getClickTrackingParams())
            formatInfo.sync(YouTubeMediaItemFormatInfo.from(videoInfo))
        }

        if (shouldBeSynced(formatInfo)) { // still not synced
            throw IllegalStateException("Update history error: the format should be synced first")
        }
    }

    private fun shouldBeSynced(formatInfo: MediaItemFormatInfo): Boolean {
        return !formatInfo.isAuth() && !formatInfo.isUnplayable() && getSignInService().isSigned
    }

    private fun firstPlayable(videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        return firstInfoWith(videoId, clickTrackingParams) { !it.isUnplayable() }
            ?: firstInfoWith(videoId, clickTrackingParams) { it.urlFormats != null } // fallback to regular formats (480p)
            ?: firstInfoWith(videoId, clickTrackingParams) { true } // fallback to error result
    }

    private fun firstInfoWith(videoId: String, clickTrackingParams: String?, infoTester: (MediaItemFormatInfo) -> Boolean): MediaItemFormatInfo? {
        val beginClient = getClient()
        var nextClient = beginClient

        do {
            // NOTE: History fix. CPN should be unique per each /player fetch
            AppService.instance().resetClientPlaybackNonce()

            val clientStart = android.os.SystemClock.elapsedRealtime()
            val result = getProvider(nextClient)(nextClient.first, videoId, clickTrackingParams)
            val ok = result != null && infoTester(result)
            android.util.Log.i("DumbStart", "client ${nextClient.first}: ${android.os.SystemClock.elapsedRealtime() - clientStart} ms ${if (ok) "OK" else "fallito"}")

            if (ok) {
                persistRecentTypeIfNeeded(nextClient, result)
                return result
            }

            nextClient = Helpers.getNextValue(CLIENT_LIST, nextClient)
        } while (nextClient != beginClient)

        return null
    }

    private fun getProvider(client: Pair<AppClient, ProviderType>): (AppClient, String, String?) -> MediaItemFormatInfo? {
        return if (client.second == ProviderType.INNERTUBE)
            mInnertubeProvider
        else
            mLegacyProvider
    }

    private fun getFormatInfoInnertube(client: AppClient, videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        return InnertubeService.createFormatInfo(client, videoId)
    }

    private fun getFormatInfoLegacy(client: AppClient, videoId: String, clickTrackingParams: String?): MediaItemFormatInfo? {
        val videoInfo = getVideoInfoService().getVideoInfo(client, videoId, clickTrackingParams)

        return YouTubeMediaItemFormatInfo.from(videoInfo)
    }

    private fun getCachedFormatInfo(videoId: String?): MediaItemFormatInfo? {
        if (videoId == null)
            return null

        synchronized(mFormatInfoCache) {
            val cached = mFormatInfoCache[videoId] ?: return null

            val nowMs = System.currentTimeMillis()
            val expireMs = cached.getStreamsExpireTimeMs()
            val isTooOld = nowMs - cached.getCreatedTimeMs() > CACHE_MAX_AGE_MS
            val isExpiring = expireMs > 0 && nowMs > expireMs - CACHE_EXPIRE_MARGIN_MS

            if (!cached.isCacheActual() || isTooOld || isExpiring) {
                mFormatInfoCache.remove(videoId)
                return null
            }

            return cached
        }
    }

    private fun setCachedFormatInfo(formatInfo: MediaItemFormatInfo?, clickTrackingParams: String?) {
        val videoId = formatInfo?.getVideoId() ?: return

        synchronized(mFormatInfoCache) {
            if (formatInfo.isUnplayable()) {
                mFormatInfoCache.remove(videoId)
                return
            }

            formatInfo.setClickTrackingParams(clickTrackingParams)
            mFormatInfoCache[videoId] = formatInfo
        }
    }

    private fun checkSigned() {
        getSignInService().checkAuth()
    }

    private fun getSignInService(): YouTubeSignInService {
        return YouTubeSignInService.instance()
    }

    private fun getVideoInfoService(): VideoInfoService {
        return VideoInfoService.instance()
    }

    private fun getData(): MediaServiceData {
        return MediaServiceData.instance()
    }

    // FIX (DumbTube): the working client was persisted but never used again.
    // Every video (and every app start) began from CLIENT_LIST[0] and walked through the failing clients first.
    private fun getClient(): Pair<AppClient, ProviderType> {
        return mNextClient ?: mActualClient ?: restoreClient()?.also { mActualClient = it } ?: CLIENT_LIST[0]
    }

    private fun restoreClient(): Pair<AppClient, ProviderType>? {
        if (!GlobalPreferences.isInitialized()) {
            return null
        }

        val ordinal = getData().clientType

        return CLIENT_LIST.firstOrNull { it.first.ordinal == ordinal }
    }

    @JvmStatic
    fun getActualClient(): AppClient {
        return getClient().first
    }

    private fun switchNextClientInt() {
        mNextClient = Helpers.getNextValue(CLIENT_LIST, mActualClient)
    }

    private fun resetClientInt() {
        mNextClient = null
        mActualClient = CLIENT_LIST[0]
        persistClient()
    }

    private fun persistClient() {
        if (!GlobalPreferences.isInitialized()) {
            return;
        }

        val appClient = mActualClient?.first

        val ordinal = appClient?.ordinal ?: -1

        if (getData().clientType != ordinal)
            getData().clientType = ordinal
    }

    private fun persistRecentTypeIfNeeded(client: Pair<AppClient, ProviderType>, videoInfo: MediaItemFormatInfo?) {
        if (videoInfo == null || videoInfo.isUnplayable()) {
            return
        }

        // DumbTube: a forced client switch that failed must not be retried on the next video
        if (client == mActualClient) {
            mNextClient = null
            return
        }

        mActualClient = client
        mNextClient = null // DumbTube: start the next video from the client that just worked
        persistClient()
    }
}