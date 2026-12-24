package com.example.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.UiLanguage
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MonetizationScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SpamShieldScreen
import com.example.ui.theme.KrishnenduAiTheme
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_SPAM_SHIELD = "spam_shield"
const val ROUTE_RULES = "rules"
const val ROUTE_HISTORY = "history"
const val ROUTE_PRO = "pro_monetization"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KrishnenduApp(
    viewModel: MainViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val replyLogs by viewModel.replyLogs.collectAsStateWithLifecycle()
    val todayReplyCount by viewModel.todayReplyCount.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val spamRules by viewModel.spamRules.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val quotaStatus by viewModel.quotaStatus.collectAsStateWithLifecycle()
    val isPermissionGranted by viewModel.isNotificationAccessGranted.collectAsStateWithLifecycle()
    val isCallScreeningRoleHeld by viewModel.isCallScreeningRoleHeld.collectAsStateWithLifecycle()
    val sandboxState by viewModel.sandboxState.collectAsStateWithLifecycle()
    val spamScanState by viewModel.spamScanState.collectAsStateWithLifecycle()

    val isBengali = settings.uiLanguage == UiLanguage.BENGALI
    val strings = BilingualStrings.get(isBengali)
    val proStrings = BilingualProStrings.get(isBengali)

    val callScreeningLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK || result.resultCode == Activity.RESULT_CANCELED) {
            viewModel.refreshCallScreeningRole()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val isProScreen = currentRoute == ROUTE_PRO

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val showSnackbar: (String) -> Unit = { msg ->
        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val destinations = listOf(
        NavDestination(
            route = ROUTE_DASHBOARD,
            label = strings.navDashboard,
            selectedIcon = Icons.Filled.Dashboard,
            unselectedIcon = Icons.Outlined.Dashboard,
            testTag = "nav_dashboard"
        ),
        NavDestination(
            route = ROUTE_SPAM_SHIELD,
            label = strings.navSpamShield,
            selectedIcon = Icons.Filled.Shield,
            unselectedIcon = Icons.Outlined.Shield,
            testTag = "nav_spam_shield"
        ),
        NavDestination(
            route = ROUTE_RULES,
            label = strings.navRules,
            selectedIcon = Icons.Filled.Tune,
            unselectedIcon = Icons.Outlined.Tune,
            testTag = "nav_rules"
        ),
        NavDestination(
            route = ROUTE_HISTORY,
            label = strings.navHistory,
            selectedIcon = Icons.Filled.History,
            unselectedIcon = Icons.Outlined.History,
            testTag = "nav_history"
        )
    )

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openProScreen: () -> Unit = {
        if (currentRoute != ROUTE_PRO) {
            navController.navigate(ROUTE_PRO) {
                launchSingleTop = true
            }
        }
    }

    KrishnenduAiTheme {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 680.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        navigationIcon = {
                            if (isProScreen) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("pro_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_krishnendu_icon),
                                    contentDescription = strings.appName,
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        },
                        title = {
                            if (isProScreen) {
                                Text(
                                    text = proStrings.screenTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = strings.appName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.appTagline,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        actions = {
                            if (!isProScreen) {
                                Surface(
                                    color = Color(0xFFF5B942).copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, Color(0xFFF5B942).copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = openProScreen)
                                        .testTag("top_bar_pro_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = "Pro & Earnings",
                                            tint = Color(0xFFF5B942),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = proStrings.proBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFF5B942),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { viewModel.toggleUiLanguage() }
                                    .testTag("ui_language_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Translate,
                                        contentDescription = "Switch Language",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isBengali) "EN" else "বাং",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail && !isProScreen) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail && !isProScreen) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(modifier = Modifier.size(12.dp))
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                settings = settings,
                                isBengali = isBengali,
                                strings = strings,
                                proStrings = proStrings,
                                quotaStatus = quotaStatus,
                                isPermissionGranted = isPermissionGranted,
                                todayReplyCount = todayReplyCount,
                                rulesCount = rules.size,
                                sandboxState = sandboxState,
                                onGrantPermission = viewModel::openNotificationAccessSettings,
                                onRefreshPermission = viewModel::refreshNotificationAccess,
                                onMasterToggle = viewModel::setMasterEnabled,
                                onAppToggle = viewModel::toggleAppEnabled,
                                onAutoDetectOtherToggle = viewModel::setAutoDetectOtherApps,
                                onRunSandboxTest = viewModel::runSandboxReplyTest,
                                onOpenPro = openProScreen
                            )
                        }

                        composable(ROUTE_SPAM_SHIELD) {
                            SpamShieldScreen(
                                settings = settings,
                                isBengali = isBengali,
                                strings = strings,
                                isRoleSupported = viewModel.isCallScreeningSupported,
                                isRoleHeld = isCallScreeningRoleHeld,
                                spamRules = spamRules,
                                callLogs = callLogs,
                                scanState = spamScanState,
                                onGrantRole = {
                                    viewModel.createCallScreeningRoleIntent()?.let { intent ->
                                        callScreeningLauncher.launch(intent)
                                    }
                                },
                                onRefreshRole = viewModel::refreshCallScreeningRole,
                                onMasterToggle = viewModel::setSpamProtectionEnabled,
                                onAiCheckToggle = viewModel::setAiSpamCheckEnabled,
                                onSilenceHiddenToggle = viewModel::setSilenceHiddenCalls,
                                onBlockModeChange = viewModel::setSpamBlockMode,
                                onRiskThresholdChange = viewModel::setSpamRiskThreshold,
                                onAnalyzeCall = viewModel::analyzeSuspiciousCall,
                                onAddOrUpdateSpamRule = { pattern, isPrefix, type, label, existingId ->
                                    if (existingId == 0L && !quotaStatus.canAddSpamRule) {
                                        showSnackbar(proStrings.quotaReachedRuleToast)
                                    } else {
                                        viewModel.addOrUpdateSpamRule(pattern, isPrefix, type, label, existingId)
                                    }
                                },
                                onToggleSpamRule = viewModel::toggleSpamRuleEnabled,
                                onDeleteSpamRule = viewModel::deleteSpamRule,
                                onDeleteCallLog = viewModel::deleteCallLog,
                                onClearCallLogs = viewModel::clearAllCallLogs,
                                onShowMessage = showSnackbar
                            )
                        }

                        composable(ROUTE_RULES) {
                            RulesScreen(
                                settings = settings,
                                isBengali = isBengali,
                                strings = strings,
                                rules = rules,
                                onSavePersona = viewModel::saveCustomPersona,
                                onSelectTone = viewModel::setReplyTone,
                                onSelectLanguage = viewModel::setReplyLanguage,
                                onSkipGroupChatsToggle = viewModel::setSkipGroupChats,
                                onCooldownChange = viewModel::setCooldownSeconds,
                                onDelayChange = viewModel::setReplyDelaySeconds,
                                onAddOrUpdateRule = { keyword, reply, enhanceAi, targetAppId, existingId ->
                                    if (existingId == 0L && !quotaStatus.canAddReplyRule) {
                                        showSnackbar(proStrings.quotaReachedRuleToast)
                                    } else {
                                        viewModel.addOrUpdateRule(keyword, reply, enhanceAi, targetAppId, existingId)
                                    }
                                },
                                onToggleRule = viewModel::toggleRuleEnabled,
                                onDeleteRule = viewModel::deleteRule
                            )
                        }

                        composable(ROUTE_HISTORY) {
                            HistoryScreen(
                                isBengali = isBengali,
                                strings = strings,
                                logs = replyLogs,
                                onDeleteLog = viewModel::deleteLog,
                                onClearAllLogs = viewModel::clearAllLogs,
                                onShowMessage = showSnackbar
                            )
                        }

                        composable(ROUTE_PRO) {
                            MonetizationScreen(
                                isBengali = isBengali,
                                proStrings = proStrings,
                                quotaStatus = quotaStatus,
                                referralCode = settings.referralCode,
                                upiId = settings.upiId,
                                websiteUrl = settings.websiteUrl,
                                onSaveUpiId = viewModel::saveUpiId,
                                onSaveWebsiteUrl = viewModel::saveWebsiteUrl,
                                onShowMessage = showSnackbar
                            )
                        }
                    }
                }
            }
        }
    }
}
