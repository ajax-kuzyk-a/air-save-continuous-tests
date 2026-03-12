package systems.ajax.airsavecontinuoustests.monitoring

import com.timgroup.statsd.NoOpStatsDClient
import com.timgroup.statsd.NonBlockingStatsDClientBuilder
import com.timgroup.statsd.StatsDClient
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(DatadogProperties::class)
internal class DatadogConfig {

    @Bean
    fun statsDClient(properties: DatadogProperties): StatsDClient =
        if (properties.enabled) nonBlockingStatsDClient(properties) else NoOpStatsDClient()

    private fun nonBlockingStatsDClient(properties: DatadogProperties): StatsDClient =
        NonBlockingStatsDClientBuilder()
            .prefix(properties.clusterPrefix)
            .hostname(properties.host)
            .port(properties.port)
            .build()
}
