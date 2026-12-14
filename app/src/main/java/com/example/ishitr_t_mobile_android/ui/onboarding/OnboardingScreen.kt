package com.example.ishitr_t_mobile_android.ui.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileAuthInput
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBackTopBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBrandLogo
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSectionTitle
import org.koin.androidx.compose.koinViewModel

@Composable
fun OnboardingScreen(
    onOnboardingSuccess: (UserSession) -> Unit,
    onBackClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is OnboardingUiEffect.Completed -> onOnboardingSuccess(effect.session)
            }
        }
    }

    OnboardingScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                OnboardingUiEvent.OnBackClick -> onBackClick()
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier
    )
}

@Composable
fun OnboardingScreenContent(
    state: OnboardingUiState,
    onEvent: (OnboardingUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasError = !state.errorMessage.isNullOrBlank()

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            TMobileBackTopBar(
                title = "",
                onBackClick = { onEvent(OnboardingUiEvent.OnBackClick) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.dimensions.authContentHorizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(36.dp))

            TMobileBrandLogo()

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = state.title,
                style = AppTheme.typography.authTitle,
                color = AppTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

            Text(
                text = state.subtitle,
                style = AppTheme.typography.authSubtitle,
                color = AppTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(36.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                TMobileSectionTitle(state.nameLabel.uppercase())

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

                TMobileAuthInput(
                    value = state.name,
                    onValueChange = { onEvent(OnboardingUiEvent.OnNameChanged(it)) },
                    placeholder = state.namePlaceholder,
                    enabled = !state.isLoading,
                    isError = hasError,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingMedium))

                Text(
                    text = state.errorMessage ?: state.helperText,
                    style = AppTheme.typography.warningSubtitle,
                    color = if (hasError) {
                        AppTheme.colorScheme.error
                    } else {
                        AppTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            TMobilePrimaryButton(
                text = if (state.isLoading) "Сохранение..." else state.submitButtonText,
                shape = AppTheme.shapes.actionButtonShape,
                enabled = state.isSubmitEnabled,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(AppTheme.dimensions.authButtonHeight),
                onClick = { onEvent(OnboardingUiEvent.OnSubmitClick) }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingScreenPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        OnboardingScreenContent(
            state = OnboardingUiState(name = "Иван"),
            onEvent = {}
        )
    }
}