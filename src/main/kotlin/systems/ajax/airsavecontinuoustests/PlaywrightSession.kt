package systems.ajax.airsavecontinuoustests

import com.microsoft.playwright.BrowserContext
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Page
import com.microsoft.playwright.Page.WaitForFunctionOptions
import com.microsoft.playwright.Playwright
import java.nio.file.Path

internal class PlaywrightSession private constructor(
    private val playwright: Playwright,
    private val context: BrowserContext,
    private val page: Page,
) : AutoCloseable {

    fun awaitFcmToken(timeoutMs: Long = 30_000): String =
        page.waitForFunction(
            "() => window.__fcmToken",
            null,
            WaitForFunctionOptions().setTimeout(timeoutMs.toDouble())
        ).evaluate("v => v").toString()

    fun clearPushReceipt() {
        page.evaluate("() => { window.__pushReceipt = null }")
    }

    fun awaitPushReceipt(timeoutMs: Long): String =
        page.waitForFunction(
            "() => window.__pushReceipt",
            null,
            WaitForFunctionOptions().setTimeout(timeoutMs.toDouble())
        ).evaluate("v => JSON.stringify(v)").toString()

    override fun close() {
        runCatching { context.close() }
        runCatching { playwright.close() }
    }

    companion object : Logging {
        private val LOG = logger()

        private val CHROMIUM_ARGS = listOf(
            "--disable-background-timer-throttling",
            "--disable-backgrounding-occluded-windows",
            "--disable-renderer-backgrounding",
        )

        private val STALE_LOCK_FILES = listOf("SingletonLock", "SingletonSocket", "SingletonCookie")

        fun create(browserProps: BrowserProperties, serverPort: Int): PlaywrightSession {
            val profileDir = Path.of(browserProps.profileDir)
            prepareProfile(profileDir)

            val playwright = Playwright.create()
            try {
                val options = BrowserType.LaunchPersistentContextOptions()
                    .setHeadless(browserProps.headless)
                    .setArgs(CHROMIUM_ARGS)
                    .setEnv(System.getenv() + mapOf("DISPLAY" to (System.getenv("DISPLAY") ?: ":99")))
                val context = playwright.chromium().launchPersistentContext(profileDir, options)

                val origin = "http://127.0.0.1:$serverPort"
                context.clearPermissions()
                context.grantPermissions(
                    listOf("notifications"),
                    BrowserContext.GrantPermissionsOptions().setOrigin(origin)
                )
                val page = context.newPage().apply {
                    onConsoleMessage { msg -> LOG.info("[browser] ${msg.type()}: ${msg.text()}") }
                    onPageError { err -> LOG.info("[browser] page error: $err") }
                    navigate(origin)
                }

                return PlaywrightSession(playwright, context, page)
            } catch (e: Exception) {
                playwright.close()
                throw e
            }
        }

        private fun prepareProfile(profileDir: Path) {
            profileDir.toFile().mkdirs()
            STALE_LOCK_FILES.forEach { profileDir.resolve(it).toFile().delete() }
        }
    }
}
