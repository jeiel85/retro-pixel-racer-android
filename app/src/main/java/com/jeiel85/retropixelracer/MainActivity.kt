package com.jeiel85.retropixelracer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModelProvider
import com.jeiel85.retropixelracer.ui.screens.*
import com.jeiel85.retropixelracer.game.RaceRules
import com.jeiel85.retropixelracer.ui.game.GameEngineScreen
import com.jeiel85.retropixelracer.ui.theme.MyApplicationTheme
import com.jeiel85.retropixelracer.ui.viewmodel.GameViewModel
import com.jeiel85.retropixelracer.ui.viewmodel.GameViewModel.GameState

class MainActivity : ComponentActivity() {
    private lateinit var gameViewModel: GameViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        gameViewModel = ViewModelProvider(this)[GameViewModel::class.java]

        setContent {
            MyApplicationTheme {
                val activeState by gameViewModel.gameState.collectAsState()
                val profile = gameViewModel.userProfile.collectAsState().value

                // 솔로/대전 여부와 상대 이름은 ViewModel에 둔다(액티비티가 다시 만들어져도 대전이 솔로로 바뀌지 않게).
                val raceSetup by gameViewModel.raceSetup.collectAsState()

                // 메뉴의 하위 화면에서 뒤로 가기는 앱 종료가 아니라 메인 메뉴로. 레이스 화면은 자체 처리(일시정지).
                BackHandler(enabled = activeState != GameState.MAIN_MENU && activeState != GameState.RACING) {
                    if (activeState == GameState.LOBBY) gameViewModel.cancelMatchmaking()
                    gameViewModel.setGameState(GameState.MAIN_MENU)
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    // Animated Crossfade creates high-fidelity premium screen transitions (< 300ms)
                    Crossfade(
                        targetState = activeState,
                        modifier = Modifier.fillMaxSize()
                    ) { targetState ->
                        when (targetState) {
                            GameState.MAIN_MENU -> {
                                MainMenuScreen(
                                    viewModel = gameViewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            GameState.GARAGE -> {
                                GarageScreen(
                                    viewModel = gameViewModel,
                                    onBack = { gameViewModel.setGameState(GameState.MAIN_MENU) }
                                )
                            }
                            GameState.TRACK_SELECTION -> {
                                TrackSelectionScreen(
                                    viewModel = gameViewModel,
                                    onBack = { gameViewModel.setGameState(GameState.MAIN_MENU) },
                                    onTrackSelected = {
                                        gameViewModel.startRace(isMultiplayer = false, opponents = emptyList())
                                    }
                                )
                            }
                            GameState.DAILY_MISSIONS -> {
                                DailyMissionsScreen(
                                    viewModel = gameViewModel,
                                    onBack = { gameViewModel.setGameState(GameState.MAIN_MENU) }
                                )
                            }
                            GameState.LEADERBOARD -> {
                                LeaderboardScreen(
                                    viewModel = gameViewModel,
                                    onBack = { gameViewModel.setGameState(GameState.MAIN_MENU) }
                                )
                            }
                            GameState.LOBBY -> {
                                if (profile != null) {
                                    MultiplayerLobbyScreen(
                                        viewModel = gameViewModel,
                                        profile = profile,
                                        onBack = { gameViewModel.setGameState(GameState.MAIN_MENU) },
                                        onMatchReady = { opponents ->
                                            gameViewModel.startRace(isMultiplayer = true, opponents = opponents)
                                        }
                                    )
                                }
                            }
                            GameState.SETTINGS -> {
                                SettingsScreen(
                                    viewModel = gameViewModel,
                                    onBack = { gameViewModel.setGameState(GameState.MAIN_MENU) }
                                )
                            }
                            GameState.RACING -> {
                                if (profile != null) {
                                    val selectedTrackId = gameViewModel.selectedTrackId.collectAsState().value
                                    val tracks = gameViewModel.trackStates.collectAsState().value
                                    // 잠긴 트랙이 골라져 있으면 기본 트랙으로(대전은 트랙 선택 화면을 거치지 않는다)
                                    val selectedTrack = RaceRules.resolveRaceTrackId(selectedTrackId, tracks)
                                    GameEngineScreen(
                                        viewModel = gameViewModel,
                                        profile = profile,
                                        trackId = selectedTrack,
                                        isMultiplayer = raceSetup.isMultiplayer,
                                        opponents = raceSetup.opponents,
                                        onBack = { gameViewModel.setGameState(GameState.MAIN_MENU) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::gameViewModel.isInitialized) {
            // 레이스가 아닌 모든 화면에서 BGM을 다시 튼다(차고·설정에서 앱을 다녀와도 조용해지지 않게).
            gameViewModel.resumeMenuBgm()
            // 앱을 켜 둔 채 날짜가 바뀌었으면 일일 미션을 새로 깐다.
            gameViewModel.refreshDailyMissionsIfNewDay()
        }
    }

    override fun onPause() {
        super.onPause()
        // Cut audio threads to avoid battery drain
        if (::gameViewModel.isInitialized) {
            gameViewModel.soundManager.stopBgm()
        }
    }
}
