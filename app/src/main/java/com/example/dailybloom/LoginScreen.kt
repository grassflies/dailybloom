package com.example.dailybloom

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dailybloom.ui.theme.DailyBloomTheme
import com.example.dailybloom.ui.theme.Dimens

data class LoginUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@Composable
fun LoginScreen(
    onNavigateToMain: () -> Unit,
    onNavigateToSignup: () -> Unit,
    appViewModel: AppViewModel
) {
    val userState by appViewModel.user.collectAsState()
    val uiState by appViewModel.loginUiState.collectAsState()
    val signupUiState by appViewModel.signupUiState.collectAsState()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val isSubmittable = email.isNotBlank() && password.isNotBlank() && !uiState.isLoading
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userState) {
        if (userState != null) onNavigateToMain()
    }

    LaunchedEffect(signupUiState.createdUser) {
        val user = signupUiState.createdUser ?: return@LaunchedEffect
        snackbarHostState.showSnackbar("${user.username}님, 회원가입에 성공했어요!")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            LoginCard(
                email = email,
                password = password,
                isSubmittable = isSubmittable,
                enabled = !uiState.isLoading,
                errorMessage = uiState.errorMessage,
                onEmailChange = { email = it; appViewModel.setLoginUiState() },
                onPasswordChange = { password = it; appViewModel.setLoginUiState() },
                onLogin = { appViewModel.login(email, password) },
                onSignup = { appViewModel.setSignupUiState(); onNavigateToSignup() }
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            snackbar = { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        )
    }
}

@Composable
private fun LoginCard(
    email: String,
    password: String,
    isSubmittable: Boolean,
    enabled: Boolean,
    errorMessage: String?,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onSignup: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.Large),
        shape = RoundedCornerShape(Dimens.CardCornerRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(Dimens.Large),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val isError = errorMessage != null
            LoginHeader()
            Spacer(Modifier.height(Dimens.Medium))
            EmailField(
                value = email,
                isError = isError,
                enabled = enabled,
                onValueChange = onEmailChange
            )
            Spacer(Modifier.height(Dimens.Medium))
            PasswordField(
                value = password,
                isError = isError,
                enabled = enabled,
                onValueChange = onPasswordChange
            )
            ForgotPasswordButton(enabled)
            LoginErrorMessage(errorMessage)
            LoginButton(
                isSubmittable = isSubmittable,
                enabled = enabled,
                onLogin = onLogin
            )
            Spacer(Modifier.height(Dimens.Normal))
            HorizontalDivider(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(Dimens.Normal))
            LoginFooter(
                enabled = enabled,
                onSignup = onSignup
            )
        }
    }
}

@Composable
private fun LoginHeader() {
    Box(
        modifier = Modifier
            .size(Dimens.IconContainerSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Eco,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(Dimens.IconSize)
        )
    }
    Spacer(Modifier.height(Dimens.ExtraSmall))
    Text(
        text = "DailyBloom",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Medium
    )
    Text(
        text = "매일 조금씩, 싹을 틔우는 시간",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun EmailField(
    value: String,
    isError: Boolean,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("이메일") },
        placeholder = { Text("이메일을 입력하세요") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        isError = isError,
        enabled = enabled,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PasswordField(
    value: String,
    isError: Boolean,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("비밀번호") },
        placeholder = { Text("비밀번호를 입력하세요") },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = null
                )
            }
        },
        isError = isError,
        enabled = enabled,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ForgotPasswordButton(enabled: Boolean) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        TextButton(onClick = { /* TODO */ }, enabled = enabled) {
            Text(
                text = "비밀번호를 잊으셨나요?",
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LoginErrorMessage(errorMessage: String?) {
    AnimatedVisibility(visible = errorMessage != null) {
        errorMessage?.let {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(Dimens.ErrorCornerRadius),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(Dimens.Normal)
                )
            }
            Spacer(Modifier.height(Dimens.Small))
        }
    }
}

@Composable
private fun LoginButton(
    isSubmittable: Boolean,
    enabled: Boolean,
    onLogin: () -> Unit
) {
    Button(
        onClick = onLogin,
        enabled = isSubmittable,
        modifier = Modifier
            .fillMaxWidth()
            .height(Dimens.ButtonHeight),
        shape = RoundedCornerShape(Dimens.ButtonCornerRadius)
    ) {
        if (!enabled) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.LoadingIndicatorSize),
                strokeWidth = Dimens.LoadingIndicatorStroke,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text(
                text = "로그인",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun LoginFooter(enabled: Boolean, onSignup: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "계정이 없으신가요?",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(Dimens.ExtraSmall))
        Text(
            text = "회원가입",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (enabled)
                MaterialTheme.colorScheme.primary
            else
                MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (enabled) Modifier.clickable(onClick = onSignup) else Modifier
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() {
    DailyBloomTheme { LoginScreen({}, {}, viewModel()) }
}