package systems.ajax.airsavecontinuoustests

import org.springframework.boot.SpringApplication
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationContext
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import kotlin.system.exitProcess

@Component
internal class TestRunnerStartup(
    private val runnerService: RunnerService,
    private val context: ApplicationContext,
) : Logging {

    @EventListener(ApplicationReadyEvent::class)
    fun onReady() {
        Thread {
            var exitCode = 0
            try {
                LOG.info("Starting continuous test run")
                val result = runnerService.runOnce()
                LOG.info("Continuous test run completed: {}", result)
            } catch (e: Exception) {
                LOG.error("Continuous test run failed", e)
                exitCode = 1
            } finally {
                SpringApplication.exit(context, { exitCode })
                exitProcess(exitCode)
            }
        }.apply {
            name = "test-runner"
            isDaemon = false
            start()
        }
    }

    companion object : Logging {
        private val LOG = logger()
    }
}
