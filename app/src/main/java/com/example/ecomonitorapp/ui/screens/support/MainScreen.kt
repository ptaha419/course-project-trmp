package com.example.ecomonitorapp.ui.screens.support

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ecomonitorapp.MainActivity
import com.example.ecomonitorapp.data.repositories.ReportRepository
import com.example.ecomonitorapp.data.repositories.UserRepository
import com.example.ecomonitorapp.models.UserRole
import com.example.ecomonitorapp.ui.screens.HomeScreen
import com.example.ecomonitorapp.ui.screens.map.MapScreen
import com.example.ecomonitorapp.ui.screens.account.AccountScreen
import com.example.ecomonitorapp.ui.screens.account.EditAccountScreen
import com.example.ecomonitorapp.ui.screens.notification.NotificationScreen
import com.example.ecomonitorapp.ui.screens.reports.AllReportsScreen
import com.example.ecomonitorapp.ui.screens.reports.MyReportsScreen
import com.example.ecomonitorapp.ui.screens.reports.ReportScreen
import com.example.ecomonitorapp.ui.screens.violationCards.AllViolationCardsScreen
import com.example.ecomonitorapp.ui.screens.violationCards.ViolationCardScreen
import com.example.ecomonitorapp.ui.viewmodels.account.AccountState
import com.example.ecomonitorapp.ui.viewmodels.account.AccountViewModel
import com.example.ecomonitorapp.ui.viewmodels.account.EditAccountViewModel
import com.example.ecomonitorapp.ui.viewmodels.reports.ReportViewModel
import com.example.ecomonitorapp.ui.viewmodels.violationCards.ViolationCardViewModel
import kotlinx.coroutines.launch
import com.example.ecomonitorapp.ui.screens.roleLabel
import com.example.ecomonitorapp.ui.viewmodels.notification.NotificationViewModel

