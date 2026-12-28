package com.jeiel85.retropixelracer.view

import com.jeiel85.retropixelracer.core.Gear
import com.jeiel85.retropixelracer.core.Part
import com.jeiel85.retropixelracer.core.Shape

/** Everything the game says, in Korean and English. Names, numbers and what can be done, nothing else. (tools/letters.py reads this file: only letters found here are in the fonts.) */
object Words {
    var korean = true
    private fun t(k: String, e: String) = if (korean) k else e

    private val ROUNDS = listOf("해안도로" to "COAST ROAD", "황금 들판" to "GOLDEN FIELDS", "단풍 고개" to "MAPLE PASS", "밤의 도심" to "NIGHT CITY", "소금밭" to "SALT FLATS", "눈 고원" to "SNOW PLATEAU", "항구 굽이" to "HARBOUR BENDS", "비 오는 들" to "RAIN FIELDS", "한밤 고개" to "MIDNIGHT PASS", "마지막 시가지" to "THE LAST CITY")
    private val LEAGUES = listOf("동네" to "LOCAL", "지역" to "REGIONAL", "전국" to "NATIONAL", "대륙" to "CONTINENTAL", "세계" to "WORLD")
    fun round(r: Int) = ROUNDS[r % ROUNDS.size].let { t(it.first, it.second) }
    fun league(r: Int) = LEAGUES[r / ROUNDS.size].let { t("${it.first} 리그", "${it.second} LEAGUE") }
    fun number(r: Int) = t("${r % ROUNDS.size + 1}라운드", "ROUND ${r % ROUNDS.size + 1}")

    fun name(p: Part) = when (p) {
        Part.INTAKE -> t("흡기구", "INTAKE"); Part.TURBO -> t("터보", "TURBO"); Part.TIRES -> t("타이어", "TIRES"); Part.BUMPER -> t("용수철", "SPRING"); Part.PLATE -> t("철판", "PLATE"); Part.BLAST -> t("폭풍", "BLAST"); Part.DOMINO -> t("도미노", "DOMINO")
        Part.PLOW -> t("삽날", "PLOW"); Part.MAGNET -> t("자석", "MAGNET"); Part.CLOCK -> t("초시계", "CLOCK"); Part.PRIZE -> t("상금", "PRIZE"); Part.EMBER -> t("잔불", "EMBER"); Part.KERB -> t("연석", "KERB"); Part.BRUSH -> t("스치기", "BRUSH")
    }
    fun effect(p: Part) = when (p) {
        Part.INTAKE -> t("더 멀리서 바람을 모음", "Tow from further back"); Part.TURBO -> t("불꽃이 더 빠르고 길다", "Faster, longer heat"); Part.TIRES -> t("차선을 더 빨리 바꿈", "Quicker lane changes"); Part.BUMPER -> t("구간마다 충돌 한 번 무효", "One free crash per sector")
        Part.PLATE -> t("차체 +1, 두 칸 수리", "Body +1, repairs 2"); Part.BLAST -> t("튀어나갈 때 옆 차를 날림", "Launches blow cars away"); Part.DOMINO -> t("날아간 차가 더 많이 침", "Flying cars hit more"); Part.PLOW -> t("불꽃일 때 트럭도 날림", "Heat throws trucks too")
        Part.MAGNET -> t("비껴 붙어도 바람이 모임", "Tow from a lane's edge"); Part.CLOCK -> t("구간마다 2.5초 추가", "+2.5 s every sector"); Part.PRIZE -> t("코인 40% 더", "40% more coins"); Part.EMBER -> t("날릴 때마다 불꽃이 길어짐", "Every hit feeds the heat")
        Part.KERB -> t("길 끝을 밟으면 바람이 모임", "Kerbs charge the tow"); Part.BRUSH -> t("스쳐 지나면 바람이 모임", "Near misses charge")
    }
    fun name(g: Gear) = when (g) { Gear.ENGINE -> t("엔진", "ENGINE"); Gear.INTAKE -> t("흡기", "INTAKE"); Gear.TIRES -> t("타이어", "TIRES"); Gear.TURBO -> t("터보", "TURBO") }
    fun effect(g: Gear) = when (g) { Gear.ENGINE -> t("최고 속도", "Top speed"); Gear.INTAKE -> t("바람 모으기", "Tow charge"); Gear.TIRES -> t("차선 바꾸기", "Lane change"); Gear.TURBO -> t("불꽃 속도", "Heat speed") }
    fun name(s: Shape) = when (s) { Shape.HATCH -> t("깡통", "TIN CAN"); Shape.PICKUP -> t("짐꾼", "PACKER"); Shape.RALLY -> t("흙먼지", "DUSTER"); Shape.COUPE -> t("제비", "SWALLOW"); Shape.VAN -> t("통통이", "CHUBBY"); Shape.MUSCLE -> t("황소", "BULL"); Shape.WEDGE -> t("쐐기", "WEDGE"); Shape.TRUCK -> t("덤프", "DUMPER"); else -> "" }
    fun effect(s: Shape) = when (s) {
        Shape.HATCH -> t("특기 없음", "Nothing special"); Shape.PICKUP -> t("차체 +1", "Body +1"); Shape.RALLY -> t("연석에서 바람을 모음", "Kerbs charge the tow"); Shape.COUPE -> t("바람이 18% 빨리 모임", "Charges 18% faster"); Shape.VAN -> t("코인 50% 더, 차체 +1", "50% more coins, body +1")
        Shape.MUSCLE -> t("불꽃이 세고 길다", "Stronger, longer heat"); Shape.WEDGE -> t("가장 빠름, 차체 -1", "The fastest, body -1"); Shape.TRUCK -> t("트럭도 날림, 차체 +2", "Throws trucks, body +2"); else -> ""
    }

