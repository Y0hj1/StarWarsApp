package ru.urfu.starwars.feature.profile.presentation.view

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.urfu.starwars.feature.profile.R
import ru.urfu.starwars.feature.profile.presentation.common.ProfileAvatar
import ru.urfu.starwars.core.ui.components.FullScreenLoading
import ru.urfu.starwars.core.ui.text.UiText
import ru.urfu.starwars.core.ui.text.asString

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onEditClick: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ProfileEvent.OpenFile -> {
                    val intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(Uri.parse(event.uri), event.mimeType)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        context.startActivity(intent)
                    } catch (e: ActivityNotFoundException) {
                        viewModel.onOpenFileFailed()
                    }
                }
                is ProfileEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text.asString(context))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_title)) },
                actions = {
                    IconButton(onClick = onEditClick) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.profile_edit))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        val profile = state.profile
        val resumeButton = state.resumeButton
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (profile == null || resumeButton == null) {
                FullScreenLoading()
            } else {
                ProfileContent(
                    profile = profile,
                    resumeButton = resumeButton,
                    readErrorMessage = state.readErrorMessage,
                    onResumeClick = viewModel::onResumeClick,
                    onEditClick = onEditClick,
                )
            }
        }
    }
}

@Composable
private fun ProfileContent(
    profile: ProfileUi,
    resumeButton: ResumeButtonUi,
    readErrorMessage: UiText?,
    onResumeClick: () -> Unit,
    onEditClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        readErrorMessage?.let { ReadErrorCard(it) }

        ProfileAvatar(
            uri = profile.avatarUri,
            contentDescription = profile.avatarDescription.asString(),
            size = 140.dp,
        )

        if (profile.isEmpty) {
            Text(stringResource(R.string.profile_empty_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.profile_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            OutlinedButton(onClick = onEditClick) { Text(stringResource(R.string.profile_fill)) }
            return@Column
        }

        Text(
            profile.displayName.asString(),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        profile.position?.let { position ->
            Text(
                position,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        profile.lessonTimeLabel?.let { label ->
            AssistChip(
                onClick = {},
                label = { Text(label.asString()) },
                leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null) },
            )
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onResumeClick,
            enabled = resumeButton.isEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (resumeButton.isLoading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.Description, contentDescription = null)
            }
            Spacer(Modifier.width(8.dp))
            Text(resumeButton.text.asString())
        }
        profile.resumeHint?.let { hint ->
            Text(
                hint.asString(),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Профиль не удалось прочитать: показываем, что случилось, вместо молчаливого пустого профиля. */
@Composable
private fun ReadErrorCard(message: UiText) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.profile_read_error_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(message.asString(), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
