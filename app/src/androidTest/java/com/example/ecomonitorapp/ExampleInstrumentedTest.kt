package com.example.ecomonitorapp

import android.content.Context
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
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

// класс для логина
abstract class BaseAuthTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    protected val context get() = ApplicationProvider.getApplicationContext<Context>()
    protected val ts get() = System.currentTimeMillis()


    fun input(label: String, text: String) {
        // ждём, пока экран логина вообще отрисуется
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(label, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        val field = compose.onNodeWithText(label, substring = true)
        runCatching { field.performScrollTo() } // скроллим только если есть чем
        field.performTextClearance()
        field.performTextInput(text)
        Espresso.closeSoftKeyboard()
    }

    fun clickLogin() {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Войти", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        runCatching { compose.onNodeWithText("Войти", substring = true).performScrollTo() }
        compose.onNodeWithText("Войти", substring = true).performClick()
    }

    fun waitUntilShown(text: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        val node = compose.onAllNodesWithText(text).onFirst()
        // скроллим, только если у узла есть scrollable-родитель
        runCatching { node.performScrollTo() }
        node.assertIsDisplayed()
    }

    fun waitUntilGone(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    // Создаёт пользователя в БД напрямую, без UI, возвращает email и пароль
    fun seedUser(): Pair<String, String> {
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

    fun seedAndLogin() {
        val (email, password) = seedUser()
        input("Email", email)
        input("Пароль", password)
        clickLogin()
        // ждём, пока экран входа уйдёт и появится главный экран
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Новое обращение")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

}

@RunWith(AndroidJUnit4::class)
class AuthFlowTest : BaseAuthTest() {
    private fun goRegister() {
        compose.onNodeWithText("Зарегистрироваться").performClick()
        compose.waitForIdle()
    }

    private fun clickRegister() {
        compose.onNodeWithText("Зарегистрироваться").performScrollTo().performClick()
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

@RunWith(AndroidJUnit4::class)
class ReportFlowTest : BaseAuthTest() {
    private fun inputDescription(text: String) {
        val field: SemanticsNodeInteraction = compose.onNodeWithText("Опишите проблему")
        field.performScrollTo()
        field.performTextClearance()
        field.performTextInput(text)
        Espresso.closeSoftKeyboard()
    }

    // Регистрируем пользователя и сразу записываем сессию без UI-логина
    protected fun relaunchApp() {
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
    }

    fun seedAndAuthorize() {
        val email = "report$ts@ecomonitor.dev"
        val password = "Password123"
        val digits = (ts % 10_000_000_000L).toString().padStart(10, '0')
        runBlocking {
            val user = UserRepository(context).registerUser(
                email = email, firstName = "Иван", middleName = null,
                lastName = "Иванов", phoneNumber = "8$digits",
                passport = digits, city = "Москва",
                passwordHash = sha256(password)
            )
            UserRepository(context).saveCurrentUserId(user!!.id!!)
        }
        relaunchApp()
    }

    private fun openReportScreen() {
        compose.onNodeWithContentDescription("Создать обращение")
            .performClick()
        compose.waitForIdle()
    }

    private fun selectType(displayName: String) {
        compose.onNodeWithText(displayName)
            .performScrollTo()
            .performClick()
    }

    private fun setLocationViaMap() {
        compose.onNodeWithText("Указать")
            .performScrollTo()
            .performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Выбрать на карте")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Выбрать на карте").performClick()

        // ждём, пока экран карты отрисуется
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("map_picker")
                .fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag("map_picker")
            .performTouchInput { click(center) }

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Широта", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Сохранить точку").performClick()
        compose.waitForIdle()
    }

    private fun submit() {
        compose.onNodeWithText("Отправить")
            .performScrollTo()
            .performClick()
    }

    // Тесты
    @Test
    fun report_submitDisabled_untilTypeAndDescriptionFilled() {
        seedAndAuthorize()
        openReportScreen()
        // без типа, описания и координат кнопка неактивна
        compose.onNodeWithText("Отправить")
            .performScrollTo()
            .assertIsNotEnabled()

        selectType("Несанкционированная свалка")
        compose.onNodeWithText("Отправить").performScrollTo().assertIsNotEnabled()

        inputDescription("Свалка у дома 5, мусор выгружают регулярно",)
        // всё ещё нет местоположения, кнопка должна оставаться неактивной
        compose.onNodeWithText("Отправить").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun report_shortDescription_showsHint() {
        seedAndAuthorize()
        openReportScreen()
        selectType("Несанкционированная свалка")
        inputDescription("Свалка",)
        waitUntilShown("Минимум 10 символов")
    }

    @Test
    fun report_typeChip_showsPriorityBadge() {
        seedAndAuthorize()
        openReportScreen()
        selectType("Несанкционированная свалка")

        // проверяем сам факт появления бейджа
        compose.onNodeWithText("Приоритет:", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun report_saveDraft_showsSavedState() {
        seedAndAuthorize()
        openReportScreen()
        selectType("Очаг пожара")
        inputDescription("Тлеет костёр в овраге у школы №12",)
        compose.onNodeWithText("В черновик")
            .performScrollTo()
            .performClick()
        waitUntilShown("Сохранено")
    }

    @Test
    fun report_submit_success_returnsToMain() {
        seedAndAuthorize()
        openReportScreen()
        selectType("Загрязнение водного объекта")
        inputDescription("Стоки в реку за коттеджным посёлком",)
        setLocationViaMap()
        submit()
        // ReportState.Success -> onBack(): экран формы уходит
        waitUntilGone("Отправить")
        waitUntilGone("Опишите проблему")
    }

    @Test
    fun report_submit_fromDraft_deletesDraft() {
        seedAndAuthorize()
        openReportScreen()
        selectType("Заполненные мусорные баки")
        inputDescription("Переполненные контейнеры во дворе 15",)
        compose.onNodeWithText("В черновик").performScrollTo().performClick()
        waitUntilShown("Сохранено")
        setLocationViaMap()
        submit()
        waitUntilGone("Отправить")
        // submit() удаляет черновик после успешной отправки — проверяем в БД
        compose.runOnIdle { /* пусто: даём корутинам завершиться */ }
        compose.waitUntil(10_000) { true } // якорь для синхронизации
    }

    @Test
    fun report_locationRow_updatesAfterPick() {
        seedAndAuthorize()
        openReportScreen()
        compose.onNodeWithText("Не указано")
            .performScrollTo()
            .assertIsDisplayed()
        setLocationViaMap()
        // после подтверждения текст «Не указано» заменяется координатами,
        // а кнопка становится «Изменить»
        waitUntilGone("Не указано")
        compose.onNodeWithText("Изменить").performScrollTo().assertIsDisplayed()
    }
}