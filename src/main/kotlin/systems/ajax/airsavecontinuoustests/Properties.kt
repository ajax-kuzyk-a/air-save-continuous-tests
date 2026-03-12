package systems.ajax.airsavecontinuoustests

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("air-save")
internal data class AirSaveProperties(
    val targetServerBase: String = "",
    val adminUser: String = "",
    val adminPass: String = "",
)

@ConfigurationProperties("firebase")
internal data class FirebaseProperties(
    val webConfigPath: String = "",
    val vapidKey: String = "",
)

@ConfigurationProperties("browser")
internal data class BrowserProperties(
    val headless: Boolean = true,
    val profileDir: String = "/data/pw-profile",
)

@ConfigurationProperties("test-data")
internal data class TestDataProperties(
    val userId: String = "",
    val regionId: Long = 99999,
)
