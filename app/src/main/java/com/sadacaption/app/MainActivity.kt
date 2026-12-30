package com.sadacaption.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sadacaption.app.ui.MainViewModel
import com.sadacaption.app.ui.screens.HomeScreen
import com.sadacaption.app.ui.screens.SettingsScreen
import com.sadacaption.app.ui.screens.StudioScreen
import com.sadacaption.app.ui.theme.AccentIndigo
import com.sadacaption.app.ui.theme.SadaCaptionTheme
import com.sadacaption.app.ui.theme.SurfaceDark
import com.sadacaption.app.ui.theme.SurfaceElevated
import com.sadacaption.app.ui.theme.TextPrimary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SadaCaptionTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SadaCaptionApp()
                }
            }
        }
    }
}

@Composable
private fun SadaCaptionApp(vm: MainViewModel = viewModel()) {
    val navController = rememberNavController()
    val settings by vm.settings.collectAsState()
    val studio by vm.studio.collectAsState()
    val models by vm.models.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            vm.selectVideo(uri)
            navController.navigate("studio") {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(studio.snackMessage) {
        studio.snackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearSnack()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = "home") {
            composable("home") {
                HomeScreen(
                    settings = settings,
                    modelState = models,
                    onPickVideo = {
                        pickVideoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    onSelectEngine = { mode ->
                        vm.updateSettings { it.copy(engineMode = mode) }
                    },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable("studio") {
                StudioScreen(
                    studio = studio,
                    settings = settings,
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") },
                    onToast = { msg -> vm.showMessage(msg) }
                )
            }
            composable("settings") {
                SettingsScreen(
                    settings = settings,
                    modelState = models,
                    viewModel = vm,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = SurfaceElevated,
                contentColor = TextPrimary
            )
        }
    }

    studio.errorMessage?.let { errorMsg ->
        AlertDialog(
            onDismissRequest = { vm.clearError() },
            containerColor = SurfaceDark,
            title = { Text("تنبيه", color = TextPrimary) },
            text = { Text(errorMsg, color = TextPrimary) },
            confirmButton = {
                Button(
                    onClick = { vm.clearError() },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentIndigo)
                ) {
                    Text("حسناً", color = Color.White)
                }
            }
        )
    }
}
