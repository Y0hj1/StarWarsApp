package ru.urfu.starwars.feature.profile.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.urfu.starwars.feature.profile.domain.model.Profile
import ru.urfu.starwars.feature.profile.domain.model.ProfileReadError
import ru.urfu.starwars.feature.profile.domain.model.ResumeDownload

interface ProfileRepository {

    fun observeProfile(): Flow<Profile>

    /** Ошибка чтения сохранённого профиля; null — всё в порядке. Сбрасывается после сохранения нового профиля. */
    fun observeReadError(): Flow<ProfileReadError?>

    suspend fun saveProfile(profile: Profile)

    /** Копирует выбранную картинку (из галереи или камеры) во внутреннее хранилище, возвращает её URI. */
    suspend fun importAvatar(sourceUri: String): String

    /** URI временного файла, куда камера запишет снимок. */
    fun createCameraOutputUri(): String

    /** Скачивает резюме, сообщая о ходе загрузки; последний элемент — [ResumeDownload.Completed]. */
    fun downloadResume(url: String): Flow<ResumeDownload>
}
