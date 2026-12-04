package com.okult.voice

import android.content.Context
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.CancellationException

class RyanEngine(private val context: Context) {
    private var engine: OfflineTts? = null
    private fun copyAssets(path: String, target: File) {
        val children = context.assets.list(path) ?: emptyArray()
        if (children.isNotEmpty()) {
            target.mkdirs()
            children.forEach { copyAssets("$path/$it", File(target, it)) }
        } else if (!target.exists()) {
            target.parentFile?.mkdirs()
            val temporary = File(target.path + ".tmp")
            context.assets.open(path).use { input -> temporary.outputStream().use { input.copyTo(it) } }
            check(temporary.renameTo(target)) { "Could not prepare voice" }
        }
    }
    fun generate(text: String, speed: Float, sid: Int, cinematic: Boolean, output: File, listener: Listener) {
        val root = File(context.filesDir, "kokoro-v1-int8")
        if (engine == null) {
            listener.progress("Preparing Kokoro (first use)…")
            context.getSharedPreferences("voice", 0).edit().putString("phase", "Preparing voice files").commit()
            copyAssets("kokoro", root)
            if (listener.cancelled()) throw CancellationException()
            context.getSharedPreferences("voice", 0).edit().putString("phase", "Initializing Kokoro model").commit()
            engine = OfflineTts(config = OfflineTtsConfig(model = OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(model = File(root,"model.int8.onnx").path,
                    voices = File(root,"voices.bin").path, tokens = File(root,"tokens.txt").path, dataDir = File(root,"espeak-ng-data").path, lexicon = File(root,"lexicon-us-en.txt").path),
                numThreads = 1)))
        }
        val chunks = text.split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() }.flatMap { paragraph -> splitText(paragraph).mapIndexed { i, part -> Pair(part, i == 0) } }
        RandomAccessFile(output, "rw").use { wav ->
            wav.setLength(0); wav.write(ByteArray(44))
            val sampleRate = engine!!.sampleRate()
            chunks.forEachIndexed { index, item ->
                val (part, paragraphStart) = item
                if (listener.cancelled()) throw CancellationException()
                listener.progress("Kokoro : part ${index + 1}/${chunks.size}…")
                context.getSharedPreferences("voice", 0).edit().putString("phase", "Generating chunk ${index + 1}/${chunks.size}").commit()
                val localSpeed = if (cinematic && (part.endsWith("?") || part.length < 65)) speed * 0.94f else speed
                val audio = engine!!.generate(part, sid, localSpeed)
                if (index > 0 && cinematic && paragraphStart) wav.write(ByteArray((sampleRate * 0.28f).toInt() * 2))
                check(audio.samples.isNotEmpty()) { "No audio from chunk ${index + 1}" }
                if (listener.cancelled()) throw CancellationException()
                val bytes = ByteArray(audio.samples.size * 2)
                audio.samples.forEachIndexed { i, value ->
                    val pcm = (value.coerceIn(-1f,1f) * 32767).toInt()
                    bytes[i*2] = pcm.toByte(); bytes[i*2+1] = (pcm shr 8).toByte()
                }
                wav.write(bytes)
            }
            val dataSize = (wav.length() - 44).toInt()
            check(dataSize > 0) { "No audio generated" }
            wav.seek(0)
            fun le(value: Int, size: Int) { repeat(size) { wav.write(value shr (it*8)) } }
            wav.writeBytes("RIFF"); le(dataSize+36,4); wav.writeBytes("WAVEfmt ")
            le(16,4); le(1,2); le(1,2); le(sampleRate,4); le(sampleRate*2,4)
            le(2,2); le(16,2); wav.writeBytes("data"); le(dataSize,4)
        }
    }
    fun release() { engine?.release(); engine = null }
    interface Listener { fun progress(message: String); fun cancelled(): Boolean }
    companion object {
        fun splitText(text: String): List<String> {
            val result = mutableListOf<String>()
            var rest = text.trim()
            while (rest.length > 220) {
                val window = rest.take(220)
                var end = window.lastIndexOfAny(charArrayOf('.', '!', '?', '\n')) + 1
                if (end < 1) end = window.lastIndexOf(' ')
                if (end < 1) end = 220
                result.add(rest.take(end)); rest = rest.drop(end).trimStart()
            }
            if (rest.isNotBlank()) result.add(rest)
            return result
        }
    }
}