// Модель раздела меню
data class DrawerItem(val title: String, val icon: ImageVector, val route: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    userRepository: UserRepository,
    reportRepository: ReportRepository,
    onLogout: () -> Unit
) {
    val userId = userRepository.getCurrentUserId()

    var userRole by remember { mutableStateOf<UserRole?>(null) }
    var userName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(userId) {
        userRole = userRepository.getUserRole(userId)
        userName = userRepository.getUserName(userId)
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    MainActivity.navControllerForTests = navController

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"

    val notificationsVm: NotificationViewModel =
        viewModel(factory = NotificationViewModel.factory(LocalContext.current))
    val unreadCount by notificationsVm.unreadCountFlow.collectAsStateWithLifecycle(0)

    LaunchedEffect(Unit) { notificationsVm.observeUnread() }

    val title = when {
        currentRoute?.startsWith("account") == true -> "Личный кабинет"
        currentRoute?.startsWith("editAccount") == true -> "Редактирование"
        currentRoute == "map" -> "Карта города"
        currentRoute?.startsWith("report") == true -> {
            val args = backStackEntry?.arguments
            val reportId = args?.getLong("reportId", -1L) ?: -1L
            val draftId  = args?.getLong("draftId", -1L)  ?: -1L
            if (reportId != -1L || draftId != -1L) "Обращение" else "Новое обращение"
        }
        currentRoute == "allReports" -> "Список обращений"
        currentRoute == "myReports" -> "Мои обращения"
        currentRoute == "allViolationCards" -> "Карточки нарушений"
        currentRoute?.startsWith("violationCard") == true -> "Карточка нарушения"
        currentRoute == "docs" -> "Руководство пользователя"
        else -> "Главная"
    }

    val drawerItems = mutableListOf(
        DrawerItem("Главная", Icons.Filled.Home, "home"),
        DrawerItem("Личный кабинет", Icons.Filled.Person, "account"),
        DrawerItem("Новое обращение", Icons.Filled.Add, "report"),
        DrawerItem("Мои обращения", Icons.AutoMirrored.Filled.List, "myReports"),
    )
    if (userRole == UserRole.MODERATOR) {
        drawerItems.add(DrawerItem("Список всех обращений", Icons.Filled.Layers, "allReports"))
    }
    if (userRole == UserRole.MODERATOR || userRole == UserRole.INSPECTOR) {
        drawerItems.add(DrawerItem("Карточки нарушений", Icons.Filled.Folder, "allViolationCards"))
    }
    drawerItems.add(DrawerItem("Карта города", Icons.Filled.Map, "map"))
    drawerItems.add(DrawerItem("Руководство пользователя", Icons.AutoMirrored.Filled.MenuBook, "docs"))

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = currentRoute != "map",
        drawerContent = {
            ModalDrawerSheet {
                // Шапка drawer'а: аватар, имя, роль
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        val initial = userName?.trim()?.firstOrNull()?.uppercase()
                        if (initial != null) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "Профиль",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = userName ?: "Гость",
                            style = MaterialTheme.typography.titleMedium
                        )
                        userRole?.let {
                            Text(
                                text = roleLabel(it),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    drawerItems.forEach { item ->
                        NavigationDrawerItem(
                            label = { Text(item.title) },
                            icon = { Icon(item.icon, contentDescription = item.title) },
                            selected = currentRoute == item.route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navController.navigate(item.route) {
                                    popUpTo("home") // срезаем стек, чтобы он не рос
                                    launchSingleTop = true // без дублей, если клик по текущему пункту
                                }
                            }
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title) },
                    windowInsets = WindowInsets(0),
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (currentRoute == "map") navController.popBackStack()
                                else scope.launch { drawerState.open() }
                            }
                        ) {
                            Icon(
                                imageVector = if (currentRoute == "map") Icons.AutoMirrored.Filled.ArrowBack
                                else Icons.Filled.Menu,
                                contentDescription = if (currentRoute == "map") "Назад" else "Открыть меню"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    actions = {
                        IconButton(onClick = { navController.navigate("notifications") { launchSingleTop = true } }) {
                            BadgedBox(badge = {
                                if (unreadCount > 0) Badge { Text(unreadCount.toString()) }
                            }) {
                                Icon(Icons.Filled.Notifications, contentDescription = "Уведомления")
                            }
                        }
                    }
                )
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding),
                // плавные переходы между экранами
                enterTransition = {
                    slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn()
                },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = {
                    slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut()
                }
            ) {
                composable("home") {
                    HomeScreen(
                        userName = userName,
                        userRole = userRole,
                        onOpenAccount = {
                            if (userId != -1L) navController.navigate("account?userId=$userId")
                        },
                        onOpenMap = { navController.navigate("map") },
                        onCreateReport = { navController.navigate("report") },
                        onOpenMyReports = { navController.navigate("myReports") },
                        onOpenListOfReports = { navController.navigate("allReports") },
                        onOpenListOfViolationCards = { navController.navigate("allViolationCards") },
                        onOpenDocs = { navController.navigate("docs") { launchSingleTop = true } }
                    )
                }
                composable("docs") {
                    DocsScreen(
                        contentPadding = PaddingValues(0.dp),
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("notifications") {
                    NotificationScreen(
                        vm = viewModel(factory = NotificationViewModel.factory(LocalContext.current)),
                        onBack = { navController.popBackStack() },
                        onOpenLink = { link ->
                            when {
                                link == "docs" -> navController.navigate("docs") { launchSingleTop = true }
                                link.startsWith("violationCard/") -> navController.navigate(link)
                                link.startsWith("report?") -> navController.navigate(link)
                            }
                        }
                    )
                }
                composable(
                    "account?userId={userId}",
                    arguments = listOf(
                        navArgument("userId") {
                            type = NavType.LongType
                            defaultValue = -1L   // если id не передали — значение по умолчанию
                        }
                    )
                ) { backStackEntry ->
                    var userId = backStackEntry.arguments?.getLong("userId") ?: -1L
                    // если id не передали (переход из меню) — берём его из хранилища
                    if (userId == -1L) {
                        userId = userRepository.getCurrentUserId()
                    }
                    val viewModel: AccountViewModel = viewModel(
                        factory = AccountViewModel.factory(LocalContext.current.applicationContext)
                    )
                    AccountScreen(
                        vm = viewModel,
                        userId = userId,
                        onEditClick = { navController.navigate("editAccount/$userId") },
                        onLogoutClick = {
                            viewModel.logout {
                                onLogout()
                            }
                        }
                    )
                }
                composable(
                    "editAccount/{userId}",
                    arguments = listOf(navArgument("userId") { type = NavType.LongType })
                ) { backStackEntry ->
                    val userId = backStackEntry.arguments?.getLong("userId") ?: return@composable
                    EditAccountScreen(
                        userId = userId,
                        onBack = { navController.popBackStack() },
                        vm = viewModel(
                            factory = EditAccountViewModel.factory(LocalContext.current)
                        )
                    )
                }
                composable("map") {
                    val viewModel: AccountViewModel = viewModel(
                        factory = AccountViewModel.factory(LocalContext.current.applicationContext)
                    )
                    val userId = userRepository.getCurrentUserId()

                    LaunchedEffect(userId) {
                        if (userId != -1L) viewModel.loadUser(userId)
                    }

                    val state by viewModel.stateFlow.collectAsStateWithLifecycle()
                    val userCity = (state as? AccountState.Loaded)?.user?.city ?: ""

                    MapScreen(
                        userCity = userCity,
                        repository = reportRepository,
                        onCardClick = { cardId ->
                            if (userRole == UserRole.MODERATOR) navController.navigate("violationCard/$cardId")
                        }
                    )
                }
                composable("allReports") {
                    AllReportsScreen(
                        onOpenReport = { reportId ->
                            navController.navigate("report?reportId=$reportId")
                        }
                    )
                }
                composable("myReports") {
                    MyReportsScreen(
                        onOpenReport = { reportId ->
                            navController.navigate("report?reportId=$reportId")
                        },
                        onOpenDraft = { draftId ->
                            navController.navigate("report?draftId=$draftId")
                        }
                    )
                }
                composable(
                    "report?reportId={reportId}",
                    arguments = listOf(
                        navArgument("reportId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val vm: ReportViewModel = viewModel(factory = ReportViewModel.factory(LocalContext.current))
                    val accountVm: AccountViewModel = viewModel(
                        factory = AccountViewModel.factory(LocalContext.current.applicationContext)
                    )
                    val userId = userRepository.getCurrentUserId()
                    LaunchedEffect(userId) {
                        if (userId != -1L) accountVm.loadUser(userId)
                    }
                    val accountState by accountVm.stateFlow.collectAsStateWithLifecycle()
                    val userCity = (accountState as? AccountState.Loaded)?.user?.city ?: ""

                    LaunchedEffect(entry) {
                        val reportId = entry.arguments?.getLong("reportId") ?: -1L
                        if (reportId != -1L) vm.loadReport(reportId)
                    }
                    ReportScreen(
                        vm = vm,
                        userCity = userCity,
                        onBack = { navController.popBackStack() },
                        onBackToHome = {
                            if (!navController.popBackStack("home", inclusive = false)) {
                                navController.popBackStack() // страховка, если home в стеке нет
                            }
                        },
                        onOpenCard = { cardId -> navController.navigate("violationCard/$cardId") },
                    )
                }

                composable(
                    "report?draftId={draftId}",
                    arguments = listOf(
                        navArgument("draftId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val vm: ReportViewModel = viewModel(factory = ReportViewModel.factory(LocalContext.current))
                    val accountVm: AccountViewModel = viewModel(
                        factory = AccountViewModel.factory(LocalContext.current.applicationContext)
                    )
                    val userId = userRepository.getCurrentUserId()
                    LaunchedEffect(userId) {
                        if (userId != -1L) accountVm.loadUser(userId)
                    }
                    val accountState by accountVm.stateFlow.collectAsStateWithLifecycle()
                    val userCity = (accountState as? AccountState.Loaded)?.user?.city ?: ""

                    LaunchedEffect(entry) {
                        val draftId = entry.arguments?.getLong("draftId") ?: -1L
                        if (draftId != -1L) vm.loadDraft(draftId)
                    }
                    ReportScreen(
                        vm = vm,
                        userCity = userCity,
                        onBack = { navController.popBackStack() },
                        onBackToHome = {
                            if (!navController.popBackStack("home", inclusive = false)) {
                                navController.popBackStack() // страховка, если home в стеке нет
                            }
                        },
                        onOpenCard = { cardId -> navController.navigate("violationCard/$cardId") },
                    )
                }
                composable("allViolationCards") {
                    if (userRole == UserRole.MODERATOR || userRole == UserRole.INSPECTOR) {
                        AllViolationCardsScreen(
                            isInspector = userRole == UserRole.INSPECTOR,
                            onOpenCard = { cardId -> navController.navigate("violationCard/$cardId") }
                        )
                    } else {
                        AccessDeniedScreen(onBack = { navController.popBackStack() })
                    }
                }
                composable(
                    "violationCard/{cardId}",
                    arguments = listOf(navArgument("cardId") { type = NavType.LongType })
                ) { entry ->
                    if (userRole == UserRole.MODERATOR || userRole == UserRole.INSPECTOR) {
                        val vm: ViolationCardViewModel =
                            viewModel(factory = ViolationCardViewModel.factory(LocalContext.current))
                        ViolationCardScreen(
                            vm = vm,
                            cardId = entry.arguments?.getLong("cardId") ?: return@composable,
                            onBack = { navController.popBackStack() },
                        )
                    } else {
                        AccessDeniedScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}