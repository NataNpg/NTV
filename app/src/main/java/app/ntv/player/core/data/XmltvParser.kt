package app.ntv.player.core.data

import android.util.Xml
import app.ntv.player.core.model.EpgProgram
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.xmlpull.v1.XmlPullParser

object XmltvParser {
    private val formats = listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmmss", "yyyyMMddHHmm Z")

    private fun parseTime(raw: String): Long? {
        val s = raw.trim()
        for (f in formats) {
            val fmt = SimpleDateFormat(f, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            runCatching { return fmt.parse(s)?.time ?: return@runCatching }
        }
        return null
    }

    fun parse(input: InputStream, wantedChannelIds: Set<String>, maxPrograms: Int = 60000): Map<String, List<EpgProgram>> {
        val result = hashMapOf<String, MutableList<EpgProgram>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        var count = 0
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && count < maxPrograms) {
            if (event == XmlPullParser.START_TAG && parser.name == "programme") {
                val channel = parser.getAttributeValue(null, "channel") ?: ""
                if (channel in wantedChannelIds) {
                    val start = parseTime(parser.getAttributeValue(null, "start") ?: "")
                    val stop = parseTime(parser.getAttributeValue(null, "stop") ?: "")
                    if (start != null && stop != null) {
                        var title = ""
                        var desc: String? = null
                        var depth = 1
                        while (depth > 0) {
                            val ev = parser.next()
                            if (ev == XmlPullParser.START_TAG) {
                                depth++
                                when (parser.name) {
                                    "title" -> title = parser.nextText().also { depth-- }
                                    "desc" -> desc = parser.nextText().also { depth-- }
                                }
                            } else if (ev == XmlPullParser.END_TAG) depth--
                        }
                        result.getOrPut(channel) { mutableListOf() }
                            .add(EpgProgram(channel, title, start, stop, desc))
                        count++
                    }
                }
            }
            event = parser.next()
        }
        return result
    }
}