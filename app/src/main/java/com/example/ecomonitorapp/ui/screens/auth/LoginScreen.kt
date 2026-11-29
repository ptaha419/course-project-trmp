package com.example.ecomonitorapp.ui.screens.auth

import android.content.Context
import android.util.Patterns
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ecomonitorapp.ui.viewmodels.auth.AuthState
import com.example.ecomonitorapp.ui.viewmodels.auth.AuthViewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ecomonitorapp.models.User
import com.example.ecomonitorapp.ui.screens.support.AlertMessage

@Composable
fun LoginScreen(vm: AuthViewModel = viewModel(),
                 onToRegister: () -> Unit,
                 onSuccess: (User) -> Unit) {

    val state by vm.stateFlow.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        if (state is AuthState.Success) {
            val user = (state as AuthState.Success).user
            vm.reset()
            onSuccess(user)
        }
    }

    when (state) {
        is AuthState.Idle -> LoginForm(
            onLogin = { email, password ->
                vm.login(email, password)
            },
            onToRegister = onToRegister
        )

        is AuthState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }

        is AuthState.Success -> { /* обрабатывается в LaunchedEffect */ }

        is AuthState.Error -> AlertMessage(message = (state as AuthState.Error).message)
    }
}

@Composable
fun LoginForm(
    onLogin: (email: String, password: String) -> Unit,
    onToRegister: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val prefs = remember { context.getSharedPreferences("auth", Context.MODE_PRIVATE) }
    var email by remember { mutableStateOf(prefs.getString("saved_login", "") ?: "") }
    var password by remember { mutableStateOf(prefs.getString("saved_password", "") ?: "") }
    var rememberMe by remember { mutableStateOf(prefs.getBoolean("remember", false)) }
    var errMessage by remember { mutableStateOf<String?>(null) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    val emailValid = email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()
    val passwordValid = password.length >= 8

    fun validateAndSubmit() {
        submitted = true
        errMessage = null
        if (!emailValid) { errMessage = "Введите корректный email"; return }
        if (!passwordValid) { errMessage = "Пароль должен быть не короче 8 символов"; return }
        if (rememberMe) {
            prefs.edit()
                .putBoolean("remember", true)
                .putString("saved_login", email)
                .putString("saved_password", password)
                .apply()
        } else {
            prefs.edit().clear().apply()
        }
        focusManager.clearFocus()
        onLogin(email, password)
    }

    AuthContainer(title = "Вход в систему") {
        AuthTextField(
            value = email,
            onValueChange = { email = it },
            label = "Email",
            icon = Icons.Filled.Email,
            keyboardType = KeyboardType.Email,
            isError = submitted && !emailValid,
            errorMessage = "Введите корректный email"
        )
        AuthTextField(
            value = password,
            onValueChange = { password = it },
            label = "Пароль",
            icon = Icons.Filled.Lock,
            isPassword = true,
            isError = submitted && !passwordValid,
            errorMessage = "Минимум 8 символов",
            imeAction = ImeAction.Done
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { rememberMe = !rememberMe }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = rememberMe, onCheckedChange = { rememberMe = it })
            Text("Запомнить меня", style = MaterialTheme.typography.bodyMedium)
        }

        SubmitButton("Войти") { validateAndSubmit() }
        AuthFooter("Новый пользователь?", "Зарегистрироваться", onToRegister)
        errMessage?.let { ErrorBanner(it) }
    }
}