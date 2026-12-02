package com.example.ecomonitorapp

import android.content.Context
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ecomonitorapp.data.repositories.UserRepository
import kotlinx.coroutines.runBlocking

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*
import org.junit.Rule
import java.security.MessageDigest

/**
 * Instrumented test, which will execute on an Android device.
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun useAppContext() {
        // Context of the app under test.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.example.ecomonitorapp", appContext.packageName)
    }
}

@RunWith(AndroidJUnit4::class)
class AuthFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val ts get() = System.currentTimeMillis()

    private fun input(label: String, text: String) {
        val field: SemanticsNodeInteraction = compose.onNodeWithText(label)
        field.performScrollTo()
        field.performTextClearance()
        field.performTextInput(text)
        Espresso.closeSoftKeyboard()
    }

    private fun goRegister() {
        compose.onNodeWithText("Зарегистрироваться").performClick()
        compose.waitForIdle()
    }

    private fun clickRegister() {
        compose.onNodeWithText("Зарегистрироваться").performScrollTo().performClick()
    }

    private fun clickLogin() {
        compose.onNodeWithText("Войти").performScrollTo().performClick()
    }

    private fun selectCity(name: String) {
        compose.onNodeWithText("Город")
            .performClick()
            .performTextInput(name)

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(name, substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onAllNodesWithText(name, substring = true)[0].performClick()
    }

    private fun fillRegister(
        email: String = "email@mail.ru",
        password: String = "Password123",
        phone: String = "89123456789",
        passport: String = "1234567890",
    ) {
        input("Email", email,)
        input("Имя", "Иван",)
        input("Фамилия", "Иванов",)
        input("Телефон", phone,)
        input("Паспорт (серия и номер)", passport,)
        selectCity("Москва")
        input("Пароль", password,)
    }

    private fun waitUntilShown(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        val node = compose.onAllNodesWithText(text).onFirst()
        // скроллим, только если у узла есть scrollable-родитель
        runCatching { node.performScrollTo() }
        node.assertIsDisplayed()
    }

    private fun waitUntilGone(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    // Создаёт пользователя в БД напрямую, без UI, возвращает email и пароль
    private fun seedUser(): Pair<String, String> {
        val email = "test$ts@ecomonitor.dev"
        val password = "Password123"
        val digits = (ts % 10_000_000_000L).toString().padStart(10, '0')
        runBlocking {
            UserRepository(context).registerUser(
                email = email,
                firstName = "Иван",
                middleName = null,
                lastName = "Иванов",
                phoneNumber = "8$digits",
                passport = digits,
                city = "Москва",
                passwordHash = sha256(password)
            )
        }
        return email to password
    }

    // Регистрация
    @Test
    fun register_success_navigatesToMain() {
        goRegister()
        fillRegister(email = "user$ts@ecomonitor.dev")
        clickRegister()
        // после успеха уходим на "main" с popUpTo — экран регистрации исчезает
        waitUntilGone("Регистрация")
        compose.onNodeWithText("Зарегистрироваться").assertDoesNotExist()
    }

    @Test
    fun register_emptyFields_showsValidationErrors() {
        goRegister()
        clickRegister()
        waitUntilShown("Введите корректный email")
        compose.onAllNodesWithText("Имя обязательно")[0].assertIsDisplayed()
        compose.onAllNodesWithText("Фамилия обязательна")[0].assertIsDisplayed()
    }

    @Test
    fun register_invalidEmail_showsError() {
        goRegister()
        fillRegister(email = "not-an-email")
        clickRegister()
        waitUntilShown("Введите корректный email")
    }

    @Test
    fun register_shortPassword_showsError() {
        goRegister()
        fillRegister(email = "user$ts@ecomonitor.dev", password = "12345")
        // подсказка появляется ещё до отправки
        waitUntilShown("Пароль должен содержать не менее 8 символов")
        clickRegister()
        waitUntilShown("Пароль должен быть не короче 8 символов")
    }

    @Test
    fun register_shortPassport_showsError() {
        goRegister()
        fillRegister(email = "user$ts@ecomonitor.dev", passport = "12345") // 5 цифр
        clickRegister()
        waitUntilShown("Укажите серию и номер паспорта (10 цифр)")
    }

    @Test
    fun register_phonePassesUiButFailsViewModel() {
        goRegister()
        // 11 цифр: UI пропускает (>= 10), ViewModel требует ровно 10 — это баг
        fillRegister(email = "user$ts@ecomonitor.dev", phone = "99999999999")
        clickRegister()
        waitUntilShown("Некорректный номер")
    }

    @Test
    fun register_duplicateEmail_showsFieldError() {
        val (email, _) = seedUser()
        goRegister()
        fillRegister(email = email)
        clickRegister()
        waitUntilShown("Аккаунт с такой почтой уже зарегистрирован")
    }

    // Вход
    @Test
    fun login_success_navigatesToMain() {
        val (email, password) = seedUser()
        input("Email", email,)
        input("Пароль", password,)
        clickLogin()
        waitUntilGone("Вход в систему")
    }

    @Test
    fun login_wrongPassword_showsAlert() {
        val (email, _) = seedUser()
        input("Email", email,)
        input("Пароль", "WrongPass1",)
        clickLogin()
        waitUntilShown("Неверный пароль!")
    }

    @Test
    fun login_unknownEmail_showsAlert() {
        input("Email", "nobody$ts@ecomonitor.dev",)
        input("Пароль", "Password123",)
        clickLogin()
        waitUntilShown("Пользователь не найден или ошибка данных!")
    }

    @Test
    fun login_invalidEmail_showsBanner() {
        input("Email", "не-email",)
        input("Пароль", "Password123",)
        clickLogin()
        waitUntilShown("Введите корректный email")
    }

    @Test
    fun login_emptyFields_showsBanner() {
        clickLogin()
        waitUntilShown("Введите корректный email")
        waitUntilShown("Минимум 8 символов")
    }
}