    // On the road.
    val go get() = t("출발", "GO"); val now get() = t("지금!", "NOW!"); val hold get() = t("누르고 있으면 달립니다", "Hold to drive"); val drag get() = t("밀면 방향이 바뀝니다", "Drag to steer"); val behind get() = t("앞차 뒤에 붙으면 바람이 모입니다", "Tuck in behind a car"); val pull get() = t("부딪히기 전에 옆으로!", "Pull out before you hit!"); val lift get() = t("손을 떼면 느려집니다", "Let go to slow down")
    fun cut(n: Int) = t("${n}위 안으로", "TOP $n"); val finish get() = t("끝까지", "TO THE END"); fun cars(n: Int) = t("${n}대", "$n CARS"); val perfect get() = t("딱!", "PERFECT"); val wreck get() = t("사고", "WRECKED"); val place get() = t("위", "")
    // Between the parts.
    val choose get() = t("부품 하나", "PICK A PART"); val again get() = t("다시 뽑기", "REROLL"); val skip get() = t("그냥 가기", "SKIP")
    // The end.
    val won get() = t("우승", "WINNER"); val podium get() = t("시상대", "PODIUM"); val through get() = t("완주", "FINISHED"); val out get() = t("탈락", "CUT"); val goOn get() = t("이어 달리기", "CONTINUE"); val end get() = t("끝내기", "END RACE"); val thrown get() = t("날린 차", "CARS THROWN"); val longest get() = t("최고 연쇄", "BEST CHAIN"); val best get() = t("최고", "BEST"); val record get() = t("새 기록", "NEW BEST")
    val twice get() = t("코인 두 배", "DOUBLE COINS"); val retry get() = t("다시", "RETRY"); val next get() = t("다음 라운드", "NEXT ROUND"); val home get() = t("처음으로", "HOME"); fun need(n: Int) = t("${n}위 안에 들면 다음 라운드", "TOP $n OPENS THE NEXT ROUND")
    // Elsewhere.
    val start get() = t("눌러서 출발", "TAP TO START"); val garage get() = t("차고", "GARAGE"); val daily get() = t("오늘의 경주", "DAILY RACE"); val settings get() = t("설정", "SETTINGS"); val pause get() = t("멈춤", "PAUSED"); val resume get() = t("계속", "RESUME"); val quit get() = t("그만하기", "QUIT RACE"); val use get() = t("타기", "DRIVE"); val used get() = t("타는 중", "IN USE"); val most get() = t("최대", "MAX"); val locked get() = t("잠김", "LOCKED"); val today get() = t("오늘", "TODAY"); val lent get() = t("빌린 차", "LOAN CAR")
    val sound get() = t("소리", "SOUND"); val music get() = t("음악", "MUSIC"); val shake get() = t("진동", "VIBRATION"); val on get() = t("켬", "ON"); val off get() = t("끔", "OFF"); val noAds get() = t("광고 없애기", "REMOVE ADS"); val bought get() = t("광고 없음", "NO ADS"); val restore get() = t("구매 복원", "RESTORE PURCHASE"); val privacy get() = t("개인정보처리방침", "PRIVACY POLICY"); val consent get() = t("광고 동의 바꾸기", "AD CONSENT"); val credits get() = t("만든 사람들", "CREDITS"); val wipe get() = t("기록 지우기", "ERASE PROGRESS"); val sure get() = t("코인과 차와 기록을 모두 지웁니다", "Coins, cars and records will be gone"); val yes get() = t("지우기", "ERASE"); val no get() = t("그만두기", "CANCEL"); val close get() = t("닫기", "CLOSE"); val old get() = t("옛 게임의 코인", "COINS FROM THE OLD GAME"); val wait get() = t("광고를 불러오는 중", "AD IS LOADING")
    val makers get() = listOf(t("만든 곳", "MADE BY") to "EL Studio", t("글꼴", "FONTS") to t("갈무리 · 이민서", "Galmuri · Lee Minseo"), "" to t("검은고딕 · 제스타입", "Black Han Sans · Zess Type"), "" to "SIL Open Font License 1.1", t("엔진", "ENGINE") to "libGDX · Apache 2.0")
    fun seconds(s: String) = t("${s}초", "$s s")
}
