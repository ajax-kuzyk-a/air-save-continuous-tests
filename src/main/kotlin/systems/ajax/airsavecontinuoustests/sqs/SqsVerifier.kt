package systems.ajax.airsavecontinuoustests.sqs

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import systems.ajax.airsavecontinuoustests.Logging
import systems.ajax.airsavecontinuoustests.logger
import software.amazon.awssdk.services.sqs.SqsClient
import software.amazon.awssdk.services.sqs.model.ChangeMessageVisibilityRequest
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest
import software.amazon.awssdk.services.sqs.model.Message
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest

@Component
@ConditionalOnProperty("air-alarm.sqs.queue")
internal class SqsVerifier(
    private val sqsClient: SqsClient,
    private val sqsQueueUrls: List<String>,
    private val objectMapper: ObjectMapper,
) : Logging {

    init {
        LOG.info("Initialized SQS verifier with queue URLs: {}", sqsQueueUrls)
    }

    fun drainQueue(regionId: Long) {
        var drained = 0
        for (queueUrl in sqsQueueUrls) {
            while (drained < MAX_DRAIN_MESSAGES) {
                val messages = receiveMessages(queueUrl)
                if (messages.isEmpty()) break

                for (msg in messages) {
                    if (matchesRegion(msg.body(), regionId)) {
                        deleteMessage(queueUrl, msg.receiptHandle())
                        drained++
                    } else {
                        releaseMessage(queueUrl, msg.receiptHandle())
                    }
                }
            }
        }
        LOG.info("Drained {} stale SQS messages for region {}", drained, regionId)
    }

    fun awaitMessage(regionId: Long, timeoutSeconds: Int = AWAIT_TIMEOUT_SECONDS): String? {
        val deadline = System.currentTimeMillis() + timeoutSeconds * 1000L
        while (System.currentTimeMillis() < deadline) {
            for (queueUrl in sqsQueueUrls) {
                val messages = receiveMessages(queueUrl)
                for (msg in messages) {
                    if (matchesRegion(msg.body(), regionId)) {
                        deleteMessage(queueUrl, msg.receiptHandle())
                        LOG.info("Received SQS message for region {}", regionId)
                        return msg.body()
                    } else {
                        releaseMessage(queueUrl, msg.receiptHandle())
                    }
                }
            }
            Thread.sleep(POLL_INTERVAL_MS)
        }
        LOG.warn("No SQS message for region {} received within {}s", regionId, timeoutSeconds)
        return null
    }

    private fun receiveMessages(queueUrl: String): List<Message> {
        return sqsClient.receiveMessage(
            ReceiveMessageRequest.builder()
                .queueUrl(queueUrl)
                .maxNumberOfMessages(MAX_MESSAGES_PER_POLL)
                .waitTimeSeconds(0)
                .build()
        ).messages()
    }

    private fun matchesRegion(body: String, regionId: Long): Boolean {
        return try {
            val json = objectMapper.readTree(unescapeNestedJson(body))
            json.at("/alarmStatusUpdate/regionId")?.asLong() == regionId
        } catch (e: Exception) {
            LOG.warn("Failed to parse SQS message body: {}", body, e)
            false
        }
    }

    /**
     * SQS messages may contain double-encoded JSON where inner objects are serialized
     * as escaped strings (e.g. `"{\"key\":\"value\"}"`). This method removes the extra
     * escaping so the entire payload can be parsed as a single JSON tree.
     */
    private fun unescapeNestedJson(message: String): String {
        return message
            .replace("\\\"", "\"")
            .replace("\"{", "{")
            .replace("}\"", "}")
    }

    private fun deleteMessage(queueUrl: String, receiptHandle: String) {
        sqsClient.deleteMessage(
            DeleteMessageRequest.builder()
                .queueUrl(queueUrl)
                .receiptHandle(receiptHandle)
                .build()
        )
    }

    private fun releaseMessage(queueUrl: String, receiptHandle: String) {
        sqsClient.changeMessageVisibility(
            ChangeMessageVisibilityRequest.builder()
                .queueUrl(queueUrl)
                .receiptHandle(receiptHandle)
                .visibilityTimeout(0)
                .build()
        )
    }

    companion object : Logging {
        private val LOG = logger()
        private const val MAX_DRAIN_MESSAGES = 100
        private const val MAX_MESSAGES_PER_POLL = 10
        private const val AWAIT_TIMEOUT_SECONDS = 20
        private const val POLL_INTERVAL_MS = 500L
    }
}
