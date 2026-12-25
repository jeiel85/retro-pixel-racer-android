package com.jeiel85.retropixelracer.data.repository

import androidx.room.withTransaction
import com.jeiel85.retropixelracer.data.database.GameDatabase
import com.jeiel85.retropixelracer.data.entity.UserProfile
import com.jeiel85.retropixelracer.data.entity.DailyMission
import com.jeiel85.retropixelracer.data.entity.TrackState
import com.jeiel85.retropixelracer.data.entity.LeaderboardEntry
import com.jeiel85.retropixelracer.game.BotRecords
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

/**
 * 코인·업그레이드·트랙 잠금 해제·미션 보상처럼 프로필을 읽고 고쳐 쓰는 작업은 모두 [GameDatabase.withTransaction] 안에서 한다.
 * 버튼을 연달아 누르면 viewModelScope에서 코루틴이 여러 개 겹쳐 도는데, 트랜잭션이 없으면 둘 다 옛 값을 읽어
 * 보상이 두 번 지급되거나(미션 보상), 코인이 두 번 빠지거나(트랙 잠금 해제), 다른 쪽이 쓴 코인을 덮어써 잃는다.
 */
class GameRepository(private val database: GameDatabase) {

    private val gameDao = database.gameDao()

    val userProfile: Flow<UserProfile?> = gameDao.getUserProfileFlow()
    val trackStates: Flow<List<TrackState>> = gameDao.getTrackStatesFlow()
    val dailyMissions: Flow<List<DailyMission>> = gameDao.getDailyMissionsFlow()

    fun getLeaderboardEntries(trackId: String): Flow<List<LeaderboardEntry>> =
        gameDao.getLeaderboardEntriesFlow(trackId)

    suspend fun getActiveUserProfile(): UserProfile? = gameDao.getUserProfile()

    suspend fun initializeDefaultData() {
        // 1. Initialize empty UserProfile if null
        val profile = gameDao.getUserProfile()
        if (profile == null) {
            gameDao.insertUserProfile(UserProfile())
        }

        // 2. Initialize Track States
        val existingTracks = gameDao.getTrackStatesFlow().firstOrNull()
        if (existingTracks.isNullOrEmpty()) {
            val defaultTracks = listOf(
                TrackState("track_forest", "Green Valley", "FOREST", "EASY", 1200, unlocked = true),
                TrackState("track_desert", "Dusty Ruins", "DESERT", "NORMAL", 1800, unlocked = false),
                TrackState("track_neon", "Pixel Neon Grid", "NEON", "HARD", 2400, unlocked = false),
                TrackState("track_snow", "Chilling Glacier", "SNOW", "HARD", 3000, unlocked = false),
                TrackState("track_volcano", "Magma Inferno", "DESERT", "EXPERT", 4000, unlocked = false),
                TrackState("track_space", "Cosmic Speedway", "NEON", "EXPERT", 5000, unlocked = false)
            )
            gameDao.insertTrackStates(defaultTracks)
        }

        // 봇 기록은 처음 설치할 때뿐 아니라 매번 맞춘다(예전 버전이 넣은 느린 봇 기록을 가진 설치본도 고쳐진다).
        syncBotLeaderboard()

        // 3. Initialize Daily Missions
        val existingMissions = gameDao.getDailyMissionsFlow().firstOrNull()
        if (existingMissions.isNullOrEmpty()) {
            val defaultMissions = listOf(
                DailyMission("mission_race", "Complete 2 Races", "RACE", 0, 2, 150),
                DailyMission("mission_coin", "Collect 300 Coins Total", "COIN", 0, 300, 200),
                DailyMission("mission_upgrade", "Perform 1 Car Upgrade", "UPGRADE", 0, 1, 250),
                DailyMission("mission_speed", "Reach Max Speed 180 km/h", "SPEED", 0, 180, 200)
            )
            gameDao.insertDailyMissions(defaultMissions)
        }
    }

    /**
     * 트랙마다 봇 기록이 [BotRecords]가 계산한 값과 같은지 보고, 다르면 봇 기록만 바꾼다. 플레이어 기록은 건드리지 않는다.
     */
    private suspend fun syncBotLeaderboard() {
        val tracks = gameDao.getTrackStatesFlow().firstOrNull().orEmpty()
        database.withTransaction { replaceStaleBotEntries(tracks) }
    }

    private suspend fun replaceStaleBotEntries(tracks: List<TrackState>) {
        for (track in tracks) {
            val expected = BotRecords.forTrack(track.lengthMeters)
            val current = gameDao.getBotEntriesForTrack(track.trackId)
                .map { BotRecords.BotRecord(it.playerName, it.carName, it.timeMillis) }
            if (current.sortedBy { it.timeMillis } == expected.sortedBy { it.timeMillis }) continue

            gameDao.deleteBotEntriesForTrack(track.trackId)
            for (bot in expected) {
                gameDao.insertLeaderboardEntry(
                    LeaderboardEntry(
                        trackId = track.trackId,
                        playerName = bot.playerName,
                        carName = bot.carName,
                        timeMillis = bot.timeMillis,
                        isUser = false
                    )
                )
            }
        }
    }

    suspend fun saveUserProfile(profile: UserProfile) {
        gameDao.insertUserProfile(profile)
    }

