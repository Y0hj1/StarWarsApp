package ru.urfu.starwars.feature.profile.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import ru.urfu.starwars.feature.profile.R
import ru.urfu.starwars.core.common.di.IoDispatcher
import ru.urfu.starwars.feature.profile.domain.model.DownloadedFile
import ru.urfu.starwars.feature.profile.domain.model.ResumeDownload
import ru.urfu.starwars.feature.profile.domain.model.ResumeDownloadException
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Скачивание резюме через системный DownloadManager.
 * Загрузка идёт в системном сервисе: она продолжается, даже если приложение свернули или выгрузили,
 * а прогресс и уведомление DownloadManager показывает сам. Мы только опрашиваем статус по id
 * и берём путь к готовому файлу из query(), а не собираем его сами.
 */
@Singleton
class ResumeDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    private val downloadManager: DownloadManager = requireNotNull(context.getSystemService())
    private val fileProviderAuthority = "${context.packageName}.fileprovider"

    fun download(url: String): Flow<ResumeDownload> = flow {
        val extension = MimeTypeMap.getFileExtensionFromUrl(url).orEmpty().lowercase().ifBlank { "pdf" }
        val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: throw IOException("External storage is not available")
        // Старые копии резюме больше не нужны
        downloadsDir.listFiles { file -> file.name.startsWith(FILE_PREFIX) }?.forEach { it.delete() }

        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(context.getString(R.string.profile_resume_download_title))
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            // App-specific папка Download: разрешения на запись не нужны ни на одной версии Android
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                "$FILE_PREFIX${System.currentTimeMillis()}.$extension",
            )
        val downloadId = downloadManager.enqueue(request)
        emit(ResumeDownload.InProgress(percent = null))

        // Если экран закроют и подписка отменится, загрузка в DownloadManager всё равно продолжится
        while (true) {
            val info = query(downloadId) ?: throw ResumeDownloadException(httpCode = null)
            when (info.status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    emit(ResumeDownload.Completed(info.toDownloadedFile(extension)))
                    return@flow
                }
                DownloadManager.STATUS_FAILED ->
                    // Для ошибок HTTP DownloadManager кладёт в COLUMN_REASON сам код ответа
                    throw ResumeDownloadException(httpCode = info.reason.takeIf { it in 400..599 })
                DownloadManager.STATUS_PAUSED -> emit(
                    if (info.reason in WAITING_FOR_NETWORK_REASONS) {
                        ResumeDownload.WaitingForNetwork
                    } else {
                        ResumeDownload.InProgress(info.percent)
                    },
                )
                else -> emit(ResumeDownload.InProgress(info.percent))
            }
            delay(POLL_INTERVAL_MS)
        }
    }.distinctUntilChanged().flowOn(ioDispatcher)

    private fun query(downloadId: Long): DownloadInfo? =
        downloadManager.query(DownloadManager.Query().setFilterById(downloadId))?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            DownloadInfo(
                status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)),
                localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)),
                mediaType = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE)),
                downloadedBytes = cursor.getLong(
                    cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
                ),
                totalBytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
            )
        }

    /** Путь к файлу берём из COLUMN_LOCAL_URI и отдаём просмотрщику через FileProvider. */
    private fun DownloadInfo.toDownloadedFile(extension: String): DownloadedFile {
        val path = localUri?.let { Uri.parse(it).path } ?: throw IOException("Downloaded file is not found")
        val mimeType = mediaType?.takeUnless { it.isBlank() || it == "application/octet-stream" }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/pdf"
        return DownloadedFile(
            uri = FileProvider.getUriForFile(context, fileProviderAuthority, File(path)).toString(),
            mimeType = mimeType,
        )
    }

    private data class DownloadInfo(
        val status: Int,
        val reason: Int,
        val localUri: String?,
        val mediaType: String?,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) {
        val percent: Int?
            get() = if (totalBytes > 0) (downloadedBytes * 100 / totalBytes).toInt() else null
    }

    private companion object {
        const val FILE_PREFIX = "resume_"
        const val POLL_INTERVAL_MS = 500L
        val WAITING_FOR_NETWORK_REASONS = setOf(
            DownloadManager.PAUSED_WAITING_FOR_NETWORK,
            DownloadManager.PAUSED_WAITING_TO_RETRY,
            DownloadManager.PAUSED_QUEUED_FOR_WIFI,
        )
    }
}
