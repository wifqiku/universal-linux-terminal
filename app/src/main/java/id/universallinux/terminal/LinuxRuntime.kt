package id.universallinux.terminal

import android.content.Context
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream

class LinuxRuntime(private val context: Context) {
    private val base = File(context.filesDir, "linux")
    val rootfs = File(base, "rootfs")
    private val binDir = File(base, "bin")
    private val proot = File(binDir, "proot")
    private val cache = File(context.cacheDir, "linux-install")
    private val prootZip = File(cache, "proot-aarch64.zip")
    private val rootfsTar = File(cache, "debian-bookworm-aarch64.tar.xz")
    private val prootUrl = "https://github.com/ahmed-alnassif/proot/releases/download/v26.10.08-a179d3e/proot-aarch64.zip"
    private val prootSha256 = "d621d71fb68bf07accbada37ffc4208cf4a963eed70916ee68f848cbd9555cc3"
    private val debianUrl = "https://github.com/termux/proot-distro/releases/download/v4.17.3/debian-bookworm-aarch64-pd-v4.17.3.tar.xz"
    private val debianSha256 = "3a841a794ae5999b33e33b329582ed0379d4f54ca62c6ce5a8eb9cff5ef8900b"
    @Volatile var cancelled = false
    @Volatile private var activeProcess: Process? = null

    fun isInstalled(): Boolean = proot.canExecute() && File(rootfs, "etc/debian_version").exists() && File(rootfs, "usr/bin/apt").exists()

    fun install(progress: (String) -> Unit) {
        cancelled = false
        base.mkdirs(); cache.mkdirs(); binDir.mkdirs()
        if (!proot.exists() || !proot.canExecute()) {
            progress("Mengunduh PRoot ARM64…")
            download(prootUrl, prootZip)
            if (!sha256(prootZip).equals(prootSha256, true)) { prootZip.delete(); error("Checksum PRoot tidak cocok. Unduh ulang diperlukan.") }
            progress("Memasang PRoot…")
            ZipInputStream(BufferedInputStream(prootZip.inputStream())).use { zip ->
                while (true) {
                    check(!cancelled) { "Instalasi dibatalkan." }
                    val entry = zip.nextEntry ?: break
                    val out = File(binDir, entry.name).canonicalFile
                    check(out.path.startsWith(binDir.canonicalPath + File.separator)) { "Arsip PRoot tidak valid." }
                    if (entry.isDirectory) out.mkdirs() else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { zip.copyTo(it) }
                        if (entry.name == "proot" || entry.name.endsWith("/proot") ||
                            entry.name == "loader" || entry.name.endsWith("/loader") ||
                            entry.name == "loader32" || entry.name.endsWith("/loader32")) out.setExecutable(true)
                    }
                    zip.closeEntry()
                }
            }
            if (!proot.exists()) {
                val candidate = binDir.walkTopDown().firstOrNull { it.isFile && it.name == "proot" }
                    ?: error("Binary PRoot tidak ditemukan dalam arsip.")
                candidate.copyTo(proot, true); proot.setExecutable(true)
            }
            prootZip.delete()
        }
        if (!File(rootfs, "etc/debian_version").exists()) {
            progress("Mengunduh Debian 12 Bookworm ARM64 (sekitar 43 MB)…")
            download(debianUrl, rootfsTar)
            if (!sha256(rootfsTar).equals(debianSha256, true)) { rootfsTar.delete(); error("Checksum Debian tidak cocok. Arsip rusak dan sudah dihapus; coba instalasi ulang dengan jaringan stabil.") }
            progress("Mengekstrak Debian…")
            val staging = File(base, "rootfs-installing")
            staging.deleteRecursively(); staging.mkdirs()
            val hardLinks = mutableListOf<Pair<File, String>>()
            TarArchiveInputStream(org.apache.commons.compress.compressors.xz.XZCompressorInputStream(BufferedInputStream(rootfsTar.inputStream()))).use { tar ->
                while (true) {
                    check(!cancelled) { "Instalasi dibatalkan." }
                    val entry = tar.nextTarEntry ?: break
                    // Match proot-distro's default TARBALL_STRIP_OPT=1.
                    val archivePath = entry.name.replace('\\', '/').trimStart('/')
                    val slash = archivePath.indexOf('/')
                    if (slash < 0) continue
                    val relativePath = archivePath.substring(slash + 1).trimStart('/')
                    if (relativePath.isEmpty()) continue
                    val out = File(staging, relativePath).canonicalFile
                    check(out.path.startsWith(staging.canonicalPath + File.separator)) { "Arsip rootfs tidak valid." }
                    if (entry.isDirectory) out.mkdirs() else if (entry.isFile) {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { tar.copyTo(it) }
                        if ((entry.mode.toInt() and 0b001001001) != 0) out.setExecutable(true, false)
                    } else if (entry.isSymbolicLink) {
                        out.parentFile?.mkdirs()
                        android.system.Os.symlink(entry.linkName, out.absolutePath)
                    } else if (entry.isLink) {
                        val linkPath = entry.linkName.replace('\\', '/').trimStart('/')
                        val linkSlash = linkPath.indexOf('/')
                        check(linkSlash >= 0) { "Target hard link rootfs tidak valid: " + entry.linkName }
                        hardLinks.add(out to linkPath.substring(linkSlash + 1))
                    }
                }
            }
            // Android app storage may not support real hard links; copy their contents.
            for ((destination, linkName) in hardLinks) {
                val source = File(staging, linkName).canonicalFile
                check(source.path.startsWith(staging.canonicalPath + File.separator) && source.isFile) {
                    "Hard link rootfs tidak valid: $linkName"
                }
                destination.parentFile?.mkdirs()
                source.copyTo(destination, overwrite = true)
                destination.setExecutable(source.canExecute(), false)
            }
            val etc = File(staging, "etc"); etc.mkdirs()
            File(etc, "resolv.conf").apply { delete(); writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n") }
            rootfs.deleteRecursively()
            check(staging.renameTo(rootfs)) { "Tidak dapat mengaktifkan rootfs." }
            rootfsTar.delete()
        }
        val checks = listOf(
            "PRoot executable" to proot.canExecute(),
            "/etc/debian_version" to File(rootfs, "etc/debian_version").isFile,
            "/bin/bash" to (File(rootfs, "bin/bash").exists() || File(rootfs, "usr/bin/bash").exists()),
            "/usr/bin/apt" to (File(rootfs, "usr/bin/apt").exists() || File(rootfs, "usr/bin/apt-get").exists())
        )
        check(checks.all { it.second }) {
            "Pemeriksaan akhir gagal: " + checks.filterNot { it.second }.joinToString(", ") { it.first } +
                ". Rootfs mungkin tidak lengkap; tekan Coba Lagi setelah file sementara dibersihkan."
        }
        progress("Debian 12 ARM64 siap digunakan. Jalankan: apt update")
    }


