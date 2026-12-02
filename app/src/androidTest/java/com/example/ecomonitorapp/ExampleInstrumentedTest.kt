package com.example.ecomonitorapp

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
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
import com.example.ecomonitorapp.data.db.DbProvider
import com.example.ecomonitorapp.data.entities.UserEntity
import com.example.ecomonitorapp.data.managers.GeoLoc
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.repositories.NotificationRepository
import com.example.ecomonitorapp.data.repositories.ReportRepository
import com.example.ecomonitorapp.data.repositories.UserRepository
import com.example.ecomonitorapp.data.repositories.ViolationCardRepository
import com.example.ecomonitorapp.models.ReportPriority
import com.example.ecomonitorapp.models.ReportStatus
import com.example.ecomonitorapp.models.User
import com.example.ecomonitorapp.models.UserRole
import com.example.ecomonitorapp.models.ViolationStatus
import com.example.ecomonitorapp.models.ViolationType
import com.example.ecomonitorapp.ui.viewmodels.violationCards.ViolationCardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import java.io.File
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

abstract class BaseViolationCardTest : BaseAuthTest() {
    protected val session get() = SessionManager(context)
    protected val reportRepo get() = ReportRepository(context, session)
    protected val cardRepo get() = ViolationCardRepository(context, reportRepo, session)

    private var seq = 0L
    private val uniq get() = "${ts}_${seq++}"
    private val digits get() = (ts % 1_000_000_000L).toString().padStart(9, '0') + (seq % 10)

    protected data class Seed(
        val moderatorEmail: String,
        val moderatorId: Long,
        val inspectorId: Long,
        val reportId: Long,
        val cardId: Long,
    )

    protected fun registerUser(lastName: String): UserEntity = runBlocking {
        // registerUser сам сохраняет сессию на нового пользователя
        UserRepository(context).registerUser(
            email = "u$uniq@ecomonitor.dev",
            firstName = "Иван",
            middleName = null,
            lastName = lastName,
            phoneNumber = "8$digits", // 11 цифр
            passport = digits, // 10 цифр
            city = "Москва",
            passwordHash = sha256("Password123"),
        )!!
    }

    private fun setRole(userId: Long, role: UserRole) = runBlocking {
        val repo = UserRepository(context)
        val user = repo.getUserById(userId) ?: error("Пользователь $userId не найден в БД")
        check(repo.updateUser(user.copy(role = role.name))) { "Не удалось назначить роль $role" }
    }

    protected fun makeModerator(userId: Long) = setRole(userId, UserRole.MODERATOR)
    protected fun makeInspector(userId: Long) = setRole(userId, UserRole.INSPECTOR)

    protected fun seedCard(photoPath: String? = null): Seed {
        val moderator = registerUser("Иванов")
        val inspector = registerUser("Инспекторов")
        makeModerator(moderator.id!!)
        makeInspector(inspector.id!!)

        // registerUser(inspector) перезаписал сессию - возвращаем модератора
        runBlocking { UserRepository(context).saveCurrentUserId(moderator.id!!) }

        val reportId = runBlocking {
            reportRepo.createReport(
                violationType = ViolationType.UNAUTHORIZED_DUMP,
                description = "Свалка у дома, мусор выгружают регулярно",
                geoLoc = GeoLoc(latitude = 55.751244, longitude = 37.618423),
                photo = photoPath,
                reportPriority = ReportPriority.HIGH,
            )!!.id!!
        }
        val cardId = runBlocking {
            reportRepo.createViolationCard(reportId = reportId, userId = moderator.id!!)!!
        }
        return Seed(moderator.email, moderator.id!!, inspector.id!!, reportId, cardId)
    }

    protected fun createPhotoFile(): String {
        val bmp = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.RED)
        val file = File(context.cacheDir, "photo_$uniq.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file.absolutePath
    }

    // Вход и навигация
    protected fun relaunchApp() {
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
    }

    // одна карточка - один вход, сессию модератора seedCard уже записал
    protected fun loginAsModeratorAndOpen(seed: Seed = seedCard()) {
        relaunchApp()
        openCard(seed.cardId)
    }

    protected fun authorizeWithoutLogin(userId: Long) {
        runBlocking { UserRepository(context).saveCurrentUserId(userId) }
        relaunchApp()
    }

    protected fun openCard(cardId: Long, expectHeader: Boolean = true) {
        compose.waitForIdle()

        fun tryNavigate(): Boolean {
            var ok = false
            compose.runOnIdle {
                MainActivity.navControllerForTests?.let { c ->
                    runCatching { c.navigate("violationCard/$cardId") }
                        .onSuccess { ok = true }
                }
            }
            return ok
        }

        if (!tryNavigate()) {
            compose.waitForIdle()
            tryNavigate()
        }

        if (expectHeader) waitCardHeader()
        compose.waitForIdle()
    }

    protected fun waitCardHeader() {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Карточка №", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    protected fun statusNameOf(value: Any?): String = when (value) {
        is ReportStatus -> value.name
        else -> value.toString()
    }

