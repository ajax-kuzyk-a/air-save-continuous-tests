package systems.ajax.airsavecontinuoustests

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication

@SpringBootApplication
@EnableConfigurationProperties(
    AirSaveProperties::class,
    FirebaseProperties::class,
    BrowserProperties::class,
    TestDataProperties::class,
)
class Application

fun main(args: Array<String>) {
    runApplication<Application>(*args)
}