    fun interactiveCommand(): Array<String> {
        val loader = binDir.walkTopDown().firstOrNull { it.isFile && it.name == "loader" }
        val args = mutableListOf(proot.absolutePath, "--link2symlink", "-0", "-r", rootfs.absolutePath,
            "-b", "/dev", "-b", "/proc", "-b", "/sys", "-w", "/root",
            "/bin/bash", "--login")
        return args.toTypedArray()
    }

    fun interactiveEnvironment(): Array<String> {
        val loader = binDir.walkTopDown().firstOrNull { it.isFile && it.name == "loader" }
        val env = mutableListOf(
            "HOME=/root", "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "TERM=xterm-256color", "LANG=C.UTF-8", "PROOT_TMP_DIR=${cache.absolutePath}"
        )
        if (loader != null) env.add("PROOT_LOADER=${loader.absolutePath}")
        return env.toTypedArray()
    }

    fun run(command: String, onLine: (String) -> Unit): Int {
        require(isInstalled()) { "Lingkungan Linux belum dipasang. Tekan INSTALL LINUX." }
        val loader = binDir.walkTopDown().firstOrNull { it.isFile && it.name == "loader" }
        val args = mutableListOf(proot.absolutePath, "--link2symlink", "-0", "-r", rootfs.absolutePath,
            "-b", "/dev", "-b", "/proc", "-b", "/sys", "-w", "/root", "/bin/sh", "-lc", command)
        val pb = ProcessBuilder(args).redirectErrorStream(true)
        val env = pb.environment()
        env["PROOT_TMP_DIR"] = cache.absolutePath
        env["HOME"] = "/root"; env["PATH"] = "/bin:/usr/bin:/sbin:/usr/sbin"
        env["TERM"] = "xterm-256color"
        if (loader != null) env["PROOT_LOADER"] = loader.absolutePath
        val p = pb.start()
        activeProcess = p
        try {
            p.inputStream.bufferedReader().useLines { lines -> lines.forEach(onLine) }
            return p.waitFor()
        } finally { activeProcess = null }
    }

    fun stop() { activeProcess?.destroyForcibly(); cancelled = true }

    private fun download(url: String, target: File) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".part")
        tmp.delete()
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        c.setRequestProperty("User-Agent", "UniversalLinuxTerminal/0.2")
        try {
            c.connect()
            check(c.responseCode in 200..299) { "Unduhan gagal: HTTP ${c.responseCode}" }
            c.inputStream.use { input -> FileOutputStream(tmp).use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    check(!cancelled) { "Unduhan dibatalkan." }
                    val n = input.read(buf); if (n < 0) break
                    output.write(buf, 0, n)
                }
            } }
            check(tmp.length() > 0) { "File unduhan kosong." }
            if (target.exists() && !target.delete()) error("Tidak dapat mengganti file unduhan lama.")
            check(tmp.renameTo(target)) { "Gagal menyimpan file unduhan." }
        } finally { c.disconnect(); tmp.delete() }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
