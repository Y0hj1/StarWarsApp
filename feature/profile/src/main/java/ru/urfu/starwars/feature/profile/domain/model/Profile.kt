package ru.urfu.starwars.feature.profile.domain.model

import java.io.IOException

data class Profile(
    val fullName: String = "",
    val position: String = "",
    /** URI аватарки на устройстве (копия во внутреннем хранилище приложения). */
    val avatarUri: String? = null,
    /** Ссылка на резюме/портфолио в сети, например pdf. */
    val resumeUrl: String = "",
    /** Время любимой пары в формате HH:mm. */
    val lessonTime: String = "",
) {
    val isEmpty: Boolean
        get() = fullName.isBlank() && position.isBlank() && avatarUri == null &&
            resumeUrl.isBlank() && lessonTime.isBlank()
}

/**
 * Сохранённый профиль не удалось прочитать (файл повреждён).
 * [backupFileName] — имя копии повреждённого файла, чтобы данные не пропали молча; null, если копию сделать не удалось.
 */
data class ProfileReadError(val backupFileName: String?)

/** Ошибки заполнения полей профиля. Тексты для них выбирает слой представления. */
enum class ProfileFieldError {
    NAME_EMPTY,
    RESUME_URL_INVALID,
    LESSON_TIME_EMPTY,
    LESSON_TIME_INVALID,
}

/** Когда сработает напоминание. */
data class ReminderSchedule(
    val triggerAtMillis: Long,
    val isTomorrow: Boolean,
)

/** Скачанный файл: content:// URI, который можно отдать просмотрщику, и его MIME-тип. */
data class DownloadedFile(
    val uri: String,
    val mimeType: String,
)

/** Этапы скачивания резюме. */
sealed interface ResumeDownload {
    /** Идёт скачивание; [percent] = null, пока размер файла неизвестен. */
    data class InProgress(val percent: Int?) : ResumeDownload

    /** Нет сети — DownloadManager сам продолжит, когда она появится. */
    data object WaitingForNetwork : ResumeDownload

    data class Completed(val file: DownloadedFile) : ResumeDownload
}

/** Скачивание завершилось ошибкой; [httpCode] — код ответа сервера, если ошибка пришла от него. */
class ResumeDownloadException(val httpCode: Int?) : IOException("Resume download failed, http code: $httpCode")
