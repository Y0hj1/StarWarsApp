package ru.urfu.starwars.feature.profile.domain.usecase

import kotlinx.coroutines.flow.Flow
import ru.urfu.starwars.feature.profile.domain.model.Profile
import ru.urfu.starwars.feature.profile.domain.model.ProfileFieldError
import ru.urfu.starwars.feature.profile.domain.model.ProfileReadError
import ru.urfu.starwars.feature.profile.domain.model.ResumeDownload
import ru.urfu.starwars.feature.profile.domain.model.ReminderSchedule
import ru.urfu.starwars.feature.profile.domain.repository.LessonReminderScheduler
import ru.urfu.starwars.feature.profile.domain.repository.ProfileRepository
import javax.inject.Inject

class ObserveProfileUseCase @Inject constructor(
    private val repository: ProfileRepository,
) {
    operator fun invoke(): Flow<Profile> = repository.observeProfile()
}

class ObserveProfileReadErrorUseCase @Inject constructor(
    private val repository: ProfileRepository,
) {
    operator fun invoke(): Flow<ProfileReadError?> = repository.observeReadError()
}

class SaveProfileUseCase @Inject constructor(
    private val repository: ProfileRepository,
) {
    suspend operator fun invoke(profile: Profile) = repository.saveProfile(
        profile.copy(
            fullName = profile.fullName.trim(),
            position = profile.position.trim(),
            resumeUrl = profile.resumeUrl.trim(),
            lessonTime = profile.lessonTime.trim(),
        ),
    )
}

/**
 * Ставит напоминание о начале пары на сегодня в указанное время.
 * Если это время сегодня уже прошло — на завтра.
 */
class ScheduleLessonReminderUseCase @Inject constructor(
    private val scheduler: LessonReminderScheduler,
) {
    operator fun invoke(lessonTime: String, ownerName: String): ReminderSchedule {
        val (hour, minute) = requireNotNull(ProfileValidator.parseTime(lessonTime)) {
            "Invalid time: $lessonTime"
        }
        return scheduler.schedule(hour = hour, minute = minute, ownerName = ownerName)
    }
}

class ImportAvatarUseCase @Inject constructor(
    private val repository: ProfileRepository,
) {
    suspend operator fun invoke(sourceUri: String): String = repository.importAvatar(sourceUri)
}

class CreateCameraOutputUseCase @Inject constructor(
    private val repository: ProfileRepository,
) {
    operator fun invoke(): String = repository.createCameraOutputUri()
}

class DownloadResumeUseCase @Inject constructor(
    private val repository: ProfileRepository,
) {
    operator fun invoke(url: String): Flow<ResumeDownload> = repository.downloadResume(url.trim())
}

/**
 * Валидация полей профиля — чистая логика, без Android-зависимостей.
 * Возвращает код ошибки, а текст для пользователя выбирает слой представления (strings.xml).
 */
object ProfileValidator {

    private val urlRegex = Regex("^https?://[^\\s/$.?#].[^\\s]*$", RegexOption.IGNORE_CASE)

    fun validateName(name: String): ProfileFieldError? =
        if (name.isBlank()) ProfileFieldError.NAME_EMPTY else null

    private val timeRegex = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")

    /** "18:30" -> (18, 30), ерунда -> null */
    fun parseTime(value: String): Pair<Int, Int>? =
        timeRegex.matchEntire(value.trim())?.destructured?.let { (h, m) -> h.toInt() to m.toInt() }

    fun validateLessonTime(value: String): ProfileFieldError? = when {
        value.isBlank() -> ProfileFieldError.LESSON_TIME_EMPTY
        parseTime(value) == null -> ProfileFieldError.LESSON_TIME_INVALID
        else -> null
    }

    fun validateResumeUrl(url: String): ProfileFieldError? = when {
        url.isBlank() -> null
        !urlRegex.matches(url.trim()) -> ProfileFieldError.RESUME_URL_INVALID
        else -> null
    }
}
