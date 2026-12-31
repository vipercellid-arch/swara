// BackupCloud.kt

package com.swara.music.backup

import java.io.File

/** the clouds a backup can go to, by the name saved with the account */
enum class CloudKind(val label: String) {
    GoogleDrive("Google Drive"),
    Dropbox("Dropbox"),
    OneDrive("OneDrive"),
    WebDav("WebDAV"),
}

/** one backup zip sitting in the cloud */
data class CloudBackupFile(
    // what the cloud needs to fetch or delete it again: a dropbox id, a onedrive item id or the file name on a webdav server
    val id: String,
    val name: String,
    val bytes: Long,
    val modifiedAt: Long,
) {
    /** the phone it came from, read back out of the name the backup was given */
    val device: String get() = BackupNames.deviceOf(name)
}

/** what every cloud does with backups, always inside mochy's own folder there */
interface BackupCloud {
    suspend fun upload(file: File, name: String, onProgress: (Float) -> Unit)
    suspend fun list(): List<CloudBackupFile>
    suspend fun download(backup: CloudBackupFile, into: File, onProgress: (Float) -> Unit)
    suspend fun delete(backup: CloudBackupFile)
}

/** the kinds of trouble a cloud can run into, each with its own message on screen */
enum class CloudProblem { Offline, SignedOut, WrongLogin, BadAddress, NotFound, NotWebDav, Full, NoRoom, Busy, Denied, Expired }

class CloudException(val problem: CloudProblem, cause: Throwable? = null) : Exception(problem.name, cause)

/** how backups are named: swara-backup-<phone>-<date>-<time>.zip, so each phone keeps and trims only its own */
object BackupNames {
    /** Swara v2.4.0: 1 file sinkronisasi tunggal untuk seluruh perangkat dalam 1 akun Google Drive */
    const val CanonicalSyncFile = "swara-cloud-sync.zip"

    private const val Prefix = "swara-backup-"
    private const val Suffix = ".zip"
    private val Stamp = Regex("-\\d{8}-\\d{6}$")

    /** this phone's model as a safe file-name piece, like redmi-note-11-pro */
    fun thisDevice(model: String): String =
        model.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(32).ifEmpty { "phone" }

    fun newName(device: String, stamp: String): String = "$Prefix$device-$stamp$Suffix"

    fun singleDeviceName(device: String): String = CanonicalSyncFile

    /** true for the canonical single-account sync file or any legacy Swara backup zip */
    fun isBackup(name: String): Boolean =
        name == CanonicalSyncFile ||
            (name.startsWith(Prefix) && name.endsWith(Suffix) && name.length > Prefix.length + Suffix.length)

    fun isFrom(name: String, device: String): Boolean = isBackup(name) && (name == CanonicalSyncFile || deviceOf(name) == device)

    fun deviceOf(name: String): String =
        if (name == CanonicalSyncFile) "Sinkronisasi Cloud Swara"
        else name.removePrefix(Prefix).removeSuffix(Suffix).replace(Stamp, "")
}
