package com.example.ishitr_t_mobile_android.ui.verification

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBackTopBar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileOtpInputRow
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSmsBadgeIcon
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun VerificationScreen(
    phone: String,
    sessionId: String,
    cooldownSeconds: Int,
    onBackClick: () -> Unit,
    onConfirmSuccess: (UserSession?) -> Unit,
    onChangePhoneClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VerificationViewModel = koinViewModel {
        parametersOf(phone, sessionId, cooldownSeconds)
    }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(phone) {
        viewModel.setPhoneNumber(phone)
    }

    VerificationScreenContent(
        uiState = uiState,
        onEvent = { event ->
            when (event) {
                VerificationUiEvent.OnBackClick -> onBackClick()
                VerificationUiEvent.OnChangePhoneClick -> onChangePhoneClick()
                VerificationUiEvent.OnConfirmClick -> {
                    viewModel.confirmAndSaveTokens(onSuccess = onConfirmSuccess)
                }
                is VerificationUiEvent.OnOtpCodeChanged,
                VerificationUiEvent.OnResendCodeClick -> {
                    viewModel.onEvent(event)
                }
            }
        },
        modifier = modifier
    )
}

@Composable
fun VerificationScreenContent(
    uiState: VerificationUiState,
    onEvent: (VerificationUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasError = !uiState.errorMessage.isNullOrBlank()

    Scaffold(
        modifier = modifier,
        containerColor = AppTheme.colorScheme.background,
        topBar = {
            TMobileBackTopBar(
                title = "",
                onBackClick = { onEvent(VerificationUiEvent.OnBackClick) }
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

            TMobileSmsBadgeIcon()

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = uiState.title,
                style = AppTheme.typography.authTitle,
                color = AppTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

            Text(
                text = uiState.subtitlePrefix,
                style = AppTheme.typography.authSubtitle,
                color = AppTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = uiState.phoneNumber,
                style = AppTheme.typography.authPhoneHighlight,
                color = AppTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            TMobileOtpInputRow(
                code = uiState.otpCode,
                enabled = !uiState.isLoading,
                onCodeChange = { onEvent(VerificationUiEvent.OnOtpCodeChanged(it)) }
            )

            if (hasError) {
                Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingMedium))
                Text(
                    text = uiState.errorMessage.orEmpty(),
                    style = AppTheme.typography.warningSubtitle,
                    color = AppTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(24.dp))

            if (uiState.canResend) {
                Text(
                    text = uiState.resendActionText,
                    style = AppTheme.typography.authPhoneHighlight,
                    color = AppTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(AppTheme.shapes.pillShape)
                        .clickable { onEvent(VerificationUiEvent.OnResendCodeClick) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            } else {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = AppTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Normal
                            )
                        ) {
                            append(uiState.resendPrefixText)
                        }
                        withStyle(
                            SpanStyle(
                                color = AppTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        ) {
                            append(uiState.resendTimerText)
                        }
                    },
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            TMobilePrimaryButton(
                text = if (uiState.isLoading) "Проверка..." else uiState.confirmButtonText,
                shape = AppTheme.shapes.actionButtonShape,
                enabled = uiState.isConfirmEnabled,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(AppTheme.dimensions.authButtonHeight),
                onClick = { onEvent(VerificationUiEvent.OnConfirmClick) }
            )

            Spacer(modifier = Modifier.height(20.dp))

            ChangePhoneButton(
                text = uiState.changePhoneText,
                onClick = { onEvent(VerificationUiEvent.OnChangePhoneClick) }
            )
        }
    }
}

@Composable
private fun ChangePhoneButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = AppTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .clip(AppTheme.shapes.pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val strokePx = 1.4.dp.toPx()
            val w = size.width
            val h = size.height

            val pencilPath = Path().apply {
                moveTo(w * 0.12f, h * 0.88f)
                lineTo(w * 0.16f, h * 0.64f)
                lineTo(w * 0.68f, h * 0.12f)
                lineTo(w * 0.88f, h * 0.32f)
                lineTo(w * 0.36f, h * 0.84f)
                close()
            }
            drawPath(
                path = pencilPath,
                color = contentColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
            drawLine(
                color = contentColor,
                start = Offset(w * 0.56f, h * 0.24f),
                end = Offset(w * 0.76f, h * 0.44f),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = text,
            style = AppTheme.typography.authSubtitle,
            color = contentColor
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1A1A, widthDp = 390, heightDp = 844)
@Composable
private fun VerificationScreenPreview() {
    IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
        VerificationScreenContent(
            uiState = VerificationUiState(),
            onEvent = {}
        )
    }
}