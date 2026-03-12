package systems.ajax.airsavecontinuoustests.sqs

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("air-alarm.sqs")
internal data class SqsProperties(
    val queue: String = "",
    val region: String = "eu-west-3",
    val endpointOverride: String? = null,
)