    /**
     * @param countsForCoinMission 레이스에서 주운 코인만 "코인 모으기" 미션에 센다. 미션 보상·대전 승리 보너스는 세지 않는다.
     */
    suspend fun addCoins(amount: Int, countsForCoinMission: Boolean = true): Unit = database.withTransaction {
        val profile = gameDao.getUserProfile() ?: UserProfile()
        val updated = profile.copy(coins = profile.coins + amount)
        gameDao.insertUserProfile(updated)
        if (countsForCoinMission) {
            incrementMissionProgress("mission_coin", amount)
        }
    }

    suspend fun buyUpgrade(type: String): Boolean = database.withTransaction {
        val profile = gameDao.getUserProfile() ?: return@withTransaction false
        
        val level = when (type) {
            "ENGINE" -> profile.engineLevel
            "HANDLING" -> profile.handlingLevel
            "SPEED" -> profile.speedLevel
            else -> return@withTransaction false
        }
        
        if (level >= 10) return@withTransaction false // Max level 10
        
        val cost = level * 250 // Level 1->2 costs 250, 2->3 costs 500, etc. Level 9->10 costs 2250.
        if (profile.coins >= cost) {
            val updatedProfile = when (type) {
                "ENGINE" -> profile.copy(coins = profile.coins - cost, engineLevel = level + 1)
                "HANDLING" -> profile.copy(coins = profile.coins - cost, handlingLevel = level + 1)
                "SPEED" -> profile.copy(coins = profile.coins - cost, speedLevel = level + 1)
                else -> profile
            }
            gameDao.insertUserProfile(updatedProfile)
            incrementMissionProgress("mission_upgrade", 1)
            return@withTransaction true
        }
        false
    }

    suspend fun unlockTrack(trackId: String, cost: Int): Boolean = database.withTransaction {
        val profile = gameDao.getUserProfile() ?: return@withTransaction false
        if (profile.coins >= cost) {
            val track = gameDao.getTrackState(trackId)
            if (track != null && !track.unlocked) {
                // Deduct coins
                gameDao.insertUserProfile(profile.copy(coins = profile.coins - cost))
                // Unlock track
                gameDao.updateTrackState(track.copy(unlocked = true))
                return@withTransaction true
            }
        }
        false
    }

    suspend fun saveRaceTime(trackId: String, timeMillis: Long, carName: String): Unit = database.withTransaction {
        // Save to leaderboard as user
        gameDao.insertLeaderboardEntry(
            LeaderboardEntry(
                trackId = trackId,
                playerName = "You (Driver)",
                carName = carName,
                timeMillis = timeMillis,
                isUser = true
            )
        )

        // Check if this is the best time for the track and update TrackState
        val track = gameDao.getTrackState(trackId)
        if (track != null) {
            if (track.bestTimeMillis == 0L || timeMillis < track.bestTimeMillis) {
                gameDao.updateTrackState(track.copy(bestTimeMillis = timeMillis))
            }
        }

        // Increment race missions
        incrementMissionProgress("mission_race", 1)
    }

    suspend fun checkMaxSpeedReached(speedKmph: Int): Unit = database.withTransaction {
        val mission = gameDao.getDailyMission("mission_speed") ?: return@withTransaction
        if (!mission.completed && speedKmph >= mission.target) {
            val updated = mission.copy(
                progress = speedKmph.coerceAtMost(mission.target),
                completed = true
            )
            gameDao.updateDailyMission(updated)
        }
    }

    private suspend fun incrementMissionProgress(missionId: String, amount: Int) {
        val mission = gameDao.getDailyMission(missionId) ?: return
        if (mission.completed) return

        val newProgress = (mission.progress + amount).coerceAtMost(mission.target)
        val completed = newProgress >= mission.target
        val updated = mission.copy(
            progress = newProgress,
            completed = completed
        )
        gameDao.updateDailyMission(updated)
    }

    suspend fun claimMissionReward(missionId: String): Int = database.withTransaction {
        val mission = gameDao.getDailyMission(missionId) ?: return@withTransaction 0
        if (mission.completed && !mission.claimed) {
            // Give reward coins
            addCoins(mission.rewardCoins, countsForCoinMission = false)
            // Mark claimed
            gameDao.updateDailyMission(mission.copy(claimed = true))
            return@withTransaction mission.rewardCoins
        }
        0
    }

    suspend fun resetDailyMissionsIfNewDay(currentDateStr: String): Unit = database.withTransaction {
        val profile = gameDao.getUserProfile() ?: return@withTransaction
        if (profile.lastClaimedDate != currentDateStr) {
            // It's a new day! Reset daily missions
            val defaultMissions = listOf(
                DailyMission("mission_race", "Complete 2 Races", "RACE", 0, 2, 150),
                DailyMission("mission_coin", "Collect 300 Coins Total", "COIN", 0, 300, 200),
                DailyMission("mission_upgrade", "Perform 1 Car Upgrade", "UPGRADE", 0, 1, 250),
                DailyMission("mission_speed", "Reach Max Speed 180 km/h", "SPEED", 0, 180, 200)
            )
            gameDao.insertDailyMissions(defaultMissions)
            
            // Save state date
            gameDao.insertUserProfile(profile.copy(lastClaimedDate = currentDateStr))
        }
    }
}
