package systems.ajax.airsavecontinuoustests

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Component
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.Base64

@Component
internal class AirSaveClient(
    private val props: AirSaveProperties,
    private val objectMapper: ObjectMapper,
) {
    private val httpClient = HttpClient.newHttpClient()
    private val baseUrl = props.targetServerBase

    private val mobileHeaders = mapOf(
        "osType" to "Browser",
        "osVersion" to "Chrome 145.0.0.0",
        "appVersion" to "6.4.2",
    )

    private val adminHeaders: Map<String, String> by lazy {
        if (props.adminUser.isNotEmpty() && props.adminPass.isNotEmpty()) {
            val credentials = Base64.getEncoder()
                .encodeToString("${props.adminUser}:${props.adminPass}".toByteArray())
            mapOf("authorization" to "Basic $credentials")
        } else emptyMap()
    }

    fun createUser(token: String, deviceId: String/*, regionId: Long*/): String {
        val res = fetchJson(
            "$baseUrl/api/v3/mobile/users",
            method = "POST",
            body = mapOf(
                "notificationToken" to mapOf("type" to "FIREBASE", "token" to token),
                "deviceId" to deviceId
            ),
            headers = mobileHeaders,
        )
        check(res.ok && res.json?.get("userId") != null) {
            "Create user failed: HTTP ${res.status} ${res.json}"
        }
        return res.json!!["userId"].toString()
    }

    fun updateToken(userId: String, token: String): HttpResult =
        fetchJson(
            "$baseUrl/api/v3/mobile/users/${userId.urlEncode()}",
            method = "PUT",
            body = mapOf("type" to "FIREBASE", "token" to token),
            headers = mobileHeaders,
        )

    fun getSubscriptions(userId: String): List<Map<String, Any?>>? {
        val res = fetchJson(
            "$baseUrl/api/v3/mobile/users/${userId.urlEncode()}/subscriptions",
            headers = mobileHeaders,
        )
        if (!res.ok) return null
        @Suppress("UNCHECKED_CAST")
        return res.json?.get("subscriptions") as? List<Map<String, Any?>>
    }

    fun addSubscription(userId: String, regionId: Long) {
        val res = fetchJson(
            "$baseUrl/api/v3/mobile/users/${userId.urlEncode()}/subscriptions/DEFAULT/${
                regionId.toString().urlEncode()
            }",
            method = "PUT",
            headers = mobileHeaders,
        )
        check(res.ok) { "Add subscription failed: HTTP ${res.status} ${res.json}" }
    }

    fun deleteSubscription(userId: String, regionId: Long) {
        fetchJson(
            "$baseUrl/api/v3/mobile/users/${userId.urlEncode()}/subscriptions/DEFAULT/${
                regionId.toString().urlEncode()
            }",
            method = "DELETE",
            headers = mobileHeaders,
        )
    }

    fun setAlarmStatus(regionId: Long, on: Boolean) {
        val res = fetchJson(
            "$baseUrl/api/admin/alarm",
            method = "POST",
            body = mapOf("regionId" to regionId, "alarmStatus" to if (on) "ON" else "OFF"),
            headers = adminHeaders,
        )
        if (on) check(res.ok) { "Alarm ON failed: HTTP ${res.status} ${res.json}" }
    }

    data class HttpResult(val status: Int, val ok: Boolean, val json: Map<String, Any?>?)

    private fun fetchJson(
        url: String,
        method: String = "GET",
        body: Any? = null,
        headers: Map<String, String> = emptyMap(),
    ): HttpResult {
        val bodyBytes = body?.let { objectMapper.writeValueAsBytes(it) }
        val builder = HttpRequest.newBuilder(URI.create(url))
            .method(
                method,
                bodyBytes?.let { HttpRequest.BodyPublishers.ofByteArray(it) }
                    ?: HttpRequest.BodyPublishers.noBody()
            )
        if (bodyBytes != null) builder.header("Content-Type", "application/json")
        headers.forEach { (k, v) -> builder.header(k, v) }

        val response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString())
        val json = try {
            if (response.body().isNotEmpty()) {
                @Suppress("UNCHECKED_CAST")
                objectMapper.readValue(response.body(), Map::class.java) as Map<String, Any?>
            } else null
        } catch (_: Exception) {
            mapOf("raw" to response.body())
        }
        return HttpResult(response.statusCode(), response.statusCode() in 200..299, json)
    }

    private fun String.urlEncode(): String = URLEncoder.encode(this, "UTF-8")
}
