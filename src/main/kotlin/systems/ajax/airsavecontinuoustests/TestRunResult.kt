package systems.ajax.airsavecontinuoustests

internal data class TestRunResult(
    val success: Boolean,
    val userId: String,
    val regionId: Long,
    val pushLatencyMs: Long?,
    val pushPayload: Any?,
    val sqsReceived: Boolean,
    val sqsLatencyMs: Long?,
    val sqsPayload: String?,
    val error: String? = null,
)
