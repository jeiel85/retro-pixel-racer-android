package com.jeiel85.retropixelracer.game

import com.jeiel85.retropixelracer.data.entity.TrackState

object RaceRules {
    const val DEFAULT_TRACK_ID = "track_forest"

    /**
     * 레이스에 쓸 트랙. 고른 트랙이 없거나 아직 잠겨 있으면 처음부터 열려 있는 기본 트랙으로 돌린다
     * (대전은 트랙 고르는 화면을 거치지 않으므로 여기서 한 번 더 확인한다).
     */
    fun resolveRaceTrackId(selectedTrackId: String?, tracks: List<TrackState>): String {
        val selected = tracks.firstOrNull { it.trackId == selectedTrackId }
        return if (selected != null && selected.unlocked) selected.trackId else DEFAULT_TRACK_ID
    }
}
