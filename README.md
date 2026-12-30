# Retro Pixel Racer — 꼴찌에서 1위까지, 백 대가 달리는 픽셀 레이싱

백 대가 달리는 국도에 맨 꼴찌로 들어가, 앞차 꽁무니에서 바람을 모았다가 튀어나가며 1위까지 올라가는 픽셀 레이싱입니다. 한 판은 1분 반 안팎입니다.

- 패키지: `com.jeiel85.retropixelracer`(디버그는 `.debug`). Google Play 비공개 테스트에 올립니다. GitHub에는 소스만 있고 APK는 내지 않습니다.
- 1.5까지는 Compose로 그린 네온 풍 2D 레이싱이었습니다. 2.0.0에서 규칙·그림·소리·엔진을 모두 새로 만들었습니다([docs/DECISIONS.md](docs/DECISIONS.md)). 1.5의 코인은 한 번 이어받습니다.
- 이 저장소는 개발 과정을 보여 주려고 공개한 것이며 오픈소스가 아닙니다([LICENSE](LICENSE)).

**[소개 페이지](https://jeiel85.github.io/retro-pixel-racer-android/)** · [개인정보처리방침](https://jeiel85.github.io/retro-pixel-racer-android/privacy.html)

![화면](docs/screens.png)

## 놀이

- **누르면 달리고, 끌면 옆으로** 갑니다. 떼면 속도가 줄어 앞차와의 거리를 맞출 수 있습니다.
- **앞차 뒤에 붙으면 바람이 모입니다.** 가까울수록 빨리 찹니다. 부딪히기 직전에 옆으로 빠지면 불꽃을 달고 튀어나갑니다. 아슬아슬할수록 오래갑니다.
- **불꽃이 붙은 동안 받은 차는 날아가고, 날아간 차가 다른 차를 또 받습니다.** 한 줄로 이어지면 코인이 곱절로 붙습니다. 트럭은 벽입니다.
- **순위 컷**: 18초마다 정해진 순위 안에 들어야 합니다. 들면 부품 셋 가운데 하나를 고르고, 못 들면 탈락입니다. 1위가 되는 순간 그 자리에서 이깁니다.
- 떨어지거나 차가 부서지면 광고를 보고(광고를 없앤 사람은 바로) 한 번 이어 달립니다.
- **부품 14가지**(한 판 동안), **차고**의 탈것 8대와 정비 4종(계속 남음), 라운드 10개 × 리그 5개, 날마다 모두에게 같은 **오늘의 경주**.

## 구조

규칙과 화면을 나눈 두 층입니다. 화면은 규칙(`Race`)이 내놓는 사건(`Event`)과 차들의 자리만 읽어 그림·소리·진동으로 보여 줍니다. 규칙은 화면 없이 시험하고, 봇이 화면 없이 수백 판을 달릴 수 있습니다. 안드로이드에 관한 것은 `Host`·`Trade` 인터페이스 너머에 있어, 같은 게임이 PC 창에서도 그대로 돌고 그 창에서 화면을 찍습니다.

| 모듈 / 파일 | 책임 |
| --- | --- |
| `game` `core/Rules.kt` | 균형을 정하는 숫자, 부품·탈것·값의 목록 |
| `game` `core/Field.kt` | 라운드와 리그, 오늘의 경주, 길의 굽이, 아흔아홉 대 줄 세우기 |
| `game` `core/Race.kt` | 한 판: 바람 모으기, 튀어나가기, 부딪힘과 연쇄, 순위 컷, 끝 |
| `game` `core/Save.kt`, `Breaks.kt` | 판 사이에 남는 것 / 전면 광고 간격 |
| `game` `core/Bots.kt` | 솜씨가 다른 손 여섯으로 균형 재기 |
| `game` `view/Game.kt`, `Hud.kt`, `Ui.kt` | 어느 화면이 떠 있는지와 단추 / 경주 중의 계기 / 단추와 판 |
| `game` `view/Scene.kt`, `Land.kt`, `Fleet.kt`, `Bits.kt`, `Room.kt` | 경주 화면 합치기, 길과 풍경, 차와 지붕 숫자, 불꽃과 먼지, 차고 회전대 |
| `game` `view/Light.kt`, `Pen.kt`, `Kit.kt` | 시간대의 빛, 입체를 작은 종이에 그리는 셰이더, 글자·그림·도형 |
| `game` `view/Ears.kt`, `Words.kt` | 소리와 음악 / 한국어·영어 문구 |
| `app` | 안드로이드 껍데기, 옛 저장 이어받기(`Old.kt`), 광고(`shop/Ads.kt`)와 결제(`shop/Shop.kt`) |
| `desktop` | PC 창, 스스로 모는 모습과 모든 화면을 찍는 도구, 봇 표, 무작위 누르기 |

저장은 `racer` SharedPreferences의 `save`(형식은 `core/Save.kt` 머리말), `safe`(마지막으로 제대로 읽힌 `save`, 망가졌을 때 되살리는 데 씀), `sound`, `music`, `feel`, `taught`이고, 광고를 없앴는지는 `play`의 `noads`입니다.

## 만들고 확인하기

JDK 17과 Android SDK 36이 필요합니다.

```powershell
.\gradlew.bat :game:test :app:testDebugUnitTest   # 규칙과 저장, 솜씨 순서, 부품마다 효과가 있는지
.\gradlew.bat :desktop:play                       # PC 창에서 해 보기(누르고 끌기, 또는 스페이스와 화살표)
.\gradlew.bat :app:assembleDebug
```

- `tools/bench.sh bots [라운드] [정비 단계] [탈것]`: 솜씨가 다른 손들이 60판씩 달린 표입니다. `core/Rules.kt`의 숫자를 바꾸면 먼저 봅니다.
- `tools/look.sh`, `tools/film.sh`, `tools/film.sh pages [en]`: 창 없이 찍어 `build/` 아래 한 장으로 모읍니다. 먼저 `:desktop:path`를 빌드합니다.
- `tools/bench.sh monkey <seed> <분>`: 아무 단추나 누르고 아무 데나 끌며 그만큼 논 뒤, 멈추거나 없는 소리를 찾거나 누를 것이 없어지면 마지막에 한 일과 함께 알립니다.
- `tools/play.py`: 에뮬레이터에서 처음부터 끝까지 눌러 봅니다. GitHub Actions `check`가 디버그판과 배포판을 나눠 돌립니다.
- 그림은 모두 코드가 만듭니다. 기준은 [art/STYLE.md](art/STYLE.md), 도구는 `tools/cars.py`(차), `signs.py`(표지판), `horizon.py`(먼 풍경), `icons.py`, `letters.py`(글자와 로고), `icon.py`(앱 아이콘), `faces.py`(글꼴 원본 찾기). **`Words.kt`의 문구를 바꾸면 `letters.py`를 다시 돌려야** 새 글자가 들어갑니다.
- 소리는 `tools/sound.py`가 모두 합성합니다. 녹음이나 외부 음원은 없습니다.
- 글꼴: Black Han Sans, Galmuri(SIL OFL 1.1, `assets/fonts/OFL-*.txt`).

## 내보내기

`v<versionName>` 태그를 올리면 [`play-release.yml`](.github/workflows/play-release.yml)이 **승인 단계 없이**(2026-11-28 결정) 시험·서명·업로드까지 해서 Play 비공개 테스트(`alpha`)에 냅니다. 태그를 올리기 전에 `app/build.gradle.kts`의 `versionCode`·`versionName`과 `store-graphics/play-console-current/release-notes.txt`를 바꿔 main에 합칩니다. 올리지 않고 확인만 하려면 Actions에서 `dry_run`을 켭니다. 비밀값은 GitHub 환경 `play`에만 있습니다.

광고는 Google의 시험용 ID라 수익이 없고, `remove_ads` 상품은 아직 등록하지 않았습니다. 진짜로 켜기 전에 할 일은 [BACKLOG.md](BACKLOG.md)에 있습니다.
