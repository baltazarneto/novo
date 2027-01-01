package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.screens.BlueprintScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.StudioEditorScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ShortsForgeTheme
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViralAmber
import com.example.viewmodel.AppScreen
import com.example.viewmodel.ShortsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before setContent/ViewModels so DebugAppCheck token from launch intent is persisted
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            ShortsForgeTheme {
                ShortsForgeApp()
            }
        }
    }
}

@Composable
private fun ShortsForgeApp(viewModel: ShortsViewModel = viewModel()) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isTtsReady by viewModel.ttsEngine.isReady.collectAsStateWithLifecycle()
    val generatingImageSceneId by viewModel.generatingImageSceneId.collectAsStateWithLifecycle()
    val imageGenError by viewModel.imageGenError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    if (currentScreen == AppScreen.CREATE || currentScreen == AppScreen.BLUEPRINT) {
        BackHandler { viewModel.navigateTo(AppScreen.HOME) }
    }

    val showChrome = currentScreen != AppScreen.STUDIO

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    BottomNavBar(
                        currentScreen = currentScreen,
                        onSelect = viewModel::navigateTo
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    SideNavRail(
                        currentScreen = currentScreen,
                        onSelect = viewModel::navigateTo
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = currentScreen,
                        label = "screen_crossfade",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = if (currentScreen == AppScreen.STUDIO) 900.dp else 720.dp)
                    ) { screen ->
                        when (screen) {
                            AppScreen.HOME -> HomeScreen(
                                projects = projects,
                                isLiveAiConnected = viewModel.isLiveAiConnected,
                                onCreateNew = { viewModel.navigateTo(AppScreen.CREATE) },
                                onOpenProject = { proj, autoPlay -> viewModel.openProject(proj, autoPlay) },
                                onDuplicateProject = viewModel::duplicateProject,
                                onDeleteProject = viewModel::deleteProject,
                                onCloneCamelTemplate = viewModel::cloneCamelBlueprint,
                                onOpenBlueprint = { viewModel.navigateTo(AppScreen.BLUEPRINT) }
                            )

                            AppScreen.CREATE -> GeneratorScreen(
                                form = formState,
                                isLiveAiConnected = viewModel.isLiveAiConnected,
                                isTtsReady = isTtsReady,
                                onUpdateForm = viewModel::updateForm,
                                onTestVoice = {
                                    val sample = "Tem um segredo escondido dentro desse plano. Olha o porquê!"
                                    val ok = viewModel.ttsEngine.speak(
                                        text = sample,
                                        speechRate = formState.speechRate,
                                        pitch = formState.speechPitch
                                    )
                                    if (!ok) {
                                        viewModel.showToast("Voz do sistema indisponível neste emulador.")
                                    }
                                },
                                onGenerate = viewModel::generateScriptAndOpenStudio
                            )

                            AppScreen.BLUEPRINT -> BlueprintScreen(
                                onCloneCamelBlueprint = viewModel::cloneCamelBlueprint
                            )

                            AppScreen.STUDIO -> {
                                val project = activeProject
                                if (project != null) {
                                    StudioEditorScreen(
                                        project = project,
                                        playback = playbackState,
                                        exportState = exportState,
                                        onBack = { viewModel.navigateTo(AppScreen.HOME) },
                                        onSelectScene = viewModel::selectScene,
                                        onTogglePlayback = viewModel::togglePlayback,
                                        onRestartPlayback = viewModel::restartPlayback,
                                        onToggleVoice = viewModel::toggleVoiceEnabled,
                                        onUpdateProject = viewModel::updateActiveProject,
                                        onUpdateScene = viewModel::updateScene,
                                        onAddScene = viewModel::addNewScene,
                                        onDeleteScene = viewModel::removeScene,
                                        onMoveScene = viewModel::moveScene,
                                        onTestVoice = {
                                            val scene = project.scenes.getOrNull(playbackState.sceneIndex)
                                            val text = scene?.narration ?: project.title
                                            val ok = viewModel.ttsEngine.speak(
                                                text = text,
                                                speechRate = project.speechRate,
                                                pitch = project.speechPitch
                                            )
                                            if (!ok) {
                                                viewModel.showToast("Voz do sistema indisponível neste aparelho.")
                                            }
                                        },
                                        onStartExport = viewModel::startMp4Export,
                                        onCancelExport = viewModel::cancelExport,
                                        onDismissExportDialog = viewModel::dismissExportDialog,
                                        generatingImageSceneId = generatingImageSceneId,
                                        imageGenError = imageGenError,
                                        onGenerateAiImage = viewModel::generateAiImageForScene
                                    )
                                } else {
                                    LaunchedEffect(Unit) { viewModel.navigateTo(AppScreen.HOME) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavBar(
    currentScreen: AppScreen,
    onSelect: (AppScreen) -> Unit
) {
    val navColors = NavigationBarItemDefaults.colors(
        selectedIconColor = ObsidianBg,
        selectedTextColor = ViralAmber,
        indicatorColor = ViralAmber,
        unselectedIconColor = TextSecondary,
        unselectedTextColor = TextSecondary
    )
    NavigationBar(
        containerColor = SlateSurface,
        modifier = Modifier.navigationBarsPadding()
    ) {
        NavigationBarItem(
            selected = currentScreen == AppScreen.HOME,
            onClick = { onSelect(AppScreen.HOME) },
            icon = {
                Icon(
                    imageVector = if (currentScreen == AppScreen.HOME) Icons.Rounded.MovieCreation else Icons.Outlined.MovieCreation,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.nav_home), style = MaterialTheme.typography.labelSmall) },
            colors = navColors,
            modifier = Modifier.testTag("nav_home")
        )
        NavigationBarItem(
            selected = currentScreen == AppScreen.CREATE,
            onClick = { onSelect(AppScreen.CREATE) },
            icon = {
                Icon(
                    imageVector = if (currentScreen == AppScreen.CREATE) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.nav_create), style = MaterialTheme.typography.labelSmall) },
            colors = navColors,
            modifier = Modifier.testTag("nav_create")
        )
        NavigationBarItem(
            selected = currentScreen == AppScreen.BLUEPRINT,
            onClick = { onSelect(AppScreen.BLUEPRINT) },
            icon = {
                Icon(
                    imageVector = if (currentScreen == AppScreen.BLUEPRINT) Icons.Rounded.Analytics else Icons.Outlined.Analytics,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.nav_blueprint), style = MaterialTheme.typography.labelSmall) },
            colors = navColors,
            modifier = Modifier.testTag("nav_blueprint")
        )
    }
}

@Composable
private fun SideNavRail(
    currentScreen: AppScreen,
    onSelect: (AppScreen) -> Unit
) {
    val colors = NavigationRailItemDefaults.colors(
        selectedIconColor = ObsidianBg,
        selectedTextColor = ViralAmber,
        indicatorColor = ViralAmber,
        unselectedIconColor = TextSecondary,
        unselectedTextColor = TextSecondary
    )
    NavigationRail(
        containerColor = SlateSurface,
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        NavigationRailItem(
            selected = currentScreen == AppScreen.HOME,
            onClick = { onSelect(AppScreen.HOME) },
            icon = {
                Icon(
                    imageVector = if (currentScreen == AppScreen.HOME) Icons.Rounded.MovieCreation else Icons.Outlined.MovieCreation,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.nav_home)) },
            colors = colors
        )
        NavigationRailItem(
            selected = currentScreen == AppScreen.CREATE,
            onClick = { onSelect(AppScreen.CREATE) },
            icon = {
                Icon(
                    imageVector = if (currentScreen == AppScreen.CREATE) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.nav_create)) },
            colors = colors
        )
        NavigationRailItem(
            selected = currentScreen == AppScreen.BLUEPRINT,
            onClick = { onSelect(AppScreen.BLUEPRINT) },
            icon = {
                Icon(
                    imageVector = if (currentScreen == AppScreen.BLUEPRINT) Icons.Rounded.Analytics else Icons.Outlined.Analytics,
                    contentDescription = null
                )
            },
            label = { Text(stringResource(R.string.nav_blueprint)) },
            colors = colors
        )
    }
}
