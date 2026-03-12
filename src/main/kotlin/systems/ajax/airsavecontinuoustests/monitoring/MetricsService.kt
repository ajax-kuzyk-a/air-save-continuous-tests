package systems.ajax.airsavecontinuoustests.monitoring

import com.timgroup.statsd.StatsDClient
import org.springframework.stereotype.Service

@Service
internal class MetricsService(
    private val statsDClient: StatsDClient,
) {

    fun recordAlarmSent() {
        statsDClient.incrementCounter(ALARM_SENT)
    }

    fun recordPushReceived() {
        statsDClient.incrementCounter(PUSH_RECEIVED)
    }

    fun recordPushLatency(latencyMs: Long) {
        statsDClient.recordDistributionValue(PUSH_LATENCY, latencyMs.toDouble())
    }

    fun recordSqsMessageReceived() {
        statsDClient.incrementCounter(SQS_MESSAGE_RECEIVED)
    }

    fun recordSqsLatency(latencyMs: Long) {
        statsDClient.recordDistributionValue(SQS_LATENCY, latencyMs.toDouble())
    }

    companion object {
        private const val ALARM_SENT = "alarm.sent"
        private const val PUSH_RECEIVED = "push.received"
        private const val PUSH_LATENCY = "push.latency"
        private const val SQS_MESSAGE_RECEIVED = "sqs.message.received"
        private const val SQS_LATENCY = "sqs.latency"
    }
}
