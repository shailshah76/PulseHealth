package com.shail.pulse

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shail.pulse.data.HealthRepository
import com.shail.pulse.ui.PulseApp
import com.shail.pulse.ui.screens.LoadingScreen
import com.shail.pulse.ui.screens.OnboardingMode
import com.shail.pulse.ui.screens.OnboardingScreen
import com.shail.pulse.ui.theme.Pulse
import com.shail.pulse.ui.theme.PulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: HealthViewModel = viewModel()
            val appearance by vm.settings.appearance.collectAsStateWithLifecycle()
            PulseTheme(appearance) {
                // Light status/nav bar icons on dark themes, dark icons on light ones.
                val dark = Pulse.isDark
                DisposableEffect(dark) {
                    val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    onDispose { }
                }
                val state by vm.state.collectAsStateWithLifecycle()
                val date by vm.selectedDate.collectAsStateWithLifecycle()
                val detail by vm.dayDetail.collectAsStateWithLifecycle()
                val goals by vm.goals.collectAsStateWithLifecycle()
                val missing by vm.missingPermissions.collectAsStateWithLifecycle()
                val sync by vm.sync.collectAsStateWithLifecycle()
                val profile by vm.profile.collectAsStateWithLifecycle()
                val permissionLauncher = rememberLauncherForActivityResult(
                    PermissionController.createRequestPermissionResultContract(HealthRepository.PROVIDER_PACKAGE)
                ) { vm.refresh(force = true) }

                LifecycleResumeEffect(Unit) {
                    vm.onResume()
                    onPauseOrDispose { vm.onPause() }
                }

                Crossfade(targetState = state::class, label = "screen") { kind ->
                    when (kind) {
                        UiState.Loading::class -> LoadingScreen()
                        UiState.NeedsPermission::class -> OnboardingScreen(
                            mode = OnboardingMode.CONNECT,
                            onPrimary = { permissionLauncher.launch(HealthRepository.PERMISSIONS) },
                            onSample = { vm.setSampleMode(true) },
                        )
                        UiState.Unavailable::class -> {
                            val s = state as? UiState.Unavailable
                            OnboardingScreen(
                                mode = if (s?.updateRequired == true) OnboardingMode.INSTALL else OnboardingMode.UNSUPPORTED,
                                onPrimary = ::openHealthConnectInStore,
                                onSample = { vm.setSampleMode(true) },
                            )
                        }
                        else -> {
                            val s = state as? UiState.Ready ?: return@Crossfade
                            PulseApp(
                                history = s.history,
                                refreshing = s.refreshing,
                                sync = sync,
                                date = date,
                                detail = detail,
                                goals = goals,
                                missingPermissions = missing.size,
                                onRefresh = { vm.refresh(user = true) },
                                onSync = { vm.refresh() },
                                onDate = vm::selectDate,
                                onGoals = vm::updateGoals,
                                onSampleMode = vm::setSampleMode,
                                onManagePermissions = { permissionLauncher.launch(HealthRepository.PERMISSIONS) },
                                onOpenHealthConnect = ::openHealthConnect,
                                appearance = appearance,
                                onAppearance = vm.settings::updateAppearance,
                                profile = profile,
                                onProfile = vm::updateProfile,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openHealthConnect() {
        val action = if (Build.VERSION.SDK_INT >= 34) "android.health.connect.action.HEALTH_HOME_SETTINGS"
        else HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS
        runCatching { startActivity(Intent(action)) }
    }

    private fun openHealthConnectInStore() {
        val uri = Uri.parse(
            "market://details?id=${HealthRepository.PROVIDER_PACKAGE}&url=healthconnect%3A%2F%2Fonboarding"
        )
        startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.android.vending").putExtra("overlay", true))
    }
}
