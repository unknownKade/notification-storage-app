package io.github.unknownkade.notificationstorage.capture

import android.app.PendingIntent
import android.app.Person
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes every key and value of `Notification.extras` to JSON, for building per-app
 * deep-link adapters later (spec section 2 and 3.2).
 *
 * Plain values become JSON values. Objects that can't be represented directly become an object
 * with a `_type` field and whatever useful fields they expose; an [Intent], for example, keeps
 * its `intent:` URI, which is what adapter research needs. Nothing here throws: a value that
 * fails to read is recorded as `{"_error": ...}`.
 */
object ExtrasJson {
    private const val MAX_DEPTH = 8
    private const val MAX_STRING = 20_000
    private const val MAX_ITEMS = 500

    fun toJson(extras: Bundle?): String = try {
        bundleToJson(extras ?: Bundle.EMPTY, depth = 0).toString()
    } catch (e: Exception) {
        // keySet() unparcels the bundle, which fails if the app put a class we can't load.
        JSONObject().put("_error", e.javaClass.name + ": " + e.message).toString()
    }

    private fun bundleToJson(bundle: Bundle, depth: Int): JSONObject {
        val json = JSONObject()
        for (key in bundle.keySet().sorted()) {
            val value = try {
                @Suppress("DEPRECATION")
                valueToJson(bundle.get(key), depth + 1)
            } catch (e: Exception) {
                JSONObject().put("_error", e.javaClass.name + ": " + e.message)
            }
            json.put(key, value)
        }
        return json
    }

    private fun valueToJson(value: Any?, depth: Int): Any {
        if (value == null) return JSONObject.NULL
        if (depth > MAX_DEPTH) return typed(value, "_truncated" to true)
        return when (value) {
            is Boolean, is Int, is Long, is Short, is Byte -> value
            is Float -> if (value.isFinite()) value.toDouble() else value.toString()
            is Double -> if (value.isFinite()) value else value.toString()
            is Char -> value.toString()
            is CharSequence -> value.toString().take(MAX_STRING)
            is Bundle -> bundleToJson(value, depth)
            is Array<*> -> iterableToJson(value.asIterable(), depth)
            is Collection<*> -> iterableToJson(value, depth)
            is IntArray -> iterableToJson(value.asIterable(), depth)
            is LongArray -> iterableToJson(value.asIterable(), depth)
            is FloatArray -> iterableToJson(value.asIterable(), depth)
            is DoubleArray -> iterableToJson(value.asIterable(), depth)
            is BooleanArray -> iterableToJson(value.asIterable(), depth)
            is CharArray -> String(value).take(MAX_STRING)
            is ByteArray -> typed(value, "length" to value.size)
            is Bitmap -> typed(value, "width" to value.width, "height" to value.height)
            is Icon -> iconToJson(value)
            is Uri -> typed(value, "value" to value.toString())
            is Intent -> typed(value, "uri" to value.toUri(Intent.URI_INTENT_SCHEME))
            is PendingIntent -> typed(
                value,
                "creatorPackage" to value.creatorPackage,
                "isActivity" to value.isActivity,
            )
            is Person -> typed(
                value,
                "name" to value.name?.toString(),
                "key" to value.key,
                "uri" to value.uri,
                "isBot" to value.isBot,
                "isImportant" to value.isImportant,
            )
            else -> typed(value, "value" to value.toString().take(MAX_STRING))
        }
    }

    private fun iterableToJson(items: Iterable<*>, depth: Int): JSONArray {
        val array = JSONArray()
        for ((index, item) in items.withIndex()) {
            if (index >= MAX_ITEMS) {
                array.put(JSONObject().put("_truncated", true))
                break
            }
            array.put(valueToJson(item, depth + 1))
        }
        return array
    }

    private fun iconToJson(icon: Icon): JSONObject {
        val fields = mutableListOf<Pair<String, Any?>>("iconType" to icon.type)
        when (icon.type) {
            Icon.TYPE_RESOURCE -> {
                fields += "resPackage" to icon.resPackage
                fields += "resId" to icon.resId
            }
            Icon.TYPE_URI, Icon.TYPE_URI_ADAPTIVE_BITMAP -> fields += "uri" to icon.uri.toString()
        }
        return typed(icon, *fields.toTypedArray())
    }

    private fun typed(value: Any, vararg fields: Pair<String, Any?>): JSONObject {
        val json = JSONObject().put("_type", value.javaClass.name)
        for ((name, field) in fields) json.put(name, field ?: JSONObject.NULL)
        return json
    }
}
