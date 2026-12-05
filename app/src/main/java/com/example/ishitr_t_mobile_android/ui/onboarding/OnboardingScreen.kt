package com.example.ishitr_t_mobile_android.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBrandLogo
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import org.koin.androidx.compose.koinViewModel

@Composable
fun OnboardingScreen(
    onOnboardingSuccess: (UserSession) -> Unit,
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
        onEvent = viewModel::onEvent,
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
    val inputBorderColor = if (hasError) {
        AppTheme.colorScheme.error
    } else {
        AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    }

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.dimensions.authContentHorizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(64.dp))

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
                Text(
                    text = state.nameLabel.uppercase(),
                    style = AppTheme.typography.cardOverline,
                    color = AppTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

                BasicTextField(
                    value = state.name,
                    onValueChange = { onEvent(OnboardingUiEvent.OnNameChanged(it)) },
                    enabled = !state.isLoading,
                    singleLine = true,
                    textStyle = AppTheme.typography.phoneInputText.copy(
                        color = AppTheme.colorScheme.onSurface
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words
                    ),
                    cursorBrush = SolidColor(AppTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppTheme.dimensions.phoneInputHeight)
                                .clip(AppTheme.shapes.inputFieldShape)
                                .background(AppTheme.colorScheme.surface)
                                .border(
                                    width = 1.5.dp,
                                    color = inputBorderColor,
                                    shape = AppTheme.shapes.inputFieldShape
                                )
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.name.isEmpty()) {
                                Text(
                                    text = state.namePlaceholder,
                                    style = AppTheme.typography.phoneInputText,
                                    color = AppTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            innerTextField()
                        }
                    }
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