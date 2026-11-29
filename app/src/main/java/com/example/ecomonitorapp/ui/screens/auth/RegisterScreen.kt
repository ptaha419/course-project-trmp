package com.example.ecomonitorapp.ui.screens.auth

import android.util.Patterns
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.lifecycle.viewmodel.compose.viewModel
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ecomonitorapp.models.CityRepository
import com.example.ecomonitorapp.models.User
import com.example.ecomonitorapp.ui.screens.map.CityDropdown
import com.example.ecomonitorapp.ui.screens.support.AlertMessage
import com.example.ecomonitorapp.ui.viewmodels.auth.AuthState
import com.example.ecomonitorapp.ui.viewmodels.auth.AuthViewModel

@Composable
fun RegisterScreen(vm: AuthViewModel = viewModel(),
                   onToLogin: () -> Unit,
                   onSuccess: (User) -> Unit) {

    val state by vm.stateFlow.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        if (state is AuthState.Success) {
            val user = (state as AuthState.Success).user
            vm.reset() // сначала сброс, чтобы onSuccess не сработал повторно
            onSuccess(user)
        }
    }

    when (state) {
        is AuthState.Idle -> RegisterForm(
            vm = vm,
            onRegister = { email, firstName, middleName, lastName,
                           phoneNumber, passport, city, password ->
                vm.register(
                    email = email,
                    firstName = firstName,
                    middleName = middleName,
                    lastName = lastName,
                    phoneNumber = phoneNumber,
                    passport = passport,
                    city = city,
                    password = password
                )
            },
            onToLogin = onToLogin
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
fun RegisterForm(
    vm: AuthViewModel,
    onRegister: (
        email: String,
        firstName: String,
        middleName: String?,
        lastName: String,
        phoneNumber: String,
        passport: String,
        city: String,
        password: String
    ) -> Unit,
    onToLogin: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val cities = remember { CityRepository.load(context) }

    var email by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var middleName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var passport by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errMessage by remember { mutableStateOf<String?>(null) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    val errors by vm.fieldErrors.collectAsStateWithLifecycle()

    val emailValid = email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()
    val firstNameValid = firstName.isNotBlank()
    val lastNameValid = lastName.isNotBlank()
    val phoneValid = phoneNumber.replace(Regex("\\D"), "").length >= 10
    val passportValid = passport.length == 10
    val cityValid = cities.any { it.name.equals(city.trim(), ignoreCase = true) }
    val passwordValid = password.length >= 8

    fun validateAndSubmit() {
        submitted = true
        errMessage = null
        if (!emailValid) { errMessage = "Введите корректный email"; return }
        if (!firstNameValid) { errMessage = "Имя обязательно"; return }
        if (!lastNameValid) { errMessage = "Фамилия обязательна"; return }
        if (!phoneValid) { errMessage = "Некорректный номер телефона"; return }
        if (!passportValid) { errMessage = "Укажите серию и номер паспорта (10 цифр)"; return }
        if (!cityValid) { errMessage = "Выберите город из списка"; return }
        if (!passwordValid) { errMessage = "Пароль должен быть не короче 8 символов"; return }
        focusManager.clearFocus()
        onRegister(email, firstName, middleName.ifBlank { null }, lastName, phoneNumber, passport, city, password)
    }

    AuthContainer(title = "Регистрация") {
        AuthTextField(
            value = email,
            onValueChange = { email = it; vm.clearError("email") },
            label = "Email",
            icon = Icons.Filled.Email,
            keyboardType = KeyboardType.Email,
            isError = errors.email != null || (submitted && !emailValid),
            errorMessage = errors.email ?: "Введите корректный email"
        )
        AuthTextField(
            value = firstName,
            onValueChange = { firstName = it },
            label = "Имя",
            icon = Icons.Filled.Person,
            isError = submitted && !firstNameValid,
            errorMessage = "Имя обязательно"
        )
        AuthTextField(
            value = middleName,
            onValueChange = { middleName = it },
            label = "Отчество (необязательно)",
            icon = Icons.Filled.Person
        )
        AuthTextField(
            value = lastName,
            onValueChange = { lastName = it },
            label = "Фамилия",
            icon = Icons.Filled.Person,
            isError = submitted && !lastNameValid,
            errorMessage = "Фамилия обязательна"
        )
        AuthTextField(
            value = phoneNumber,
            onValueChange = { phoneNumber = it; vm.clearError("phone") },
            label = "Телефон",
            icon = Icons.Filled.Phone,
            keyboardType = KeyboardType.Phone,
            isError = errors.phone != null || (submitted && !phoneValid),
            errorMessage = errors.phone ?: "Введите номер телефона"
        )
        AuthTextField(
            value = passport,
            onValueChange = { input ->
                passport = input.filter { it.isDigit() }.take(10)
                vm.clearError("passport")
            },
            label = "Паспорт (серия и номер)",
            icon = Icons.Filled.Info,
            keyboardType = KeyboardType.Number,
            isError = errors.passport != null || (submitted && !passportValid),
            errorMessage = errors.passport ?: "Введите 10 цифр"
        )

        CityDropdown(
            value = city,
            onValueChange = { city = it },
            cities = cities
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
        if (password.isNotEmpty() && password.length < 8) {
            Text(
                "Пароль должен содержать не менее 8 символов",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SubmitButton("Зарегистрироваться") { validateAndSubmit() }
        AuthFooter("Уже есть аккаунт?", "Войти", onToLogin)
        errMessage?.let { ErrorBanner(it) }
    }
}