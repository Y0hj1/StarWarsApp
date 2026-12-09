package ru.urfu.starwars.feature.profile.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.urfu.starwars.core.common.di.IoDispatcher
import ru.urfu.starwars.feature.profile.domain.model.Profile
import ru.urfu.starwars.feature.profile.domain.model.ProfileReadError
import ru.urfu.starwars.feature.profile.domain.model.ResumeDownload
import ru.urfu.starwars.feature.profile.domain.repository.ProfileRepository
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Профиль — небольшая структура из нескольких строк, поэтому храним её JSON-файлом
 * во внутреннем хранилище приложения (filesDir/profile/profile.json).
 * Аватарку копируем рядом, чтобы URI не «протух» после перезапуска или удаления фото из галереи.
 */
@Singleton
class ProfileRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val resumeDownloader: ResumeDownloader,
    private val json: Json,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ProfileRepository {

    private val profileDir = File(context.filesDir, "profile")
    private val profileFile = File(profileDir, "profile.json")
    private val avatarsDir = File(profileDir, "avatars")

    private val cache = MutableStateFlow<Profile?>(null)
    private val readError = MutableStateFlow<ProfileReadError?>(null)
    private val mutex = Mutex()

    private val fileProviderAuthority = "${context.packageName}.fileprovider"

    override fun observeProfile(): Flow<Profile> = flow {
        ensureLoaded()
        emitAll(cache.filterNotNull())
    }.flowOn(ioDispatcher)

    override fun observeReadError(): Flow<ProfileReadError?> = flow {
        ensureLoaded()
        emitAll(readError)
    }.flowOn(ioDispatcher)

    private suspend fun ensureLoaded() {
        if (cache.value == null) {
            mutex.withLock {
                if (cache.value == null) cache.value = readProfile()
            }
        }
    }

    override suspend fun saveProfile(profile: Profile) = withContext(ioDispatcher) {
        mutex.withLock {
            profileDir.mkdirs()
            // Пишем во временный файл и переименовываем, чтобы не получить битый JSON при сбое
            val tmp = File(profileDir, "profile.json.tmp")
            tmp.writeText(json.encodeToString(ProfileDto.serializer(), profile.toDto()))
            if (!tmp.renameTo(profileFile)) {
                profileFile.delete()
                tmp.renameTo(profileFile)
            }
            cache.value = profile
            readError.value = null
            deleteUnusedAvatars(keep = profile.avatarUri)
        }
    }

    override suspend fun importAvatar(sourceUri: String): String = withContext(ioDispatcher) {
        avatarsDir.mkdirs()
        val target = File(avatarsDir, "avatar_${System.currentTimeMillis()}.jpg")
        val input = context.contentResolver.openInputStream(Uri.parse(sourceUri))
            ?: throw IOException("Cannot open image: $sourceUri")
        input.use { source -> target.outputStream().use { source.copyTo(it) } }
        Uri.fromFile(target).toString()
    }

    override fun createCameraOutputUri(): String {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, fileProviderAuthority, file).toString()
    }

    override fun downloadResume(url: String): Flow<ResumeDownload> = resumeDownloader.download(url)

    /**
     * Не глотаем ошибку молча: пишем её в лог, сохраняем копию повреждённого файла,
     * чтобы данные не пропали, и сообщаем об ошибке экрану через [readError].
     */
    private fun readProfile(): Profile {
        if (!profileFile.exists()) return Profile()
        return try {
            json.decodeFromString(ProfileDto.serializer(), profileFile.readText()).toDomain()
        } catch (e: Exception) {
            // SerializationException / IllegalArgumentException — битый JSON, IOException — файл не читается
            Log.e(TAG, "Не удалось прочитать ${profileFile.absolutePath}", e)
            val backup = File(profileDir, "profile_broken_${System.currentTimeMillis()}.json")
            val backupName = if (profileFile.renameTo(backup)) backup.name else null
            readError.value = ProfileReadError(backupFileName = backupName)
            Profile()
        }
    }

    private fun deleteUnusedAvatars(keep: String?) {
        val keepName = keep?.let { Uri.parse(it).lastPathSegment }
        avatarsDir.listFiles()?.forEach { file ->
            if (file.name != keepName) file.delete()
        }
    }

    private companion object {
        const val TAG = "ProfileRepository"
    }
}
