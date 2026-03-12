package systems.ajax.airsavecontinuoustests.sqs

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.sqs.SqsClient
import software.amazon.awssdk.services.sqs.model.ListQueuesRequest
import java.net.URI

@Configuration
@ConditionalOnProperty("air-alarm.sqs.queue")
@EnableConfigurationProperties(SqsProperties::class)
internal class SqsConfig {

    @Bean
    fun sqsClient(properties: SqsProperties): SqsClient {
        return SqsClient.builder().apply {
            region(Region.of(properties.region))
            properties.endpointOverride?.let { endpointOverride(URI.create(it)) }
        }.build()
    }

    @Bean
    fun sqsQueueUrls(sqsClient: SqsClient, properties: SqsProperties): List<String> {
        val request = ListQueuesRequest.builder().queueNamePrefix(properties.queue).build()
        val urls = sqsClient.listQueues(request)?.queueUrls() ?: listOf()
        val override = properties.endpointOverride?.let { URI.create(it) } ?: return urls
        return urls.map { url ->
            val path = URI.create(url).path
            URI(override.scheme, null, override.host, override.port, path, null, null).toString()
        }
    }
}
