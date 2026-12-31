# 아빠의 기록장

![아빠의 기록장](docs/assets/feature-graphic.png)

아이와 아내에게 남기고 싶은 말을 글과 목소리로 적어 두고, 정한 날까지 봉해 두는 안드로이드 앱입니다. 기록은 휴대폰 안에만 저장되고, 앱에는 인터넷 권한이 없습니다.

## 기능

- **쓰기**: 저장 단추가 없습니다. 쓰는 대로 저장하고, 아무것도 적지 않고 나가면 남기지 않습니다. 여러 사람에게 함께 남길 수 있고, 생일을 적어 두면 쓴 날의 나이가 글에 붙습니다
- **말로 남기기**: 멈췄다 이어서 녹음합니다. 녹음하다 앱이 꺼져도 다음에 열 때 거기까지 되찾습니다. 앱 아이콘을 길게 눌러 바로 시작할 수 있습니다
- **봉한 편지**: '7살 생일', '10년 뒤'처럼 열 날을 고르면 그날까지 목록과 찾기에 내용이 나오지 않고, 그날 아침에 알립니다
- **질문**: 어릴 때, 두 사람 이야기, 아이가 태어나고 등 여덟 묶음에서 골라 답합니다
- **건네기**: 글 하나를 목소리까지 든 웹 문서나 PDF로 보내고, 여러 글을 한 권으로 묶습니다. 받은 사람은 이 앱이 없어도 브라우저로 읽고 듣습니다
- 사진과 목소리까지 담은 백업과 되살리기, 생일 일주일 전 알림, 매주 알림
- 휴대폰의 지문·PIN으로 앱 잠금(켜면 화면 갈무리도 막음), 어두운 화면

## 구조

MVVM 한 모듈입니다. 화면은 상태를 받아 그리고, 바꾸는 일은 `JournalActions`로만 부탁합니다.

| 패키지 | 맡은 일 |
| --- | --- |
| `domain` | 화면과 저장소를 모르는 규칙. 목록·찾기·나이·생일(`Journal`), 봉할 날 고르기(`Seals`), 질문, 백업 형식 |
| `data` | Room 표, `JournalRepository`, 설정, 사진·목소리 파일(`MediaFiles`)과 백업 zip |
| `voice` | 녹음(`Recorder`), 녹음을 m4a로 끝맺기(`VoiceFiles`), 듣기(`Player`) |
| `share` | 앱 밖에서 여는 파일. 웹 문서(`HtmlBook`)와 PDF(`PdfBook`) |
| `notification` | 기록에서 울릴 알람을 계산해 맞추고, 울릴 때 기록을 다시 읽어 글을 만듦 |
| `viewmodel` | 저장·되돌리기·녹음·내보내기·백업 흐름 |
| `ui` | `theme`(색·글꼴), `components`, `screens` |

지킬 것

- 데이터베이스를 바꾸면 버전을 올리고 마이그레이션과 그 시험을 함께 넣습니다. `app/schemas/`에 표 구조가 남습니다. 기록을 비우고 새로 만드는 방식(`fallbackToDestructiveMigration`)은 쓰지 않습니다.
- 기록을 바꾸는 일은 `JournalApp.lock`으로 부탁한 차례대로 하나씩 합니다. 쓰던 글은 바뀐 칸만 고칩니다(`JournalDao.setText` 등).
- 녹음은 끝이 잘려도 읽히는 ADTS로 `files/recording/`에 적고, 끝나면 m4a로 옮깁니다. 이 폴더에 남은 파일은 끝맺지 못한 녹음이므로 함부로 지우지 않습니다.
- 사진과 목소리 파일은 기록에서 먼저 지우고, 되돌리기가 사라진 뒤에 지웁니다.
- 웹 문서에는 인터넷 주소와 스크립트를 넣지 않습니다. 몇십 년 뒤에도 열려야 합니다.
- 봉한 편지의 내용은 목록·찾기·알림에 나오지 않습니다.

## 빌드와 확인

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

JDK 21이 필요합니다. 시험은 모든 화면을 `app/build/screens/`에 그림으로 남기며, CI에서는 `screens` 산출물로 받습니다. 녹음과 m4a 변환은 PC 시험 환경에서 돌지 않아 기기에서 확인합니다.

- Application ID: `com.jeiel85.daddyheartjournal`
- 버전: 2.0.0 (`versionCode` 2), minSdk 24, targetSdk 36
- 릴리스 서명 파일은 `.keystore/`에만 두고 Git에 넣지 않습니다. 서명 값은 `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` 환경 변수로 넘깁니다.
- `./gradlew :app:exportReleaseToDesktop`은 Play용 AAB와 릴리스 노트를 바탕화면 Build 폴더로 내보냅니다.

## 글꼴과 그림

- Pretendard, 본명조(Noto Serif KR): SIL Open Font License 1.1. 필요한 글자만 추려 이름을 바꿔 넣었고, 전문은 `app/src/main/assets/licenses/`에 있습니다.
- 아이콘 원본: `art/icon-1024.png`
- 화면 견본의 사람과 글, 사진은 지어낸 것입니다.

## 라이선스

모든 권리를 보유합니다. 저장소는 공개돼 있지만 오픈소스가 아닙니다. 자세한 조건은 [LICENSE](LICENSE)에 있습니다.
