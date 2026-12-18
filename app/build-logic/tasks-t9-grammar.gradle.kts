import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

// 上游 LTS 资源已被替换（原 asset 602588267 已 404），改钉 LTS 2025-12-07 的镜像副本
// （softsay/wanxiang-lts-zh-hans-gram，CC-BY-4.0；SHA-256 校验通过）。
val grammarSha = "e9ddd501b7d536bc5ea1346f8f900ae49a719a05be349e0a17cb27e717143ca5"
val grammarUrl = "https://hf-mirror.com/softsay/wanxiang-lts-zh-hans-gram/resolve/main/wanxiang-lts-zh-hans.gram"
val grammarName = "wanxiang-lts-zh-hans.gram"
val grammarOutput = layout.buildDirectory.dir("generated/t9-grammar/rime_chinese")
val prepareT9Grammar by tasks.registering {
    inputs.property("sha256", grammarSha)
    inputs.property("source", grammarUrl)
    outputs.dir(grammarOutput)
    doLast {
        fun sha(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(65536)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
        val cached = rootProject.file(".gradle/t9-grammar/$grammarName")
        if (!cached.isFile || sha(cached) != grammarSha) {
            check(!gradle.startParameter.isOffline) { "Run prepareT9Grammar once online." }
            cached.parentFile.mkdirs()
            val pending = File(cached.parentFile, "$grammarName.download")
            val connection = URI(grammarUrl).toURL().openConnection() as HttpURLConnection
            connection.connectTimeout = 30000
            connection.readTimeout = 600000
            try {
                check(connection.responseCode == 200) { "Grammar download failed: ${connection.responseCode}" }
                connection.inputStream.use { i -> pending.outputStream().use { i.copyTo(it) } }
                check(sha(pending) == grammarSha) { "T9 grammar checksum mismatch" }
                pending.copyTo(cached, overwrite = true)
            } finally {
                connection.disconnect()
                pending.delete()
            }
        }
        val output = grammarOutput.get().asFile.apply { mkdirs() }
        cached.copyTo(File(output, grammarName), overwrite = true)
    }
}
// Kept as an explicit preparation task for native replay/development. The grammar
// is an optional download in both APK editions, not a prerequisite for packaging.
