package dev.laniakea.darts.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.laniakea.darts.R

@Composable
fun SignInScreen(
    configured: Boolean,
    busy: Boolean,
    failed: Boolean,
    onSignIn: () -> Unit,
    onContinueOffline: () -> Unit,
) {
    AuthShell {
        Text(
            text = stringResource(R.string.signin_title),
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = InkStrong,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.signin_body),
            fontSize = 14.sp,
            color = Muted,
        )
        if (!configured) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.signin_not_configured),
                fontSize = 12.sp,
                color = Danger,
            )
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = stringResource(R.string.signin_cta),
            modifier = Modifier.fillMaxWidth(),
            enabled = configured && !busy,
            onClick = onSignIn,
        )
        if (failed) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.signin_failed),
                fontSize = 12.sp,
                color = Danger,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.signin_offline),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !busy, onClick = onContinueOffline)
                .padding(vertical = 6.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun NicknameScreen(
    busy: Boolean,
    taken: Boolean,
    invalid: Boolean,
    failed: Boolean,
    onSubmit: (String) -> Unit,
    onSwitchAccount: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }

    AuthShell {
        Text(
            text = stringResource(R.string.nickname_title),
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = InkStrong,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.nickname_body),
            fontSize = 14.sp,
            color = Muted,
        )
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(24) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.nickname_hint), color = Muted) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = { if (name.trim().length >= 2 && !busy) onSubmit(name.trim()) },
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Accent,
                unfocusedBorderColor = Border,
                focusedContainerColor = Card,
                unfocusedContainerColor = Card,
                cursorColor = Accent,
                focusedTextColor = Ink,
                unfocusedTextColor = Ink,
            ),
        )
        if (taken || invalid || failed) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    when {
                        taken -> R.string.nickname_taken
                        invalid -> R.string.nickname_invalid
                        else -> R.string.nickname_failed
                    },
                ),
                fontSize = 12.sp,
                color = Danger,
            )
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = stringResource(R.string.nickname_claim),
            modifier = Modifier.fillMaxWidth(),
            enabled = name.trim().length >= 2 && !busy,
            onClick = { onSubmit(name.trim()) },
        )
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = onSwitchAccount, enabled = !busy) {
            Text(stringResource(R.string.account_use_another), color = Muted)
        }
    }
}

@Composable
private fun AuthShell(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TargetMark(44.dp)
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.brand),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp,
                color = InkStrong,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Card,
                border = BorderStroke(1.dp, Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp)) {
                    content()
                }
            }
            Spacer(Modifier.height(12.dp))
            LanguageLink()
        }
    }
}
