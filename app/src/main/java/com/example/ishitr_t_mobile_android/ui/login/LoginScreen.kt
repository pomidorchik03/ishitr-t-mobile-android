package com.example.ishitr_t_mobile_android.ui.login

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBackTopBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBrandLogo
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton

@Composable
fun LoginScreen(
    viewModel: LoginViewModel = remember { LoginViewModel() },
    onBackClick: () -> Unit = {},
    onNavigateToVerification: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    LoginScreenContent(
        state = uiState,
        onEvent = { event ->
            when (event) {
                LoginUiEvent.OnBackClick -> onBackClick()
                LoginUiEvent.OnGetCodeClick -> onNavigateToVerification(uiState.phoneNumber)
                else -> viewModel.onEvent(event)
            }
        }
    )
}

@Composable
fun LoginScreenContent(
    state: LoginUiState,
    onEvent: (LoginUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val phoneFieldValue = TextFieldValue(
        text = state.phoneNumber,
        selection = TextRange(state.phoneNumber.length)
    )

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            TMobileBackTopBar(
                title = "",
                onBackClick = { onEvent(LoginUiEvent.OnBackClick) }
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
                text = state.brandTitle,
                style = AppTheme.typography.authTitle,
                color = AppTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

            Text(
                text = state.brandSubtitle,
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
                    text = state.phoneLabel.uppercase(),
                    style = AppTheme.typography.cardOverline,
                    color = AppTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

                BasicTextField(
                    value = phoneFieldValue,
                    onValueChange = { newValue ->
                        onEvent(LoginUiEvent.OnPhoneNumberChanged(newValue.text))
                    },
                    singleLine = true,
                    textStyle = AppTheme.typography.phoneInputText.copy(
                        color = AppTheme.colorScheme.onSurface
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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
                                    color = AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    shape = AppTheme.shapes.inputFieldShape
                                )
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.phoneNumber.isEmpty()) {
                                Text(
                                    text = state.phonePlaceholder,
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
                    text = state.phoneHelperText,
                    style = AppTheme.typography.warningSubtitle,
                    color = AppTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            TMobilePrimaryButton(
                text = state.submitButtonText,
                shape = AppTheme.shapes.actionButtonShape,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(AppTheme.dimensions.authButtonHeight),
                onClick = { onEvent(LoginUiEvent.OnGetCodeClick) }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun LoginScreenPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        LoginScreenContent(
            state = LoginUiState(),
            onEvent = {}
        )
    }
}