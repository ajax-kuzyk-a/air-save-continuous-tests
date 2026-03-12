package systems.ajax.airsavecontinuoustests

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.nio.file.Path

@RestController
internal class RunController(
    private val firebaseProps: FirebaseProperties,
    private val objectMapper: ObjectMapper,
) {

    @GetMapping("/firebase-config.js")
    fun firebaseConfig(): ResponseEntity<String> {
        val config: String = firebaseProps.webConfigPath
            .takeIf { it.isNotEmpty() }
            ?.let { Path.of(it).toFile().readText() }
            ?: "{}"
        val vapidJson = objectMapper.writeValueAsString(firebaseProps.vapidKey)
        val body = "self.FIREBASE_CONFIG = $config;\nself.FIREBASE_VAPID_KEY = $vapidJson;\n"
        LOG.debug(
            "[test-runner] /firebase-config.js: config-set={}, vapid-set={}",
            firebaseProps.webConfigPath.isNotEmpty(),
            firebaseProps.vapidKey.isNotEmpty()
        )
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("application/javascript; charset=UTF-8"))
            .body(body)
    }

    @GetMapping("/favicon.ico")
    fun favicon(): ResponseEntity<Void> = ResponseEntity.status(HttpStatus.NO_CONTENT).build()

    companion object : Logging {
        private val LOG = logger()
    }
}
