package com.jeiel85.retropixelracer.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jeiel85.retropixelracer.data.database.GameDatabase
import com.jeiel85.retropixelracer.data.entity.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GameRepositoryTest {

    private lateinit var db: GameDatabase
    private lateinit var repository: GameRepository

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GameDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = GameRepository(db)
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun testInitializeDefaultDataSeedsNewExpertTracks() = runBlocking {
        repository.initializeDefaultData()
        val tracks = repository.trackStates.first()
        
        // Assert that default + new expert tracks are present (6 total)
        assertEquals(6, tracks.size)
        
        val volcanoTrack = tracks.firstOrNull { it.trackId == "track_volcano" }
        val spaceTrack = tracks.firstOrNull { it.trackId == "track_space" }
        
        assertTrue(volcanoTrack != null)
        assertEquals("Magma Inferno", volcanoTrack?.name)
        assertEquals("DESERT", volcanoTrack?.theme)
        assertEquals("EXPERT", volcanoTrack?.difficulty)
        assertEquals(4000, volcanoTrack?.lengthMeters)
        assertFalse(volcanoTrack?.unlocked ?: true)
        
        assertTrue(spaceTrack != null)
        assertEquals("Cosmic Speedway", spaceTrack?.name)
        assertEquals("NEON", spaceTrack?.theme)
        assertEquals("EXPERT", spaceTrack?.difficulty)
        assertEquals(5000, spaceTrack?.lengthMeters)
        assertFalse(spaceTrack?.unlocked ?: true)
    }

    @Test
    fun testBuyUpgradeScaleUpToLevel10() = runBlocking {
        // Initialize profile and give it lots of coins
        repository.initializeDefaultData()
        val profile = repository.getActiveUserProfile()!!
        
        // Purchase engine level up to 10
        // Level 1->2 cost: 250
        // Level 2->3 cost: 500
        // Level 3->4 cost: 750
        // Level 4->5 cost: 1000
        // Level 5->6 cost: 1250
        // Level 6->7 cost: 1500
        // Level 7->8 cost: 1750
        // Level 8->9 cost: 2000
        // Level 9->10 cost: 2250
        // Total cost: 11250.
        repository.saveUserProfile(profile.copy(coins = 20000, engineLevel = 1))
        
        for (i in 1..9) {
            val success = repository.buyUpgrade("ENGINE")
            assertTrue("Should succeed to upgrade from Level $i", success)
        }
        
        val maxedProfile = repository.getActiveUserProfile()!!
        assertEquals(10, maxedProfile.engineLevel)
        
        // Try one more upgrade, should fail as it is capped at level 10
        val cappedSuccess = repository.buyUpgrade("ENGINE")
        assertFalse("Upgrade should fail when already at Level 10", cappedSuccess)
    }

    @Test
    fun concurrentMissionClaimsPayRewardOnce() = runBlocking {
        repository.initializeDefaultData()
        val dao = db.gameDao()
        val mission = dao.getDailyMission("mission_race")!!
        dao.updateDailyMission(mission.copy(progress = mission.target, completed = true))
        val coinsBefore = repository.getActiveUserProfile()!!.coins

        // 보상 버튼을 연달아 누른 것처럼 두 요청이 겹쳐 돈다
        val rewards = (1..2).map { async(Dispatchers.IO) { repository.claimMissionReward("mission_race") } }.awaitAll()

        assertEquals(listOf(0, mission.rewardCoins), rewards.sorted())
        assertEquals(coinsBefore + mission.rewardCoins, repository.getActiveUserProfile()!!.coins)
        assertTrue(dao.getDailyMission("mission_race")!!.claimed)
    }

    @Test
    fun concurrentTrackUnlocksChargeOnce() = runBlocking {
        repository.initializeDefaultData()
        val profile = repository.getActiveUserProfile()!!
        repository.saveUserProfile(profile.copy(coins = 5000))

        val results = (1..2).map { async(Dispatchers.IO) { repository.unlockTrack("track_desert", 1000) } }.awaitAll()

        assertEquals(listOf(false, true), results.sorted())
        assertEquals(4000, repository.getActiveUserProfile()!!.coins)
        assertTrue(db.gameDao().getTrackState("track_desert")!!.unlocked)
    }

    @Test
    fun concurrentCoinGrantsAreNotLost() = runBlocking {
        repository.initializeDefaultData()
        val coinsBefore = repository.getActiveUserProfile()!!.coins

        (1..20).map { async(Dispatchers.IO) { repository.addCoins(10) } }.awaitAll()

        assertEquals(coinsBefore + 200, repository.getActiveUserProfile()!!.coins)
    }
}
