package pl.emoaitab.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import android.util.Xml
import org.xmlpull.v1.XmlPullParser

class NewsClient {
    fun fetch(region: String): JSONObject {
        require(region == "PL" || region == "WORLD")
        val endpoint = "https://www.rmf24.pl/fakty/" + (if (region == "PL") "polska" else "swiat") + "/feed"
        val connection = URL(endpoint).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8000
            connection.readTimeout = 10000
            require(connection.responseCode == 200)
            val bytes = connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(out.size() + count <= 524288)
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            }
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            parser.setInput(bytes.inputStream(), null)
            val items = JSONArray()
            var item: JSONObject? = null
            var field: String? = null
            var value = StringBuilder()
            while (items.length() < 6) {
                val event = parser.nextToken()
                require(event != XmlPullParser.DOCDECL)
                if (event == XmlPullParser.END_DOCUMENT) break
                if (event == XmlPullParser.START_TAG) {
                    if (parser.name == "item") item = JSONObject()
                    else if (item != null && parser.name in listOf("title", "pubDate", "link")) {
                        field = parser.name
                        value = StringBuilder()
                    }
                } else if (event == XmlPullParser.TEXT || event == XmlPullParser.CDSECT) {
                    if (field != null && value.length < 1000) value.append(parser.text.take(1000 - value.length))
                } else if (event == XmlPullParser.END_TAG) {
                    if (parser.name == field) {
                        val key = when (field) { "pubDate" -> "published"; "link" -> "url"; else -> "title" }
                        item?.put(key, value.toString())
                        field = null
                    }
                    if (parser.name == "item") {
                        if (item?.optString("title")?.isNotBlank() == true) items.put(item)
                        item = null
                    }
                }
            }
            require(items.length() > 0)
            return JSONObject().put("source", "RMF24").put("source_url", endpoint).put("region", region).put("headlines", items)
                .put("limitations", "Tylko nagłówki RSS. Nie dopowiadaj szczegółów artykułów. Podaj datę i źródło, oddziel opinię od faktu.")
        } finally { connection.disconnect() }
    }
}
