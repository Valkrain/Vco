package com.example.game.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.game.core.SaveSnapshot

data class ExternalBackupUiState(
    val folderUri: String? = null,
    val folderLabel: String = "",
    val autoMirror: Boolean = true,
    val lastSyncedAtMs: Long = 0L,
    val remoteBackupSummary: BackupSummary? = null,
    val statusMessage: String? = null,
    val isBusy: Boolean = false,
) {
    val isLinked: Boolean get() = !folderUri.isNullOrBlank()
    val hasBackupFile: Boolean get() = remoteBackupSummary != null
}

/**
 * Manages zero-permission external folder backups using Android's Storage Access Framework (SAF).
 * Files saved inside a user-picked shared folder (e.g., Documents/VoidCraftSaves) survive app
 * uninstall and reinstall, without requesting broad or sensitive storage permissions.
 */
class ExternalBackupManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "voidcraft_external_backup"
        private const val KEY_TREE_URI = "tree_uri"
        private const val KEY_FOLDER_LABEL = "folder_label"
        private const val KEY_AUTO_MIRROR = "auto_mirror"
        private const val KEY_LAST_SYNCED_AT = "last_synced_at"
    }

    fun initialState(): ExternalBackupUiState {
        val uriStr = prefs.getString(KEY_TREE_URI, null)
        val label = prefs.getString(KEY_FOLDER_LABEL, "") ?: ""
        val autoMirror = prefs.getBoolean(KEY_AUTO_MIRROR, true)
        val lastSynced = prefs.getLong(KEY_LAST_SYNCED_AT, 0L)
        return ExternalBackupUiState(
            folderUri = uriStr,
            folderLabel = label,
            autoMirror = autoMirror,
            lastSyncedAtMs = lastSynced,
        )
    }

    fun shouldAutoMirror(): Boolean =
        !prefs.getString(KEY_TREE_URI, null).isNullOrBlank() &&
            prefs.getBoolean(KEY_AUTO_MIRROR, true)

    fun linkFolder(uri: Uri): ExternalBackupUiState {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { appContext.contentResolver.takePersistableUriPermission(uri, flags) }

        val label = resolveFolderLabel(uri)
        prefs.edit {
            putString(KEY_TREE_URI, uri.toString())
            putString(KEY_FOLDER_LABEL, label)
        }
        val summary = inspectBackupInTree(uri)
        return currentState(
            remoteSummary = summary,
            statusMessage = if (summary != null) {
                "Linked \"$label\" — backup found (${summary.blocksMined} breaks)"
            } else {
                "Linked \"$label\" — ready for external backups"
            },
        )
    }

    fun unlinkFolder(): ExternalBackupUiState {
        val oldUri = prefs.getString(KEY_TREE_URI, null)
        if (!oldUri.isNullOrBlank()) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { appContext.contentResolver.releasePersistableUriPermission(oldUri.toUri(), flags) }
        }
        prefs.edit {
            remove(KEY_TREE_URI)
            remove(KEY_FOLDER_LABEL)
            putLong(KEY_LAST_SYNCED_AT, 0L)
        }
        return ExternalBackupUiState(
            folderUri = null,
            folderLabel = "",
            autoMirror = prefs.getBoolean(KEY_AUTO_MIRROR, true),
            lastSyncedAtMs = 0L,
            remoteBackupSummary = null,
            statusMessage = "External backup folder unlinked",
        )
    }

    fun setAutoMirror(enabled: Boolean): ExternalBackupUiState {
        prefs.edit { putBoolean(KEY_AUTO_MIRROR, enabled) }
        return refreshState(statusMessage = null)
    }

    fun refreshState(statusMessage: String? = null): ExternalBackupUiState {
        val uriStr = prefs.getString(KEY_TREE_URI, null)
        val summary = uriStr?.let { runCatching { inspectBackupInTree(it.toUri()) }.getOrNull() }
        return currentState(remoteSummary = summary, statusMessage = statusMessage)
    }

    fun currentState(
        remoteSummary: BackupSummary? = null,
        statusMessage: String? = null,
        isBusy: Boolean = false,
    ): ExternalBackupUiState = ExternalBackupUiState(
        folderUri = prefs.getString(KEY_TREE_URI, null),
        folderLabel = prefs.getString(KEY_FOLDER_LABEL, "") ?: "",
        autoMirror = prefs.getBoolean(KEY_AUTO_MIRROR, true),
        lastSyncedAtMs = prefs.getLong(KEY_LAST_SYNCED_AT, 0L),
        remoteBackupSummary = remoteSummary,
        statusMessage = statusMessage,
        isBusy = isBusy,
    )

    fun writeBackup(snapshot: SaveSnapshot): Result<BackupSummary> = runCatching {
        val treeUri = prefs.getString(KEY_TREE_URI, null)?.toUri()
            ?: error("No external folder selected")
        val resolver = appContext.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val now = System.currentTimeMillis()
        val encoded = WorldBackupCodec.encode(snapshot, savedAtMs = now)

        val existingDocUri = findChildBackupUri(treeUri, treeDocId)
        if (existingDocUri != null) {
            val wroteTruncated = runCatching {
                resolver.openOutputStream(existingDocUri, "wt")?.use { stream ->
                    stream.write(encoded)
                    stream.flush()
                    true
                } ?: false
            }.getOrDefault(false)

            if (!wroteTruncated) {
                runCatching { DocumentsContract.deleteDocument(resolver, existingDocUri) }
                val recreated = DocumentsContract.createDocument(
                    resolver,
                    parentDocUri,
                    "application/octet-stream",
                    WorldBackupCodec.BACKUP_FILE_NAME,
                ) ?: error("Unable to create backup file in selected folder")
                resolver.openOutputStream(recreated, "w")?.use { stream ->
                    stream.write(encoded)
                    stream.flush()
                } ?: error("Unable to open backup output stream")
            }
        } else {
            val created = DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                "application/octet-stream",
                WorldBackupCodec.BACKUP_FILE_NAME,
            ) ?: error("Unable to create backup file in selected folder")
            resolver.openOutputStream(created, "w")?.use { stream ->
                stream.write(encoded)
                stream.flush()
            } ?: error("Unable to open backup output stream")
        }

        prefs.edit { putLong(KEY_LAST_SYNCED_AT, now) }
        BackupSummary(
            worldMode = snapshot.meta.worldMode,
            blocksMined = snapshot.meta.blocksMined,
            phaseIndex = snapshot.meta.phaseIndex,
            islandTier = snapshot.meta.islandTier,
            savedAtMs = now,
        )
    }

    fun readBackup(): Result<DecodedWorldBackup> = runCatching {
        val treeUri = prefs.getString(KEY_TREE_URI, null)?.toUri()
            ?: error("No external folder selected")
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val fileUri = findChildBackupUri(treeUri, treeDocId)
            ?: error("No ${WorldBackupCodec.BACKUP_FILE_NAME} found in selected folder")
        val bytes = appContext.contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
            ?: error("Unable to read backup file")
        WorldBackupCodec.decode(bytes)
    }

    private fun inspectBackupInTree(treeUri: Uri): BackupSummary? = runCatching {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val fileUri = findChildBackupUri(treeUri, treeDocId) ?: return null
        val bytes = appContext.contentResolver.openInputStream(fileUri)?.use { it.readBytes() } ?: return null
        WorldBackupCodec.inspectSummary(bytes)
    }.getOrNull()

    private fun findChildBackupUri(treeUri: Uri, treeDocId: String): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (idIdx < 0 || nameIdx < 0) return null
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIdx) == WorldBackupCodec.BACKUP_FILE_NAME) {
                    val docId = cursor.getString(idIdx)
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return null
    }

    private fun resolveFolderLabel(treeUri: Uri): String {
        runCatching {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            appContext.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val display = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (!display.isNullOrBlank()) return display
                }
            }
            val cleaned = treeDocId.substringAfter(':', treeDocId).trim('/')
            if (cleaned.isNotBlank()) return cleaned
        }
        return treeUri.lastPathSegment?.substringAfter(':', treeUri.lastPathSegment ?: "Saved Folder")
            ?.ifBlank { "Saved Folder" } ?: "Saved Folder"
    }
}
