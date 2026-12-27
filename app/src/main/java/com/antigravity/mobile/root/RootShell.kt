package com.antigravity.mobile.root

import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

data class ShellResult(val code: Int, val output: String, val timedOut: Boolean = false) {
    val ok get() = code == 0 && !timedOut
}

/** 所有 su 调用的唯一入口。拼接外部输入时必须经过 [quote]。 */
object RootShell {
    private const val SU = "/system/bin/su"
    private const val MAX_OUTPUT = 256 * 1024

    fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    /** 长驻进程（如 agy acp）：调用方负责读取输出并销毁。 */
    fun start(script: String, mountMaster: Boolean = false): Process {
        val cmd = if (mountMaster) listOf(SU, "-M", "-c", script) else listOf(SU, "-c", script)
        return ProcessBuilder(cmd).start()
    }

    /** 协程版一次性命令，可随协程取消而中断。 */
    suspend fun run(
        script: String,
        timeoutMs: Long = 15_000,
        mergeStderr: Boolean = true,
        maxOutput: Int = MAX_OUTPUT
    ): ShellResult = runInterruptible(Dispatchers.IO) { exec(script, timeoutMs, mergeStderr, maxOutput) }

    /**
     * 阻塞版一次性命令（须在后台线程调用）：限制输出大小；mergeStderr=false 时丢弃 stderr。
     * 销毁 su 客户端不一定能结束 root 侧进程，所以在 root 侧再套一层 timeout。
     */
    fun exec(
        script: String,
        timeoutMs: Long = 15_000,
        mergeStderr: Boolean = true,
        maxOutput: Int = MAX_OUTPUT
    ): ShellResult {
        val seconds = (timeoutMs + 999) / 1000
        val body = if (mergeStderr) "exec 2>&1\n$script" else "exec 2>/dev/null\n$script"
        val guarded = "timeout -s KILL $seconds /system/bin/sh -c ${quote(body)}"
        val process = try {
            ProcessBuilder(SU, "-c", guarded).redirectErrorStream(true).start()
        } catch (e: java.io.IOException) {
            return ShellResult(-1, e.message.orEmpty())
        }
        val out = StringBuffer()
        // 边执行边读，避免管道写满导致卡死
        val reader = thread(isDaemon = true) {
            runCatching {
                val buf = CharArray(4096)
                process.inputStream.reader().use { input ->
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        val room = maxOutput - out.length
                        if (room > 0) out.append(buf, 0, minOf(n, room))
                    }
                }
            }
        }
        return try {
            val done = process.waitFor(timeoutMs + 2_000, TimeUnit.MILLISECONDS)
            if (done) reader.join(1_000)
            val code = if (done) process.exitValue() else -1
            // 137 = 128 + SIGKILL，即被 root 侧 timeout 结束
            ShellResult(code, out.toString(), !done || code == 137)
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    suspend fun isAvailable(): Boolean = run("id -u").let { it.ok && it.output.trim() == "0" }
}
