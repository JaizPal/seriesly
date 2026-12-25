package es.jpe.seriesly.util

object AiLog {
    private const val TAG = "SerieslyAI"

    fun d(msg: String) {
        runCatching { android.util.Log.d(TAG, msg) }.onFailure { println("[$TAG] $msg") }
    }

    fun w(msg: String, throwable: Throwable? = null) {
        runCatching { android.util.Log.w(TAG, msg, throwable) }.onFailure {
            println("[$TAG] WARN: $msg ${throwable?.message ?: ""}")
        }
    }

    fun e(msg: String, throwable: Throwable? = null) {
        runCatching { android.util.Log.e(TAG, msg, throwable) }.onFailure {
            println("[$TAG] ERROR: $msg ${throwable?.message ?: ""}")
        }
    }
}
