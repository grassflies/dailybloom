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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.dailybloom.ui.theme.DailyBloomTheme
import com.example.dailybloom.ui.theme.Dimens

data class SignupUiState(
    val isLoading: Boolean = false,
    val passwordMismatch: Boolean = false,
    val errorMessage: String? = null,
    val createdUser: User? = null
)

@Composable
fun SignupScreen(
    onNavigateToLogin: () -> Unit,
    appViewModel: AppViewModel
) {
    val uiState by appViewModel.signupUiState.collectAsState()
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    val isSubmittable = username.isNotBlank() && email.isNotBlank() && password.isNotBlank() && confirmPassword.isNotBlank()

    LaunchedEffect(uiState) {
        if (uiState.createdUser != null) {
            onNavigateToLogin()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        SignupCard(
            username = username,
            email = email,
            password = password,
            confirmPassword = confirmPassword,
            isSubmittable = isSubmittable,
            isLoading = uiState.isLoading,
            isPasswordError = uiState.passwordMismatch,
            errorMessage = uiState.errorMessage,
            onUsernameChange = { username = it; appViewModel.setSignupUiState() },
            onEmailChange = { email = it; appViewModel.setSignupUiState() },
            onPasswordChange = { password = it; appViewModel.setSignupUiState() },
            onConfirmPasswordChange = { confirmPassword = it; appViewModel.setSignupUiState() },
            onSignup = {
                if (password != confirmPassword)
                    appViewModel.setSignupUiState(SignupUiState(errorMessage = "비밀번호가 일치하지 않습니다.", passwordMismatch = true))
                else
                    appViewModel.signup(email, username, password)
            },
            onReturnToLogin = onNavigateToLogin
        )
    }
}

@Composable
private fun SignupCard(
    username: String,
    email: String,
    password: String,
    confirmPassword: String,
    isPasswordError: Boolean,
    errorMessage: String?,
    isSubmittable: Boolean,
    isLoading: Boolean,
    onUsernameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSignup: () -> Unit,
    onReturnToLogin: () -> Unit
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
            val isError = errorMessage != null && !isPasswordError
            SignupHeader()
            Spacer(Modifier.height(Dimens.Medium))
            UsernameField(
                value = username,
                isError = isError,
                enabled = !isLoading,
                onValueChange = onUsernameChange
            )
            Spacer(Modifier.height(Dimens.Medium))
            EmailField(
                value = email,
                isError = isError,
                enabled = !isLoading,
                onValueChange = onEmailChange
            )
            Spacer(Modifier.height(Dimens.Medium))
            PasswordField(
                label = "비밀번호",
                placeholder = "비밀번호를 입력하세요",
                value = password,
                isError = isError || isPasswordError,
                enabled = !isLoading,
                onValueChange = onPasswordChange
            )
            Spacer(Modifier.height(Dimens.Medium))
            PasswordField(
                label = "비밀번호 확인",
                placeholder = "비밀번호를 다시 입력하세요",
                value = confirmPassword,
                isError = isError || isPasswordError,
                enabled = !isLoading,
                onValueChange = onConfirmPasswordChange
            )
            Spacer(Modifier.height(Dimens.Medium))
            SignupErrorMessage(errorMessage)
            SignupButton(
                isLoading = isLoading,
                enabled = isSubmittable && !isLoading,
                onSignup = onSignup
            )
            Spacer(Modifier.height(Dimens.Normal))
            HorizontalDivider()
            Spacer(Modifier.height(Dimens.Normal))
            SignupFooter(
                isLoading = isLoading,
                onReturnToLogin = onReturnToLogin
            )
        }
    }
}

@Composable
private fun SignupHeader() {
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
private fun UsernameField(
    value: String,
    isError: Boolean,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("닉네임") },
        placeholder = { Text("사용할 닉네임을 입력하세요") },
        isError = isError,
        enabled = enabled,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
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
    label: String,
    placeholder: String,
    value: String,
    isError: Boolean,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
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
private fun SignupErrorMessage(errorMessage: String?) {
    AnimatedVisibility(visible = errorMessage != null) {
        errorMessage?.let {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(Dimens.ButtonCornerRadius),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(Dimens.ErrorPadding)
                )
            }
            Spacer(Modifier.height(Dimens.Small))
        }
    }
}

@Composable
private fun SignupButton(
    enabled: Boolean,
    isLoading: Boolean,
    onSignup: () -> Unit
) {
    Button(
        onClick = onSignup,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(Dimens.ButtonHeight),
        shape = RoundedCornerShape(Dimens.ButtonCornerRadius)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.LoadingIndicatorSize),
                strokeWidth = Dimens.LoadingIndicatorStroke,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text(
                text = "회원가입",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SignupFooter(
    isLoading: Boolean,
    onReturnToLogin: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.Center) {
        Text(
            text = "이미 계정이 있으신가요?",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(Dimens.ExtraSmall))
        Text(
            text = "로그인",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (isLoading)
                MaterialTheme.colorScheme.onSurfaceVariant
            else
                MaterialTheme.colorScheme.primary,
            modifier = if (isLoading) Modifier else Modifier.clickable { onReturnToLogin() }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SignupCardPreview() {
    DailyBloomTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            SignupCard(
                username = "홍길동",
                email = "test@example.com",
                password = "password",
                confirmPassword = "password",
                isPasswordError = false,
                errorMessage = null,
                isSubmittable = true,
                isLoading = false,
                onUsernameChange = {},
                onEmailChange = {},
                onPasswordChange = {},
                onConfirmPasswordChange = {},
                onSignup = {},
                onReturnToLogin = {}
            )
        }
    }
}