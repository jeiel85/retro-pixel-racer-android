package com.jeiel85.retropixelracer.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jeiel85.retropixelracer.data.database.GameDatabase
import com.jeiel85.retropixelracer.data.entity.UserProfile
import com.jeiel85.retropixelracer.data.entity.DailyMission
import com.jeiel85.retropixelracer.data.entity.TrackState
import com.jeiel85.retropixelracer.data.entity.LeaderboardEntry
import com.jeiel85.retropixelracer.data.repository.GameRepository
import com.jeiel85.retropixelracer.sound.RetroSoundManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: GameRepository
    val soundManager = RetroSoundManager()

    // Database Observables
    val userProfile: StateFlow<UserProfile?>
    val trackStates: StateFlow<List<TrackState>>
    val dailyMissions: StateFlow<List<DailyMission>>

    // Selected track for leaderboard or racing
    private val _selectedTrackId = MutableStateFlow<String?>("track_forest")
    val selectedTrackId = _selectedTrackId.asStateFlow()

    // 리더보드 화면에서 보고 있는 트랙. 레이스용 선택(_selectedTrackId)과 따로 둔다:
    // 리더보드에서 잠긴 트랙의 기록을 봐도 다음 레이스 트랙이 바뀌지 않는다.
    private val _leaderboardTrackId = MutableStateFlow<String?>("track_forest")
    val leaderboardTrackId = _leaderboardTrackId.asStateFlow()

    // Dynamic Leaderboard list for the track shown on the leaderboard screen
    val currentLeaderboard: StateFlow<List<LeaderboardEntry>>

    /** 지금(또는 마지막으로) 시작한 레이스의 종류. 화면 회전 등으로 액티비티가 다시 만들어져도 유지된다. */
    data class RaceSetup(val isMultiplayer: Boolean, val opponents: List<String>)

    private val _raceSetup = MutableStateFlow(RaceSetup(isMultiplayer = false, opponents = emptyList()))
    val raceSetup = _raceSetup.asStateFlow()

    // 첫 레이스 전에 조작 안내를 한 번 보여 주기 위한 표시(기기에 저장)
    private val prefs = application.getSharedPreferences("retro_racer_prefs", Context.MODE_PRIVATE)
    private val _howToPlaySeen = MutableStateFlow(prefs.getBoolean(KEY_HOW_TO_PLAY_SEEN, false))
    val howToPlaySeen = _howToPlaySeen.asStateFlow()

    // Active Screen Route/State
    private val _gameState = MutableStateFlow(GameState.MAIN_MENU)
    val gameState = _gameState.asStateFlow()

    // Selected car color/style index (0: Red, 1: Blue, 2: Yellow, 3: Green)
    private val _carIndex = MutableStateFlow(0)
    val carIndex = _carIndex.asStateFlow()

    // Multiplayer Matchmaking State
    private val _lobbyState = MutableStateFlow<LobbyState>(LobbyState.Idle)
    val lobbyState = _lobbyState.asStateFlow()

    enum class GameState {
        MAIN_MENU,
        GARAGE,
        TRACK_SELECTION,
        DAILY_MISSIONS,
        LEADERBOARD,
        LOBBY,
        RACING,
        SETTINGS
    }

    sealed interface LobbyState {
        object Idle : LobbyState
        object Searching : LobbyState
        data class Found(val opponents: List<String>) : LobbyState
        data class Ready(val opponents: List<String>) : LobbyState
    }

    private var matchmakingJob: Job? = null

    init {
        val database = GameDatabase.getDatabase(application)
        repository = GameRepository(database)

        userProfile = repository.userProfile.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

        trackStates = repository.trackStates.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        dailyMissions = repository.dailyMissions.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        @Suppress("OPT_IN_USAGE")
        currentLeaderboard = _leaderboardTrackId.flatMapLatest { trackId ->
            if (trackId != null) {
                repository.getLeaderboardEntries(trackId)
            } else {
                flowOf(emptyList())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Initialize and clean up profile/settings on startup
        viewModelScope.launch {
            repository.initializeDefaultData()
            refreshDailyMissions()
            
            // Sync initial sound preferences
            userProfile.collect { profile ->
                if (profile != null) {
                    soundManager.setMute(!profile.soundEnabled)
                    _carIndex.value = profile.selectedCarIndex
                }
            }
        }
    }

    fun selectTrack(trackId: String) {
        _selectedTrackId.value = trackId
    }

    fun selectLeaderboardTrack(trackId: String) {
        _leaderboardTrackId.value = trackId
    }

    fun setGameState(state: GameState) {
        _gameState.value = state
        if (state == GameState.RACING) {
            soundManager.stopBgm() // Stops menu BGM when racing (racing uses active audio engine sound effects!)
        } else {
            // 메뉴 화면은 모두 같은 BGM. 이미 나오고 있으면 startBgm은 아무것도 하지 않는다.
            soundManager.startBgm()
        }
        if (state == GameState.MAIN_MENU || state == GameState.DAILY_MISSIONS) {
            refreshDailyMissionsIfNewDay()
        }
    }

    /** 앱으로 돌아왔을 때: 레이스 화면이 아니면 BGM을 다시 튼다(음소거면 startBgm이 무시한다). */
    fun resumeMenuBgm() {
        if (_gameState.value != GameState.RACING) {
            soundManager.startBgm()
        }
    }

    fun startRace(isMultiplayer: Boolean, opponents: List<String>) {
        _raceSetup.value = RaceSetup(isMultiplayer, opponents)
        if (isMultiplayer) {
            _lobbyState.value = LobbyState.Idle
        }
        setGameState(GameState.RACING)
    }

    fun markHowToPlaySeen() {
        if (_howToPlaySeen.value) return
        _howToPlaySeen.value = true
        prefs.edit().putBoolean(KEY_HOW_TO_PLAY_SEEN, true).apply()
    }

    /**
     * 날짜가 바뀌었으면 일일 미션을 새로 깐다. 앱을 켜 둔 채 자정을 넘겨도 갱신되도록
     * 앱 복귀·메뉴·미션 화면 진입·레이스 종료 때마다 부른다.
     */
    fun refreshDailyMissionsIfNewDay() {
        viewModelScope.launch { refreshDailyMissions() }
    }

    private suspend fun refreshDailyMissions() {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val todayStr = format.format(Date())
        repository.resetDailyMissionsIfNewDay(todayStr)
    }

    // --- Garage / Upgrades Actions ---
    fun upgradeEngine() {
        viewModelScope.launch {
            val success = repository.buyUpgrade("ENGINE")
            if (success) {
                soundManager.playUpgradeSfx()
            }
        }
    }

    fun upgradeHandling() {
        viewModelScope.launch {
            val success = repository.buyUpgrade("HANDLING")
            if (success) {
                soundManager.playUpgradeSfx()
            }
        }
    }

    fun upgradeSpeed() {
        viewModelScope.launch {
            val success = repository.buyUpgrade("SPEED")
            if (success) {
                soundManager.playUpgradeSfx()
            }
        }
    }

    fun selectCar(index: Int) {
        _carIndex.value = index
        viewModelScope.launch {
            val profile = repository.getActiveUserProfile()
            if (profile != null) {
                repository.saveUserProfile(profile.copy(selectedCarIndex = index))
            }
        }
    }

    // --- Track Selection ---
    fun unlockTrack(trackId: String, cost: Int) {
        viewModelScope.launch {
            val success = repository.unlockTrack(trackId, cost)
            if (success) {
                soundManager.playUpgradeSfx()
            }
        }
    }

    // --- Daily Missions Actions ---
    fun claimMissionReward(missionId: String) {
        viewModelScope.launch {
            val reward = repository.claimMissionReward(missionId)
            if (reward > 0) {
                soundManager.playCoinSfx()
            }
        }
    }

    // --- Settings Actions ---
    fun toggleSound(enabled: Boolean) {
        viewModelScope.launch {
            val profile = repository.getActiveUserProfile()
            if (profile != null) {
                val updated = profile.copy(soundEnabled = enabled)
                repository.saveUserProfile(updated)
                soundManager.setMute(!enabled)
                if (enabled) {
                    soundManager.startBgm()
                } else {
                    soundManager.stopBgm()
                }
            }
        }
    }

    fun updateGraphicsSettings(fps: Int, screenShake: Boolean, particles: Float) {
        viewModelScope.launch {
            val profile = repository.getActiveUserProfile()
            if (profile != null) {
                val updated = profile.copy(
                    targetFps = fps,
                    screenShakeEnabled = screenShake,
                    particlesDensity = particles
                )
                repository.saveUserProfile(updated)
            }
        }
    }

    // --- Simulated Multiplayer Matchmaking Lobby ---
    fun startMultiplayerMatchmaking() {
        matchmakingJob?.cancel()
        _lobbyState.value = LobbyState.Searching
        matchmakingJob = viewModelScope.launch {
            soundManager.playCountDownBeep(false)
            // Simulated delay for network matching
            kotlinx.coroutines.delay(2000)
            
            val potentialOpponents = listOf("NeonRacer_X", "RetroSpeedy", "ViperApex", "GamerDrift", "ChronoTurbo")
            // 레이스에 나오는 상대는 한 명이다.
            val selectedOpponentRandom = potentialOpponents.shuffled().take(1)
            
            _lobbyState.value = LobbyState.Found(selectedOpponentRandom)
            soundManager.playCountDownBeep(false)
            
            kotlinx.coroutines.delay(1500)
            _lobbyState.value = LobbyState.Ready(selectedOpponentRandom)
            soundManager.playCountDownBeep(true)
        }
    }

    fun cancelMatchmaking() {
        matchmakingJob?.cancel()
        matchmakingJob = null
        _lobbyState.value = LobbyState.Idle
    }

    override fun onCleared() {
        soundManager.release()
        super.onCleared()
    }

    // --- Race Event Reporting ---
    fun finalizeRace(trackId: String, finalTimeMillis: Long, earnedCoins: Int, maxSpeedKmph: Int, isMultiplayerMode: Boolean, hasWonDuel: Boolean = false) {
        viewModelScope.launch {
            // 자정을 넘겨 끝난 레이스는 새 날짜의 미션에 반영한다.
            refreshDailyMissions()
            // Save race score & time
            val profile = userProfile.value ?: UserProfile()
            val carPrefix = when (profile.selectedCarIndex) {
                0 -> "Classic Red"
                1 -> "Vortex Blue"
                2 -> "Bumble Yellow"
                else -> "Cyber Green"
            }
            repository.saveRaceTime(trackId, finalTimeMillis, carPrefix)

            // Grant earned coins + bonus if won matchmaking
            repository.addCoins(earnedCoins)
            if (isMultiplayerMode && hasWonDuel) {
                // 150 coins winner bonus (주운 코인이 아니므로 코인 미션에는 세지 않는다)
                repository.addCoins(150, countsForCoinMission = false)
            }

            // Submit max speed checks to missions
            repository.checkMaxSpeedReached(maxSpeedKmph)
        }
    }

    private companion object {
        const val KEY_HOW_TO_PLAY_SEEN = "how_to_play_seen"
    }
}
