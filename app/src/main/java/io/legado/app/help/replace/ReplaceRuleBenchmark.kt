package io.legado.app.help.replace

import com.script.ScriptBindings
import com.script.rhino.RhinoScriptEngine
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.exception.RegexTimeoutException
import io.legado.app.help.RegexJsExtensions
import io.legado.app.utils.quoteReplacementJs
import java.util.regex.Pattern

class ReplaceSandboxTimeoutException(message: String) : RuntimeException(message)

private class DeadlineCharSequence(
    private val delegate: CharSequence,
    private val deadlineNanos: Long
) : CharSequence {
    private var checks = 0

    override val length: Int
        get() = delegate.length

    override fun get(index: Int): Char {
        if ((++checks and 0x3F) == 0) {
            if (Thread.currentThread().isInterrupted || System.nanoTime() > deadlineNanos) {
                throw ReplaceSandboxTimeoutException("Regex execution timed out")
            }
        }
        return delegate[index]
    }

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence {
        return DeadlineCharSequence(delegate.subSequence(startIndex, endIndex), deadlineNanos)
    }

    override fun toString(): String = delegate.toString()
}

data class ReplacePreviewResult(
    val output: String,
    val hitCount: Int,
    val elapsedMs: Long,
    val timedOut: Boolean,
    val error: String?
)

data class ReplaceRuleHealthItem(
    val ruleId: Long,
    val ruleName: String,
    val elapsedMs: Long,
    val hitCount: Int,
    val isSlow: Boolean,
    val timedOut: Boolean,
    val error: String?
)

fun interface ReplaceExecutor {
    fun execute(
        sample: String,
        pattern: String,
        replacement: String,
        isRegex: Boolean,
        timeoutMs: Long
    ): Pair<String, Int>
}

object ReplaceRuleBenchmark {
    const val MAX_SAMPLE_CHARS = 3000
    const val SLOW_THRESHOLD_MS = 30L
    const val RULE_TIMEOUT_MS = 500L

    /**
     * 安全沙盒执行器：复刻 [io.legado.app.utils.replace] 的字面量/正则/`@js:` 语义，
     * 但使用可中断 [DeadlineCharSequence] 截止时间熔断，绝不触发 `appCtx.restart()`。
     */
    val defaultExecutor: ReplaceExecutor = ReplaceExecutor { sample, pattern, replacement, isRegex, timeoutMs ->
        if (pattern.isEmpty()) return@ReplaceExecutor sample to 0
        val deadlineNanos = System.nanoTime() + timeoutMs * 1_000_000L
        if (!isRegex) {
            var hits = 0
            val sb = StringBuilder(sample.length)
            var start = 0
            while (true) {
                if (System.nanoTime() > deadlineNanos) {
                    throw ReplaceSandboxTimeoutException("Replacement timed out")
                }
                val idx = sample.indexOf(pattern, start)
                if (idx < 0) {
                    sb.append(sample, start, sample.length)
                    break
                }
                sb.append(sample, start, idx)
                sb.append(replacement)
                hits++
                start = idx + pattern.length
            }
            return@ReplaceExecutor sb.toString() to hits
        }
        val isJs = replacement.startsWith("@js:")
        val jsCode = if (isJs) replacement.substring(4) else replacement
        val reJsExtensions by lazy { RegexJsExtensions("sandbox") }
        val compiled = Pattern.compile(pattern)
        val matcher = compiled.matcher(DeadlineCharSequence(sample, deadlineNanos))
        val sb = StringBuffer()
        var hits = 0
        // shortcut: Rhino eval does not abort infinite loops on Thread.interrupt(), upgrade when Context.observeInstructionCount hook is added.
        var jsExecutor: java.util.concurrent.ExecutorService? = null
        try {
            while (matcher.find()) {
                if (System.nanoTime() > deadlineNanos) {
                    throw ReplaceSandboxTimeoutException("Regex execution timed out")
                }
                hits++
                if (isJs) {
                    val remainingMs = ((deadlineNanos - System.nanoTime()) / 1_000_000L).coerceAtLeast(1L)
                    val matchText = matcher.group()
                    val executorService = jsExecutor ?: java.util.concurrent.Executors.newSingleThreadExecutor { r ->
                        Thread(r, "replace-js-sandbox").apply { isDaemon = true }
                    }.also { jsExecutor = it }
                    val future = executorService.submit<String> {
                        RhinoScriptEngine.run {
                            val bindings = ScriptBindings()
                            bindings["result"] = matchText
                            bindings["chapter"] = null
                            bindings["book"] = null
                            bindings["java"] = reJsExtensions
                            eval(jsCode, bindings)
                        }.toString()
                    }
                    val jsResult = try {
                        future.get(remainingMs, java.util.concurrent.TimeUnit.MILLISECONDS)
                    } catch (_: java.util.concurrent.TimeoutException) {
                        future.cancel(true)
                        throw ReplaceSandboxTimeoutException("JS replacement timed out")
                    } catch (e: java.util.concurrent.ExecutionException) {
                        throw e.cause ?: e
                    }
                    matcher.appendReplacement(sb, jsResult.quoteReplacementJs())
                } else {
                    matcher.appendReplacement(sb, jsCode)
                }
            }
            matcher.appendTail(sb)
        } finally {
            jsExecutor?.shutdownNow()
        }
        sb.toString() to hits
    }

