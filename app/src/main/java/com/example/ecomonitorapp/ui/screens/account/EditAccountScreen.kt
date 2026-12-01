package com.example.ecomonitorapp.ui.screens.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ecomonitorapp.models.CityRepository
import com.example.ecomonitorapp.ui.screens.map.CityDropdown
import com.example.ecomonitorapp.ui.viewmodels.account.EditAccountState
import com.example.ecomonitorapp.ui.viewmodels.account.EditAccountViewModel
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.ecomonitorapp.models.User

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAccountScreen(
    vm: EditAccountViewModel,
    userId: Long,
    onBack: () -> Unit,
) {
    LaunchedEffect(userId) { vm.loadUser(userId) }

    val state by vm.stateFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        state.error?.let { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Назад") },
                modifier = Modifier.height(48.dp),
                windowInsets = WindowInsets(0.dp),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // отступы системных панелей
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        val isLoading = state.original == null && !state.isSaving && state.error == null

        if (isLoading) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            EditForm(
                state = state,
                onFirstNameChange = vm::onFirstNameChange,
                onMiddleNameChange = vm::onMiddleNameChange,
                onLastNameChange = vm::onLastNameChange,
                onEmailChange = vm::onEmailChange,
                onPhoneChange = vm::onPhoneChange,
                onCityChange = vm::onCityChange,
                onSave = { vm.save(onSuccess = onBack) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    // поднимает контент над клавиатурой
                    .imePadding()
            )
        }
    }
}

@Composable
private fun EditForm(
    state: EditAccountState,
    onFirstNameChange: (String) -> Unit,
    onMiddleNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onCityChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        state.original?.let { user ->
            EditHeader(user = user)
        }

        EditSection(title = "Личные данные") {
            EditField(
                value = state.firstName,
                onValueChange = onFirstNameChange,
                label = "Имя",
                errorMessage = if (state.firstName.isNotEmpty() && !state.isFirstNameValid)
                    "Минимум 2 символа" else null
            )
            EditField(
                value = state.middleName,
                onValueChange = onMiddleNameChange,
                label = "Отчество",
                errorMessage = if (state.middleName.isNotEmpty() && !state.isMiddleNameValid)
                    "Минимум 2 символа" else null
            )
            EditField(
                value = state.lastName,
                onValueChange = onLastNameChange,
                label = "Фамилия",
                errorMessage = if (state.lastName.isNotEmpty() && !state.isLastNameValid)
                    "Минимум 2 символа" else null
            )
        }

        EditSection(title = "Контакты") {
            EditField(
                value = state.email,
                onValueChange = onEmailChange,
                label = "Email",
                errorMessage = if (state.email.isNotEmpty() && !state.isEmailValid)
                    "Некорректный email" else null,
                keyboardType = KeyboardType.Email
            )
            EditField(
                value = state.phoneNumber,
                onValueChange = onPhoneChange,
                label = "Телефон",
                errorMessage = null,
                keyboardType = KeyboardType.Phone
            )
            val context = LocalContext.current
            val cities = remember { CityRepository.load(context) }
            CityDropdown(
                value = state.city,
                onValueChange = onCityChange,
                cities = cities,
            )
        }

        Button(
            onClick = onSave,
            enabled = state.canSave && !state.isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text("Сохранение…")
            } else {
                Icon(Icons.Outlined.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Сохранить изменения")
            }
        }

        // чтобы нижняя кнопка не прилипала к системной навигации
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun EditHeader(user: User) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary
                        )
                    ),
                    shape = CircleShape
                )
                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialsOf(user),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "${user.lastName} ${user.firstName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = user.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun EditField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    errorMessage: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = errorMessage != null,
        // место под ошибку резервируется, чтобы поля не "прыгали"
        supportingText = {
            if (errorMessage != null) Text(errorMessage)
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}