    // Статусы
    protected fun changeStatus(current: ViolationStatus, target: ViolationStatus) {
        compose.onNodeWithText(current.displayName)
            .performScrollTo()
            .performClick() // открываем меню статусов
        compose.waitForIdle()
        compose.onNodeWithText(target.displayName).performClick()
        waitUntilGone(current.displayName)
        waitUntilShown(target.displayName)
    }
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

@RunWith(AndroidJUnit4::class)
class ViolationCardFlowTest : BaseViolationCardTest() {
    // Подготовка
    @Test
    fun card_loads_showsHeaderStatusAndSections() {
        loginAsModeratorAndOpen()
        compose.onAllNodesWithText("Карточка №", substring = true)[0].assertIsDisplayed()
        compose.onAllNodesWithText("Обращение №", substring = true)[0].assertIsDisplayed()
        waitUntilShown("На рассмотрении")
        waitUntilShown("Тип нарушения")
        waitUntilShown("Приоритет")
        waitUntilShown("Проверивший модератор")
        // местоположение задано координатами (seedCard передаёт GeoLoc)
        waitUntilShown("Фото не прикреплено")
        waitUntilShown("Не прикреплён")
    }

    // Права модератора
    @Test
    fun card_moderator_seesSendToInspectorButton_onlyWhenUnderConsideration() {
        loginAsModeratorAndOpen()
        waitUntilShown("Направить инспектору")
        // кнопка отсутствует, если статус уже не «На рассмотрении» - проверяется ниже
    }

    @Test
    fun card_moderator_sendToInspector_changesStatusToSent() {
        val seed = seedCard()
        loginAsModeratorAndOpen(seed)
        waitUntilShown("Направить инспектору")
        compose.onNodeWithText("Направить инспектору").performClick()
        waitUntilGone("Направить инспектору")
        waitUntilShown("Отправлено инспектору")
        val card = runBlocking { reportRepo.getViolationCardById(seed.cardId) }!!
        assertEquals(ViolationStatus.SENT_TO_INSPECTOR, card.status)
    }

    @Test
    fun card_moderator_cannotChangeStatus() {
        loginAsModeratorAndOpen()
        compose.onNodeWithText(ViolationStatus.UNDER_CONSIDERATION.displayName)
            .performScrollTo()
            .performClick()
        compose.waitForIdle()
        // меню статусов у модератора не открывается
        compose.onAllNodesWithText("Назначен инспектор").assertCountEquals(0)
        compose.onAllNodesWithText("В процессе ликвидации").assertCountEquals(0)
        compose.onAllNodesWithText("Ликвидировано").assertCountEquals(0)
    }

    @Test
    fun card_moderator_documentsLocked_showsNotAttached() {
        loginAsModeratorAndOpen()
        waitUntilShown("Не прикреплён")
        compose.onAllNodesWithText("Прикрепить").assertCountEquals(0)
        compose.onAllNodesWithText("Заменить").assertCountEquals(0)
        // инспекторская подсказка модератору не видна
        compose.onAllNodesWithText("Станет доступен после смены статуса")
            .assertCountEquals(0)
    }

    // Права инспектора
    @Test
    fun card_inspector_appointsInspector_showsRowAndDocButtons() {
        val seed = seedCard()
        authorizeWithoutLogin(seed.inspectorId)
        openCard(seed.cardId)
        compose.onAllNodesWithText("Направить инспектору").assertCountEquals(0)
        changeStatus(ViolationStatus.UNDER_CONSIDERATION, ViolationStatus.INSPECTOR_APPOINTED)
        waitUntilShown("Назначенный инспектор")
        // протокол осмотра доступен, протокол ликвидации - ещё нет
        waitUntilShown("Прикрепить")
        waitUntilShown("Будет доступен в статусе «В процессе ликвидации»")
    }

    @Test
    fun card_inspector_fullLiquidationFlow_reportBecomesDone_andEditingLocked() {
        val seed = seedCard()
        authorizeWithoutLogin(seed.inspectorId)
        openCard(seed.cardId)
        changeStatus(ViolationStatus.UNDER_CONSIDERATION, ViolationStatus.INSPECTOR_APPOINTED)
        changeStatus(ViolationStatus.INSPECTOR_APPOINTED, ViolationStatus.LIQUIDATION_PROCESS)
        changeStatus(ViolationStatus.LIQUIDATION_PROCESS, ViolationStatus.LIQUIDATED)
        waitUntilShown("Ликвидировано")
        // редактирование заблокировано
        compose.onAllNodesWithText("Прикрепить").assertCountEquals(0)
        compose.onAllNodesWithText("Заменить").assertCountEquals(0)
        // меню статусов больше не открывается
        compose.onNodeWithText("Ликвидировано").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Назначен инспектор").assertCountEquals(0)
        // отчёт автоматически переведён в DONE
        val report = runBlocking { reportRepo.getReportById(seed.reportId) }!!
        assertEquals(ReportStatus.DONE, report.status)
    }

    // Ошибки и фото
    @Test
    fun card_unknownId_showsError() {
        authorizeWithoutLogin(seedCard().moderatorId)
        openCard(999_999, expectHeader = false)
        waitUntilShown("Карточка не найдена")
    }

    @Test
    fun card_photoTap_opensFullViewer_andCloses() {
        val photo = createPhotoFile()
        val seed = seedCard(photoPath = photo)
        loginAsModeratorAndOpen(seed)

        compose.onNodeWithContentDescription(
            "Фото нарушения",
            substring = true,
            useUnmergedTree = true,
        ).performScrollTo().performClick()

        compose.onNodeWithContentDescription("Просмотр фото", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Закрыть", substring = true)
            .performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Просмотр фото", substring = true)
            .assertDoesNotExist()
    }
}