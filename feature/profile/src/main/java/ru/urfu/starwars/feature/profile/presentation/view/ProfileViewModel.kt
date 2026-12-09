package ru.urfu.starwars.feature.profile.presentation.view

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.urfu.starwars.feature.profile.R
import ru.urfu.starwars.feature.profile.domain.model.ResumeDownload
import ru.urfu.starwars.feature.profile.domain.usecase.DownloadResumeUseCase
import ru.urfu.starwars.feature.profile.domain.usecase.ObserveProfileReadErrorUseCase
import ru.urfu.starwars.feature.profile.domain.usecase.ObserveProfileUseCase
import ru.urfu.starwars.core.ui.text.UiText
import ru.urfu.starwars.core.ui.text.uiText
import javax.inject.Inject

data class ProfileUiState(
    val profile: ProfileUi? = null,
    val resumeButton: ResumeButtonUi? = null,
    /** Сообщение, если сохранённый профиль не удалось прочитать. */
    val readErrorMessage: UiText? = null,
)

sealed interface ProfileEvent {
    data class OpenFile(val uri: String, val mimeType: String) : ProfileEvent
    data class ShowMessage(val text: UiText) : ProfileEvent
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    observeProfile: ObserveProfileUseCase,
    observeReadError: ObserveProfileReadErrorUseCase,
    private val downloadResume: DownloadResumeUseCase,
) : ViewModel() {

    /** Текущий этап скачивания резюме; null — скачивание не идёт. */
    private val download = MutableStateFlow<ResumeDownload?>(null)
    private var downloadJob: Job? = null

    /** Доменный профиль: из него берём ссылку на резюме. */
    private val profile = observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val state: StateFlow<ProfileUiState> =
        combine(profile, observeReadError(), download) { current, readError, downloadStep ->
            ProfileUiState(
                profile = current?.let(ProfileUiMapper::toUi),
                resumeButton = ProfileUiMapper.resumeButton(current, downloadStep),
                readErrorMessage = readError?.let(ProfileUiMapper::readErrorMessage),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    private val _events = Channel<ProfileEvent>(Channel.BUFFERED)
    val events: Flow<ProfileEvent> = _events.receiveAsFlow()

    /** «Резюме»: ставим загрузку в DownloadManager, показываем прогресс и открываем готовый файл. */
    fun onResumeClick() {
        val url = profile.value?.resumeUrl.orEmpty()
        if (url.isBlank() || downloadJob?.isActive == true) return
        downloadJob = downloadResume(url)
            .onEach { step ->
                if (step is ResumeDownload.Completed) {
                    download.value = null
                    _events.send(ProfileEvent.OpenFile(step.file.uri, step.file.mimeType))
                } else {
                    download.value = step
                }
            }
            .catch { error ->
                download.value = null
                _events.send(ProfileEvent.ShowMessage(ProfileUiMapper.downloadErrorMessage(error)))
            }
            .launchIn(viewModelScope)
    }

    fun onOpenFileFailed() {
        viewModelScope.launch {
            _events.send(ProfileEvent.ShowMessage(uiText(R.string.profile_resume_no_viewer)))
        }
    }
}
