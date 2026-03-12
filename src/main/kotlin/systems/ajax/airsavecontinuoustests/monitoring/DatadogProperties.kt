package systems.ajax.airsavecontinuoustests.monitoring

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("monitoring.datadog")
internal data class DatadogProperties(
    val enabled: Boolean = false,
    val clusterPrefix: String = "ajax.air.save.continuous-tests",
    val host: String = "localhost",
    val port: Int = 8125,
)
