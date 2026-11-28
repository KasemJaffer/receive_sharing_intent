package com.kasem.receive_sharing_intent

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
import android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
import android.net.Uri
import android.os.Parcelable
import android.os.Build
import android.util.Log
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.MethodChannel.MethodCallHandler
import io.flutter.plugin.common.MethodChannel.Result
import io.flutter.plugin.common.PluginRegistry.NewIntentListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLConnection

private const val MESSAGES_CHANNEL = "receive_sharing_intent/messages"
private const val EVENTS_CHANNEL_MEDIA = "receive_sharing_intent/events-media"
private const val EVENTS_CHANNEL_TEXT = "receive_sharing_intent/events-text"

class ReceiveSharingIntentPlugin : FlutterPlugin, ActivityAware, MethodCallHandler,
        EventChannel.StreamHandler, NewIntentListener {

    private var initialMedia: JSONArray? = null
    private var latestMedia: JSONArray? = null

    private var eventSinkMedia: EventChannel.EventSink? = null

    private var binding: ActivityPluginBinding? = null
    private lateinit var applicationContext: Context

    private fun setupCallbackChannels(binaryMessenger: BinaryMessenger) {
        val mChannel = MethodChannel(binaryMessenger, MESSAGES_CHANNEL)
        mChannel.setMethodCallHandler(this)

        val eChannelMedia = EventChannel(binaryMessenger, EVENTS_CHANNEL_MEDIA)
        eChannelMedia.setStreamHandler(this)

        val eChannelText = EventChannel(binaryMessenger, EVENTS_CHANNEL_TEXT)
        eChannelText.setStreamHandler(this)
    }

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        applicationContext = binding.applicationContext
        setupCallbackChannels(binding.binaryMessenger)
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
    }

    override fun onListen(arguments: Any?, events: EventChannel.EventSink) {
        eventSinkMedia = events
    }

    override fun onCancel(arguments: Any?) {
        eventSinkMedia = null
    }

    override fun onMethodCall(call: MethodCall, result: Result) {
        when (call.method) {
            "getInitialMedia" -> result.success(initialMedia?.toString())
            "reset" -> {
                initialMedia = null
                latestMedia = null
                result.success(null)
            }

            else -> result.notImplemented()
        }
    }

    private fun handleIntent(intent: Intent, initial: Boolean) {
        when {
            // Sharing or opening media (image, video, text, file, URL)
            intent.action == Intent.ACTION_VIEW
                    || intent.action == Intent.ACTION_SEND
                    || intent.action == Intent.ACTION_SEND_MULTIPLE -> {
                val value = getMediaUris(intent)
                if (initial) initialMedia = value
                latestMedia = value
                eventSinkMedia?.success(latestMedia?.toString())
            }

            // Opening an email contact (mailto:)
            intent.action == Intent.ACTION_SENDTO
                    && intent.scheme?.startsWith("mailto") == true -> {
                val value = JSONArray(
                        listOf(JSONObject()
                                .put("path", intent.data?.schemeSpecificPart)
                                .put("type", MediaType.MAILTO.value)
                                .put("isFile", false))
                )
                if (initial) initialMedia = value
                latestMedia = value
                eventSinkMedia?.success(latestMedia?.toString())
            }
        }
    }

    private fun getMediaUris(intent: Intent?): JSONArray? {
        if (intent == null) return null

        val objects = when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri != null && (uri.scheme == "content" || uri.scheme == "file")) {
                    toJsonObjects(uri, null, intent.type)
                } else {
                    listOfNotNull(urlJsonObject(intent.dataString))
                }
            }

            Intent.ACTION_SEND -> {
                val uri = intent.parcelable<Uri>(Intent.EXTRA_STREAM)
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                toJsonObjects(uri, text, intent.type)
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = intent.parcelableArrayList<Uri>(Intent.EXTRA_STREAM)
                val mimeTypes = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)

                if (uris.isNullOrEmpty()) {
                    toJsonObjects(null, text, intent.type)
                } else {
                    val result = mutableListOf<JSONObject>()
                    uris.forEachIndexed { index, uri ->
                        result += toJsonObjects(uri, null, mimeTypes?.getOrNull(index) ?: intent.type)
                    }
                    if (!text.isNullOrEmpty()) {
                        result += textJsonObject(text, "text/plain")
                    }
                    result
                }
            }

            else -> emptyList()
        }

        return if (objects.isEmpty()) null else JSONArray(objects)
    }

    // A share can contain a file and text at the same time (for example a link
    // preview). Keep both instead of dropping the text when a file is present.
    private fun toJsonObjects(uri: Uri?, text: String?, mimeType: String?): List<JSONObject> {
        val result = mutableListOf<JSONObject>()

        if (uri != null) {
            val path = FileDirectory.getReadablePath(applicationContext, uri)
            if (path != null) {
                result += fileJsonObject(path, mimeType)
            } else {
                // Do not silently drop an item the app could not read. The Dart
                // side receives the original uri with type "unreadable".
                result += JSONObject()
                        .put("path", uri.toString())
                        .put("type", MediaType.UNREADABLE.value)
                        .put("mimeType", mimeType)
                        .put("isFile", false)
            }
        }

        if (!text.isNullOrEmpty()) {
            // When a file is present, the text is a separate text item, not the
            // file's mime type (some apps send text/plain for a .txt file).
            result += textJsonObject(text, if (uri != null) "text/plain" else mimeType)
        }

        return result
    }

    private fun fileJsonObject(path: String, mimeType: String?): JSONObject {
        val resolvedMimeType = mimeType ?: URLConnection.guessContentTypeFromName(path)
        val type = MediaType.fromMimeType(resolvedMimeType, isFile = true)
        val (thumbnail, duration) = getThumbnailAndDuration(path, type)
        return JSONObject()
                .put("path", path)
                .put("type", type.value)
                .put("mimeType", resolvedMimeType)
                .put("thumbnail", thumbnail)
                .put("duration", duration)
                .put("isFile", true)
    }

    private fun textJsonObject(text: String, mimeType: String?): JSONObject {
        return JSONObject()
                .put("path", text)
                .put("type", MediaType.TEXT.value)
                .put("mimeType", mimeType ?: "text/plain")
                .put("isFile", false)
    }

    private fun urlJsonObject(url: String?): JSONObject? {
        if (url.isNullOrEmpty()) return null
        return JSONObject()
                .put("path", url)
                .put("type", MediaType.URL.value)
                .put("isFile", false)
    }

    // Get video thumbnail and duration. A video that cannot be decoded is
    // shared without them instead of aborting the whole share.
    private fun getThumbnailAndDuration(path: String, type: MediaType): Pair<String?, Long?> {
        if (type != MediaType.VIDEO) return Pair(null, null)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val duration = retriever.extractMetadata(METADATA_KEY_DURATION)?.toLongOrNull()
            val bitmap = retriever.getScaledFrameAtTime(-1, OPTION_CLOSEST_SYNC, 360, 360)
            if (bitmap == null) {
                Pair(null, duration)
            } else {
                val targetFile = File(applicationContext.cacheDir, "${File(path).name}.png")
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bitmap.recycle()
                Pair(targetFile.path, duration)
            }
        } catch (e: Exception) {
            Log.w("ReceiveSharingIntent", "Cannot read video metadata: ${e.javaClass.simpleName}")
            Pair(null, null)
        } finally {
            retriever.release()
        }
    }

    enum class MediaType(val value: String) {
        IMAGE("image"),
        VIDEO("video"),
        TEXT("text"),
        FILE("file"),
        URL("url"),
        PDF("pdf"),
        CONTACT("contact"),
        CALENDAR("calendar"),
        CALENDAR_TEXT("calendarText"),
        VCALENDAR("vcalendar"),
        MAILTO("mailto"),

        /** A shared uri the app could not read; `path` holds the original uri. */
        UNREADABLE("unreadable");

        companion object {
            fun fromMimeType(mimeType: String?, isFile: Boolean = false): MediaType {
                val m = mimeType?.lowercase()
                return when {
                    m == "application/pdf" || m == "com.adobe.pdf" -> PDF
                    m == "text/x-vcard" || m == "text/vcard" || m == "public.vcard" -> CONTACT
                    m == "text/calendar" -> CALENDAR_TEXT
                    m == "text/x-vcalendar" -> VCALENDAR
                    m == "public.ics" -> CALENDAR
                    m?.startsWith("image") == true -> IMAGE
                    m?.startsWith("video") == true -> VIDEO
                    // A file whose mime type is text/plain is still a file.
                    !isFile && m?.startsWith("text") == true -> TEXT
                    else -> FILE
                }
            }
        }
    }

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        this.binding = binding
        binding.addOnNewIntentListener(this)
        handleIntent(binding.activity.intent, true)
    }

    override fun onDetachedFromActivityForConfigChanges() {
        binding?.removeOnNewIntentListener(this)
    }

    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) {
        this.binding = binding
        binding.addOnNewIntentListener(this)
    }

    override fun onDetachedFromActivity() {
        binding?.removeOnNewIntentListener(this)
    }

    override fun onNewIntent(intent: Intent): Boolean {
        handleIntent(intent, false)
        return false
    }

    inline fun <reified T : Parcelable> Intent.parcelable(key: String): T? = when {
        Build.VERSION.SDK_INT >= 33 -> getParcelableExtra(key, T::class.java)
        else -> @Suppress("DEPRECATION") getParcelableExtra(key) as? T
    }

    inline fun <reified T : Parcelable> Intent.parcelableArrayList(key: String): ArrayList<T>? = when {
        Build.VERSION.SDK_INT >= 33 -> getParcelableArrayListExtra(key, T::class.java)
        else -> @Suppress("DEPRECATION") getParcelableArrayListExtra(key)
    }
}
