package systems.ajax.airsavecontinuoustests

import com.fasterxml.jackson.databind.ObjectMapper
import com.microsoft.playwright.TimeoutError
import org.awaitility.kotlin.await
import org.awaitility.kotlin.untilNotNull
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import systems.ajax.airsavecontinuoustests.monitoring.MetricsService
import systems.ajax.airsavecontinuoustests.sqs.SqsVerifier
import java.time.Duration
import java.util.concurrent.CompletableFuture

@Service
internal class RunnerService(
    private val browserProps: BrowserProperties,
    private val testDataProps: TestDataProperties,
    private val client: AirSaveClient,
    private val metrics: MetricsService,
    private val objectMapper: ObjectMapper,
    @param:Value("\${server.port:8000}")
    private val serverPort: Int,
    private val sqsVerifier: SqsVerifier?,
) {

    fun runOnce(): TestRunResult {
        PlaywrightSession.create(browserProps, serverPort).use { session ->
            val regionId = testDataProps.regionId
            var userId = testDataProps.userId

            try {
                val token = session.awaitFcmToken()
                userId = updateTokenOrCreateUser(token)
                client.addSubscription(userId, regionId)
                awaitSubscription(userId, regionId)

                sqsVerifier?.runCatching { drainQueue(regionId) }
                    ?.onFailure { LOG.warn("Failed to drain SQS queue", it) }

                val sqsFuture = startSqsPolling(regionId)

                val (receipt, sentAt) = awaitPushAfterAlarm(session, regionId)
                val pushLatencyMs = extractPushLatency(receipt, sentAt)
                metrics.recordPushReceived()
                metrics.recordPushLatency(pushLatencyMs)

                val sqsResult = sqsFuture?.let { collectSqsResult(it, sentAt) }
                val sqsReceived = sqsResult?.received ?: false

                return TestRunResult(
                    success = sqsReceived,
                    userId = userId,
                    regionId = regionId,
                    pushLatencyMs = pushLatencyMs,
                    pushPayload = receipt["payload"],
                    sqsReceived = sqsReceived,
                    sqsLatencyMs = sqsResult?.latencyMs,
                    sqsPayload = sqsResult?.payload,
                )
            } catch (e: Exception) {
                LOG.error("Test run failed for region {}", regionId, e)
                return TestRunResult(
                    success = false,
                    userId = userId,
                    regionId = regionId,
                    pushLatencyMs = null,
                    pushPayload = null,
                    sqsReceived = false,
                    sqsLatencyMs = null,
                    sqsPayload = null,
                    error = "${e.javaClass.simpleName}: ${e.message}",
                )
            } finally {
                runCatching { client.deleteSubscription(userId, regionId) }
                runCatching { client.setAlarmStatus(regionId, on = false) }
            }
        }
    }

    private fun startSqsPolling(regionId: Long): CompletableFuture<String?>? {
        return sqsVerifier?.let { verifier ->
            CompletableFuture.supplyAsync { verifier.awaitMessage(regionId) }
        }
    }

    private fun extractPushLatency(receipt: Map<String, Any?>, sentAt: Long): Long {
        val receivedAt = (receipt["receivedAt"] as? Number)?.toLong()
            ?: error("Push receipt missing 'receivedAt': $receipt")
        return receivedAt - sentAt
    }

    private fun updateTokenOrCreateUser(token: String): String {
        val result = client.updateToken(testDataProps.userId, token)
        return when {
            result.ok -> testDataProps.userId
            result.status == 400 || result.status == 404 -> createNewUser(token)
            else -> error("Update token failed: HTTP ${result.status} ${result.json}")
        }
    }

    private fun createNewUser(token: String): String {
        val deviceId = "deviceId-${System.currentTimeMillis()}"
        val userId = client.createUser(token, deviceId)
        LOG.info("Created new user: {}", userId)
        return userId
    }

    private fun awaitSubscription(userId: String, regionId: Long) {
        await.atMost(Duration.ofSeconds(SUBSCRIPTION_TIMEOUT_SECONDS))
            .pollInterval(Duration.ofMillis(SUBSCRIPTION_POLL_INTERVAL_MS))
            .alias("subscription for region $regionId")
            .untilNotNull {
                client.getSubscriptions(userId)?.find {
                    it["regionId"]?.toString()?.toLongOrNull() == regionId
                }
            }
        LOG.info("Subscription confirmed for region {}", regionId)
    }

    private fun awaitPushAfterAlarm(
        session: PlaywrightSession,
        regionId: Long,
    ): Pair<Map<String, Any?>, Long> {
        lateinit var lastError: TimeoutError

        for (attempt in 1..MAX_ALARM_ATTEMPTS) {
            session.clearPushReceipt()
            val sentAt = System.currentTimeMillis()
            LOG.info("Triggering alarm (attempt {}/{})", attempt, MAX_ALARM_ATTEMPTS)
            client.setAlarmStatus(regionId, on = true)
            metrics.recordAlarmSent()

            try {
                val receiptJson = session.awaitPushReceipt(PUSH_RECEIPT_TIMEOUT_MS)

                @Suppress("UNCHECKED_CAST")
                val receipt = objectMapper.readValue(receiptJson, Map::class.java) as Map<String, Any?>
                return receipt to sentAt
            } catch (e: TimeoutError) {
                lastError = e
                LOG.warn(
                    "Push not received within {}ms (attempt {}/{})",
                    PUSH_RECEIPT_TIMEOUT_MS,
                    attempt,
                    MAX_ALARM_ATTEMPTS,
                )
                runCatching { client.setAlarmStatus(regionId, on = false) }
            }
        }
        throw lastError
    }

    private fun collectSqsResult(
        future: CompletableFuture<String?>,
        sentAt: Long,
    ): SqsResult {
        return try {
            val body = future.get()
            if (body != null) {
                val sqsLatencyMs = System.currentTimeMillis() - sentAt
                LOG.info("SQS message verified, latency={}ms", sqsLatencyMs)
                metrics.recordSqsMessageReceived()
                metrics.recordSqsLatency(sqsLatencyMs)
                SqsResult(received = true, latencyMs = sqsLatencyMs, payload = body)
            } else {
                LOG.warn("SQS message not received within timeout")
                SqsResult(received = false)
            }
        } catch (e: Exception) {
            LOG.warn("SQS verification failed", e)
            SqsResult(received = false)
        }
    }

    private data class SqsResult(
        val received: Boolean,
        val latencyMs: Long? = null,
        val payload: String? = null,
    )

    companion object : Logging {
        private val LOG = logger()
        private const val MAX_ALARM_ATTEMPTS = 3
        private const val PUSH_RECEIPT_TIMEOUT_MS = 10_000L
        private const val SUBSCRIPTION_TIMEOUT_SECONDS = 10L
        private const val SUBSCRIPTION_POLL_INTERVAL_MS = 500L
    }
}
