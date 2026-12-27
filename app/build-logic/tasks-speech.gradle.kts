import java.security.MessageDigest
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry

// 共享链接 ORT：以前用 static-link-onnxruntime 包，sherpa 自带一份 ~23 MB 的静态 ONNX Runtime，
// 与安装包里已有的 libonnxruntime.so（1.28.0，手写/OCR 用）重复。改取共享版 AAR，
// 去掉它自带的 libonnxruntime.so 与 Java 用不到的 c-api/cxx-api，统一用应用里的 1.28 运行时。
val speechAar = layout.buildDirectory.file("speech-runtime/sherpa-onnx-1.13.8.aar")
val speechAssets = layout.buildDirectory.dir("generated/speech-assets")
val prepareSpeechRuntime = tasks.register("prepareSpeechRuntime") {
    outputs.file(speechAar)
    outputs.dir(speechAssets)
    doLast {
        fun sha256(file: File): String =
            MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        fun fetch(url: String, file: File, sha: String) {
            if (file.isFile && sha256(file) == sha) return
            file.parentFile.mkdirs()
            val conn = java.net.URL(url).openConnection().apply {
                connectTimeout = 30_000; readTimeout = 300_000
            }
            conn.getInputStream().use { input -> file.outputStream().use { input.copyTo(it) } }
            check(sha256(file) == sha) { "Speech dependency checksum mismatch: ${file.name}" }
        }
        val source = layout.buildDirectory.file("speech-runtime/original.aar").get().asFile
        val sharedAarSha = "633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96"
        val sharedAarUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-1.13.8.aar"
        if (!(source.isFile && sha256(source) == sharedAarSha)) {
            var fetched = false
            for (url in listOf(sharedAarUrl, "https://gh-proxy.com/$sharedAarUrl", "https://ghproxy.net/$sharedAarUrl")) {
                try {
                    fetch(url, source, sharedAarSha)
                    fetched = true
                    break
                } catch (_: Throwable) {
                }
            }
            check(fetched) { "Speech dependency download failed: sherpa-onnx-1.13.8.aar" }
        }
        ZipInputStream(source.inputStream()).use { input ->
            ZipOutputStream(speechAar.get().asFile.outputStream()).use { output ->
                var entry = input.nextEntry
                while (entry != null) {
                    // 不带 AAR 自带的 onnxruntime（用应用里的 1.28.0），也不带 Java API 用不到的 c-api/cxx-api。
                    val drop = entry.name.endsWith("/libonnxruntime.so") ||
                        entry.name.endsWith("/libsherpa-onnx-c-api.so") ||
                        entry.name.endsWith("/libsherpa-onnx-cxx-api.so")
                    if (!drop) {
                        output.putNextEntry(ZipEntry(entry.name).apply { time = 0 })
                        input.copyTo(output); output.closeEntry()
                    }
                    entry = input.nextEntry
                }
            }
        }
        val vadSha = "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6"
        val vadFile = File(speechAssets.get().asFile, "speech/silero_vad.onnx")
        if (!(vadFile.isFile && sha256(vadFile) == vadSha)) {
            var ok = false
            for (url in listOf(
                "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
                "https://gh-proxy.com/https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx")) {
                try {
                    fetch(url, vadFile, vadSha)
                    ok = true
                    break
                } catch (_: Throwable) {
                }
            }
            check(ok) { "Speech dependency download failed: silero_vad.onnx" }
        }
    }
}
dependencies.add("implementation", files(speechAar).builtBy(prepareSpeechRuntime))
tasks.named("preBuild").configure { dependsOn(prepareSpeechRuntime) }