    fun preview(
        sample: String,
        pattern: String,
        replacement: String,
        isRegex: Boolean,
        timeoutMs: Long = RULE_TIMEOUT_MS,
        executor: ReplaceExecutor = defaultExecutor
    ): ReplacePreviewResult {
        val bounded = sample.take(MAX_SAMPLE_CHARS)
        val startNanos = System.nanoTime()
        return try {
            val (output, hits) = executor.execute(bounded, pattern, replacement, isRegex, timeoutMs)
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
            ReplacePreviewResult(
                output = output,
                hitCount = hits,
                elapsedMs = elapsedMs,
                timedOut = false,
                error = null
            )
        } catch (_: ReplaceSandboxTimeoutException) {
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
            ReplacePreviewResult(
                output = bounded,
                hitCount = 0,
                elapsedMs = elapsedMs,
                timedOut = true,
                error = null
            )
        } catch (_: RegexTimeoutException) {
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
            ReplacePreviewResult(
                output = bounded,
                hitCount = 0,
                elapsedMs = elapsedMs,
                timedOut = true,
                error = null
            )
        } catch (e: Exception) {
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
            ReplacePreviewResult(
                output = bounded,
                hitCount = 0,
                elapsedMs = elapsedMs,
                timedOut = false,
                error = e.message ?: e::class.simpleName
            )
        }
    }

    fun auditAll(
        sample: String,
        rules: List<ReplaceRule>,
        executor: ReplaceExecutor = defaultExecutor,
        slowThresholdMs: Long = SLOW_THRESHOLD_MS,
        timeoutMs: Long = RULE_TIMEOUT_MS
    ): List<ReplaceRuleHealthItem> {
        val bounded = sample.take(MAX_SAMPLE_CHARS)
        return rules.map { rule ->
            val res = preview(
                sample = bounded,
                pattern = rule.pattern,
                replacement = rule.replacement,
                isRegex = rule.isRegex,
                timeoutMs = timeoutMs,
                executor = executor
            )
            ReplaceRuleHealthItem(
                ruleId = rule.id,
                ruleName = rule.name.ifBlank { rule.pattern },
                elapsedMs = res.elapsedMs,
                hitCount = res.hitCount,
                isSlow = res.timedOut || res.elapsedMs > slowThresholdMs,
                timedOut = res.timedOut,
                error = res.error
            )
        }.sortedWith(
            compareByDescending<ReplaceRuleHealthItem> { it.timedOut }
                .thenByDescending { it.error != null }
                .thenByDescending { it.elapsedMs }
        )
    }
}
