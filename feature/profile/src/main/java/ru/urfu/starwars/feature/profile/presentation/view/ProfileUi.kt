package ru.urfu.starwars.feature.profile.presentation.view

import ru.urfu.starwars.feature.profile.R
import ru.urfu.starwars.feature.profile.domain.model.Profile
import ru.urfu.starwars.feature.profile.domain.model.ProfileReadError
import ru.urfu.starwars.feature.profile.domain.model.ResumeDownload
import ru.urfu.starwars.feature.profile.domain.model.ResumeDownloadException
import ru.urfu.starwars.core.ui.text.UiText
import ru.urfu.starwars.core.ui.text.uiText

/** Готовые к отрисовке данные профиля: экран ничего не вычисляет и не форматирует. */
data class ProfileUi(
    val isEmpty: Boolean,
    val displayName: UiText,
    val position: String?,
    val avatarUri: String?,
    val avatarDescription: UiText,
    val resumeHint: UiText?,
    val lessonTimeLabel: UiText?,
)

/** Состояние кнопки «Резюме». */
data class ResumeButtonUi(
    val text: UiText,
    val isLoading: Boolean,
    val isEnabled: Boolean,
)

internal object ProfileUiMapper {

    fun toUi(profile: Profile): ProfileUi = ProfileUi(
        isEmpty = profile.isEmpty,
        displayName = profile.fullName.takeIf { it.isNotBlank() }
            ?.let { UiText.Plain(it) }
            ?: uiText(R.string.profile_no_name),
        position = profile.position.takeIf { it.isNotBlank() },
        avatarUri = profile.avatarUri,
        avatarDescription = if (profile.fullName.isBlank()) {
            uiText(R.string.profile_avatar)
        } else {
            uiText(R.string.profile_avatar_of, profile.fullName)
        },
        resumeHint = if (profile.resumeUrl.isBlank()) uiText(R.string.profile_resume_not_set) else null,
        lessonTimeLabel = profile.lessonTime.takeIf { it.isNotBlank() }
            ?.let { uiText(R.string.profile_lesson_time_label, it) },
    )

    fun resumeButton(profile: Profile?, download: ResumeDownload?): ResumeButtonUi {
        val isLoading = download != null && download !is ResumeDownload.Completed
        val text = when (download) {
            is ResumeDownload.InProgress -> download.percent
                ?.let { uiText(R.string.profile_resume_downloading_progress, it) }
                ?: uiText(R.string.profile_resume_downloading)
            ResumeDownload.WaitingForNetwork -> uiText(R.string.profile_resume_waiting_network)
            is ResumeDownload.Completed, null -> uiText(R.string.profile_resume)
        }
        return ResumeButtonUi(
            text = text,
            isLoading = isLoading,
            isEnabled = !profile?.resumeUrl.isNullOrBlank() && !isLoading,
        )
    }

    fun readErrorMessage(error: ProfileReadError): UiText =
        error.backupFileName
            ?.let { uiText(R.string.profile_read_error_backup, it) }
            ?: uiText(R.string.profile_read_error_no_backup)

    fun downloadErrorMessage(error: Throwable): UiText =
        (error as? ResumeDownloadException)?.httpCode
            ?.let { uiText(R.string.profile_resume_error_http, it) }
            ?: uiText(R.string.profile_resume_error)
}
